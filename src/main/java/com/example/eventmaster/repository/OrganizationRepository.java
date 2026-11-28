package com.example.eventmaster.repository;

import com.example.eventmaster.mapper.OrganizationMapper;

import com.example.eventmaster.entity.OrganizationEntity;
import com.example.eventmaster.dto.response.Organization;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<OrganizationEntity, Integer> {

    Optional<OrganizationEntity> findFirstByCode(String code);

    /** Creates an organization with the same defaults the old INSERT used and returns its id. */
    default Integer createOrganization(String orgCode) {
        return save(OrganizationEntity.builder()
                .orgName("No Name")
                .code(orgCode)
                .address("No Address")
                .logo("")
                .build()).getOrgId();
    }

    default Integer getOrgIdByOrgCode(String orgCode) {
        return findFirstByCode(orgCode).map(OrganizationEntity::getOrgId).orElse(null);
    }

    default Organization getOrganizationByCode(String orgCode) {
        return findFirstByCode(orgCode).map(OrganizationMapper::toOrganization).orElse(null);
    }

}
