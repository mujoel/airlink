package com.Airlink.AirticketingSystem.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.Airlink.AirticketingSystem.model.Location;
import com.Airlink.AirticketingSystem.model.enums.LocationType;

@Repository
public interface LocationRepository extends JpaRepository<Location, Long> {

    // Find all locations of a specific type (List)
    List<Location> findByType(LocationType type);

    // Find children by parent entity
    List<Location> findByParent(Location parent);

    // Find children by parent ID
    List<Location> findByParent_Id(Long parentId);

    // Check existence by code
    boolean existsByCode(String code);

    // Find by code
    Optional<Location> findByCode(String code);

    // Find all by type (Paginated)
    Page<Location> findAllByType(LocationType type, Pageable pageable);

    // Count by type
    long countByType(LocationType type);

    // Search by name
    List<Location> findByNameContainingIgnoreCase(String name);

    // Find by name and type
    List<Location> findByNameAndType(String name, LocationType type);

    // Find by code and type
    Optional<Location> findByCodeAndType(String code, LocationType type);
}
