package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.Organization;
import com.example.eventmaster.entity.OrganizationEntity;
import com.example.eventmaster.repository.projection.OrganizationView;

/** Organization entity and projection to API model. */
public final class OrganizationMapper {

    private OrganizationMapper() {
    }

    public static Organization toOrganization(OrganizationEntity o) {
        return new Organization(o.getOrgId(), o.getOrgName(), o.getCode(), o.getAddress(), o.getLogo());
    }

    public static Organization toOrganization(OrganizationView v) {
        if (v == null) return null;
        return new Organization(v.getOrgId(), v.getOrgName(), v.getCode(), v.getAddress(), v.getLogo());
    }
}
