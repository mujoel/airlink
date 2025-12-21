package com.Airlink.AirticketingSystem.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.Airlink.AirticketingSystem.model.Location;
import com.Airlink.AirticketingSystem.model.enums.LocationType;
import com.Airlink.AirticketingSystem.repository.LocationRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * Service for importing location hierarchies from JSON data files.
 * Converts flat location data (country, province, district, sector, cell, village)
 * into a hierarchical parent-child relationship structure.
 */
@Slf4j
@Service
@Transactional
public class LocationImportService {

    @Autowired
    private LocationRepository locationRepository;

    private static final String LOCATIONS_DATA_FILE = "/data/locations.json";
    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Imports locations from the classpath JSON file.
     * Converts flat hierarchical data into parent-child relationships.
     * 
     * Prevents duplicates by checking for code uniqueness at each level.
     * 
     * @return Total count of locations imported
     */
    public int importLocations() {
        log.info("Starting location import from {}", LOCATIONS_DATA_FILE);
        
        try {
            InputStream inputStream = this.getClass().getResourceAsStream(LOCATIONS_DATA_FILE);
            if (inputStream == null) {
                log.warn("Location data file not found at {}", LOCATIONS_DATA_FILE);
                return 0;
            }

            List<FlatLocationItem> flatLocations = objectMapper.readValue(inputStream, new TypeReference<List<FlatLocationItem>>() {});
            int importedCount = buildHierarchyFromFlat(flatLocations);
            
            log.info("Location import completed. Total locations imported: {}", importedCount);
            return importedCount;
        } catch (IOException e) {
            log.error("Error reading location data file: {}", e.getMessage(), e);
            return 0;
        }
    }

    /**
     * Builds hierarchical location structure from flat data.
     * Processes data in strict hierarchical order to ensure parents exist before children.
     * 
     * @param flatLocations The flat location data from JSON
     * @return Total count of imported locations
     */
    private int buildHierarchyFromFlat(List<FlatLocationItem> flatLocations) {
        Map<String, Location> countryCache = new HashMap<>();
        Map<String, Location> provinceCache = new HashMap<>();
        Map<String, Location> districtCache = new HashMap<>();
        Map<String, Location> sectorCache = new HashMap<>();
        Map<String, Location> cellCache = new HashMap<>();
        
        int totalImported = 0;

        for (FlatLocationItem item : flatLocations) {
            try {
                // 1. Import or retrieve COUNTRY
                String countryCode = formatCode(item.getCountryCode(), "CO");
                Location country = importOrRetrieveLocation(
                    countryCache, countryCode, item.getCountryName(), 
                    LocationType.COUNTRY, null, totalImported
                );
                if (country != null && !countryCache.containsKey(countryCode)) {
                    countryCache.put(countryCode, country);
                    totalImported++;
                }

                // 2. Import or retrieve PROVINCE
                String provinceCode = formatCode(item.getProvinceCode(), "PR");
                Location province = importOrRetrieveLocation(
                    provinceCache, provinceCode, item.getProvinceName(),
                    LocationType.PROVINCE, country, totalImported
                );
                if (province != null && !provinceCache.containsKey(provinceCode)) {
                    provinceCache.put(provinceCode, province);
                    totalImported++;
                }

                // 3. Import or retrieve DISTRICT
                String districtCode = formatCode(item.getDistrictCode(), "DI");
                Location district = importOrRetrieveLocation(
                    districtCache, districtCode, item.getDistrictName(),
                    LocationType.DISTRICT, province, totalImported
                );
                if (district != null && !districtCache.containsKey(districtCode)) {
                    districtCache.put(districtCode, district);
                    totalImported++;
                }

                // 4. Import or retrieve SECTOR
                String sectorCode = formatCode(item.getSectorCode(), "SE");
                Location sector = importOrRetrieveLocation(
                    sectorCache, sectorCode, item.getSectorName(),
                    LocationType.SECTOR, district, totalImported
                );
                if (sector != null && !sectorCache.containsKey(sectorCode)) {
                    sectorCache.put(sectorCode, sector);
                    totalImported++;
                }

                // 5. Import or retrieve CELL
                String cellCode = formatCode(item.getCellCode(), "CE");
                Location cell = importOrRetrieveLocation(
                    cellCache, cellCode, item.getCellName(),
                    LocationType.CELL, sector, totalImported
                );
                if (cell != null && !cellCache.containsKey(cellCode)) {
                    cellCache.put(cellCode, cell);
                    totalImported++;
                }

                // 6. Import VILLAGE (unique for each row)
                String villageCode = formatCode(item.getVillageCode(), "VI");
                Optional<Location> existingVillage = locationRepository.findByCodeAndType(villageCode, LocationType.VILLAGE);
                if (existingVillage.isEmpty()) {
                    Location village = new Location(item.getVillageName(), villageCode, LocationType.VILLAGE, cell);
                    locationRepository.save(village);
                    totalImported++;

                    if (totalImported % 1000 == 0) {
                        log.debug("Imported {} locations so far", totalImported);
                    }
                }
            } catch (Exception e) {
                log.trace("Error processing location item: {}", e.getMessage());
            }
        }

        return totalImported;
    }

