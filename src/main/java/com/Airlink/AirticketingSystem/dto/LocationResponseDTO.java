package com.Airlink.AirticketingSystem.dto;

import com.Airlink.AirticketingSystem.model.enums.LocationType;
import java.util.List;

public class LocationResponseDTO {
    private Long id;
    private String name;
    private String code;
    private LocationType type;
    private Long parentId;
    private String parentName;
    private List<Long> childrenIds;

    public LocationResponseDTO() {}

    public LocationResponseDTO(Long id, String name, String code, LocationType type) {
        this.id = id;
        this.name = name;
        this.code = code;
        this.type = type;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public LocationType getType() {
        return type;
    }

    public void setType(LocationType type) {
        this.type = type;
    }

    public Long getParentId() {
        return parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public String getParentName() {
        return parentName;
    }

    public void setParentName(String parentName) {
        this.parentName = parentName;
    }

    public List<Long> getChildrenIds() {
        return childrenIds;
    }

    public void setChildrenIds(List<Long> childrenIds) {
        this.childrenIds = childrenIds;
    }
}

