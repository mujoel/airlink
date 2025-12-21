package com.Airlink.AirticketingSystem.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.Airlink.AirticketingSystem.repository.LocationRepository;
import com.Airlink.AirticketingSystem.service.LocationImportService;

import lombok.extern.slf4j.Slf4j;

/**
 * Configuration class for loading initial data into the application.
 * Runs automatically on application startup to ensure required data is available.
 */
@Slf4j
@Configuration
public class DataLoadConfiguration {

    @Autowired
    private LocationImportService locationImportService;

    @Autowired
    private LocationRepository locationRepository;

    /**
     * CommandLineRunner bean that executes data loading logic on application startup.
     * Imports locations from the JSON data file if no locations exist in the database.
     * 
     * @return CommandLineRunner instance
     */
    @Bean
    public CommandLineRunner loadInitialData() {
        return args -> {
            log.info("Starting data initialization");

            // Only import locations if database is empty
            if (locationRepository.count() == 0) {
                log.info("Location database is empty. Starting location import...");
                int importedCount = locationImportService.importLocations();
                log.info("Data initialization completed. Imported {} locations", importedCount);
            } else {
                log.info("Location database already contains {} locations. Skipping import.", locationRepository.count());
            }
        };
    }
}