    /**
     * Imports or retrieves a location, avoiding duplicates.
     * Updates parent-child relationships as needed.
     * 
     * @param cache Cache for this location type
     * @param code The location code
     * @param name The location name
     * @param type The location type
     * @param parent The parent location (null if root)
     * @param importedCount Current import count
     * @return The location entity (new or existing)
     */
    private Location importOrRetrieveLocation(Map<String, Location> cache, String code, String name,
            LocationType type, Location parent, int importedCount) {
        
        if (cache.containsKey(code)) {
            return cache.get(code);
        }

        Optional<Location> existing = locationRepository.findByCodeAndType(code, type);
        if (existing.isPresent()) {
            Location location = existing.get();
            cache.put(code, location);
            return location;
        }

        Location location = new Location(name, code, type, parent);
        Location saved = locationRepository.save(location);
        cache.put(code, saved);
        return saved;
    }

    /**
     * Formats codes from various data types (integer, long, string) to string format.
     * Ensures consistent code formatting with prefix.
     * 
     * @param code The raw code value
     * @param prefix The prefix for this level
     * @return Formatted code string
     */
    private String formatCode(Object code, String prefix) {
        if (code == null) {
            return prefix + "000";
        }
        
        String codeStr;
        if (code instanceof String) {
            codeStr = (String) code;
        } else if (code instanceof Number) {
            codeStr = String.valueOf(((Number) code).longValue());
        } else {
            codeStr = code.toString();
        }

        // Remove leading zeros and reformat with padding
        try {
            long numCode = Long.parseLong(codeStr);
            return prefix + String.format("%05d", numCode);
        } catch (NumberFormatException e) {
            return prefix + "_" + codeStr.replaceAll("[^a-zA-Z0-9]", "");
        }
    }

    /**
     * DTO for flat location data from JSON file (as it comes from the source)
     */
    public static class FlatLocationItem {
        private String id;
        private String country_code;
        private String country_name;
        private Object province_code;
        private String province_name;
        private Object district_code;
        private String district_name;
        private String sector_code;
        private String sector_name;
        private Object cell_code;
        private String cell_name;
        private Object village_code;
        private String village_name;

        // Getters and setters (using snake_case for JSON compatibility)
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getCountryCode() { return country_code; }
        public void setCountry_code(String country_code) { this.country_code = country_code; }

        public String getCountryName() { return country_name; }
        public void setCountry_name(String country_name) { this.country_name = country_name; }

        public Object getProvinceCode() { return province_code; }
        public void setProvince_code(Object province_code) { this.province_code = province_code; }

        public String getProvinceName() { return province_name; }
        public void setProvince_name(String province_name) { this.province_name = province_name; }

        public Object getDistrictCode() { return district_code; }
        public void setDistrict_code(Object district_code) { this.district_code = district_code; }

        public String getDistrictName() { return district_name; }
        public void setDistrict_name(String district_name) { this.district_name = district_name; }

        public String getSectorCode() { return sector_code; }
        public void setSector_code(String sector_code) { this.sector_code = sector_code; }

        public String getSectorName() { return sector_name; }
        public void setSector_name(String sector_name) { this.sector_name = sector_name; }

        public Object getCellCode() { return cell_code; }
        public void setCell_code(Object cell_code) { this.cell_code = cell_code; }

        public String getCellName() { return cell_name; }
        public void setCell_name(String cell_name) { this.cell_name = cell_name; }

        public Object getVillageCode() { return village_code; }
        public void setVillage_code(Object village_code) { this.village_code = village_code; }

        public String getVillageName() { return village_name; }
        public void setVillage_name(String village_name) { this.village_name = village_name; }
    }
}
