package com.Airlink.AirticketingSystem.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.Airlink.AirticketingSystem.dto.LocationResponseDTO;
import com.Airlink.AirticketingSystem.exception.ResourceNotFoundException;
import com.Airlink.AirticketingSystem.model.Location;
import com.Airlink.AirticketingSystem.model.enums.LocationType;
import com.Airlink.AirticketingSystem.repository.LocationRepository;
import com.Airlink.AirticketingSystem.service.LocationService;

@Service
@Transactional
public class LocationServiceImpl implements LocationService {

    @Autowired
    private LocationRepository locationRepository;

    @Override
    public LocationResponseDTO createLocation(String name, String code, LocationType type, Long parentId) {
        Location location;
        
        // Auto-generate code if not provided
        if (code == null || code.trim().isEmpty()) {
            code = generateLocationCode(type, parentId);
        }

        if (parentId != null) {
            Location parent = locationRepository.findById(parentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent location not found with ID: " + parentId));
            location = new Location(name, code, type, parent);
        } else {
            location = new Location(name, code, type);
        }

        Location savedLocation = locationRepository.save(location);
        return convertToDTO(savedLocation);
    }

    @Override
    @Transactional(readOnly = true)
    public LocationResponseDTO getLocationById(Long id) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location", id));
        return convertToDTO(location);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LocationResponseDTO> getAllLocations(Pageable pageable) {
        return locationRepository.findAll(pageable)
                .map(this::convertToDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationResponseDTO> getLocationsByType(LocationType type) {
        List<Location> locations = locationRepository.findByType(type);
        return locations.stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationResponseDTO> getChildrenLocations(Long parentId) {
        List<Location> children = locationRepository.findByParent_Id(parentId);
        return children.stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Override
    public LocationResponseDTO updateLocation(Long id, String name, String code, LocationType type, Long parentId) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location not found with ID: " + id));

        if (name != null) location.setName(name);
        if (code != null) location.setCode(code);
        if (type != null) location.setType(type);

        if (parentId != null) {
            Location parent = locationRepository.findById(parentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent location not found with ID: " + parentId));
            location.setParent(parent);
        }

        Location updatedLocation = locationRepository.save(location);
        return convertToDTO(updatedLocation);
    }

    @Override
    public void deleteLocation(Long id) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location not found with ID: " + id));
        locationRepository.delete(location);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationResponseDTO> searchLocationsByName(String name) {
        List<Location> locations = locationRepository.findByNameContainingIgnoreCase(name);
        return locations.stream()
                .map(this::convertToDTO)
                .toList();
    }

    private LocationResponseDTO convertToDTO(Location location) {
        LocationResponseDTO dto = new LocationResponseDTO();
        dto.setId(location.getId());
        dto.setName(location.getName());
        dto.setCode(location.getCode());
        dto.setType(location.getType());

        if (location.getParent() != null) {
            dto.setParentId(location.getParent().getId());
            dto.setParentName(location.getParent().getName());
        }

        // Map children IDs
        if (location.getChildren() != null && !location.getChildren().isEmpty()) {
            dto.setChildrenIds(location.getChildren().stream()
                    .map(Location::getId)
                    .toList());
        }

        return dto;
    }
    
    private String generateLocationCode(LocationType type, Long parentId) {
        // Get the next sequence number for this type
        long count = locationRepository.countByType(type);
        String prefix = getTypePrefix(type);
        
        // Format: PREFIX + 3-digit number (e.g., CO001, PR002, etc.)
        return String.format("%s%03d", prefix, count + 1);
    }
    
    private String getTypePrefix(LocationType type) {
        return switch (type) {
            case COUNTRY -> "CO";
            case PROVINCE -> "PR";
            case DISTRICT -> "DI";
            case SECTOR -> "SE";
            case CELL -> "CE";
            case VILLAGE -> "VI";
        };
    }
}

