package com.example.eventmaster.repository;

import com.example.eventmaster.mapper.OrganizationMapper;

import com.example.eventmaster.mapper.ProfileMapper;

import com.example.eventmaster.repository.projection.OrganizationView;

import com.example.eventmaster.repository.projection.ProfileView;

import com.example.eventmaster.entity.MemberEntity;
import com.example.eventmaster.dto.response.Organization;
import com.example.eventmaster.dto.request.profile.MemberRequest;
import com.example.eventmaster.dto.request.profile.OrganizationRequest;
import com.example.eventmaster.dto.response.profile.MemberProfileResponse;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** The logged-in member's profile and their organization's profile. */
public interface ProfileRepository extends Repository<MemberEntity, Integer> {

    String PROFILE_COLUMNS = """
        member_id AS "memberId", member_name AS "memberName", gender, email, address, picture, phone,
        CAST(date_of_birth AS text) AS "dateOfBirth"
        """;

    String ORG_COLUMNS = "org_id AS \"orgId\", org_name AS \"orgName\", code, address, logo";

    @Query(nativeQuery = true, value = "SELECT " + PROFILE_COLUMNS
            + " FROM member WHERE member_id = :memberId AND org_id = :orgId")
    ProfileView findProfileView(@Param("memberId") Integer memberId, @Param("orgId") Integer orgId);

    // no org filter on the update itself: the service checks the member belongs to the org first.
    // An empty or missing picture keeps the current one (uploading a picture is optional).
    @Transactional
    @Query(nativeQuery = true, value = """
        UPDATE member
        SET member_name = :memberName, gender = :gender, phone = :phone, address = :address,
            picture = COALESCE(NULLIF(CAST(:picture AS text), ''), picture), date_of_birth = CAST(:dateOfBirth AS date)
        WHERE member_id = :profileId
        RETURNING
        """ + PROFILE_COLUMNS)
    ProfileView updateProfileRow(@Param("profileId") Integer profileId, @Param("memberName") String memberName,
                                 @Param("gender") String gender, @Param("phone") String phone,
                                 @Param("address") String address, @Param("picture") String picture,
                                 @Param("dateOfBirth") LocalDate dateOfBirth);

    @Query(nativeQuery = true, value = "SELECT " + ORG_COLUMNS + " FROM organization WHERE org_id = :orgId")
    OrganizationView findOrganizationView(@Param("orgId") Integer orgId);

    // a null/blank logo keeps the current one
    @Transactional
    @Query(nativeQuery = true, value = """
        UPDATE organization
        SET org_name = :orgName, address = :address, logo = COALESCE(NULLIF(CAST(:logo AS text), ''), logo)
        WHERE org_id = :orgId
        RETURNING
        """ + ORG_COLUMNS)
    OrganizationView updateOrganizationRow(@Param("orgId") Integer orgId, @Param("orgName") String orgName,
                                           @Param("address") String address, @Param("logo") String logo);

    // ---- methods the services call, returning the API model ----

    default MemberProfileResponse findProfile(Integer memberId, Integer orgId) {
        return ProfileMapper.toProfile(findProfileView(memberId, orgId));
    }

    default MemberProfileResponse updateProfile(Integer profileId, MemberRequest r) {
        return ProfileMapper.toProfile(updateProfileRow(profileId, r.getMemberName(), r.getGender(), r.getPhone(),
                r.getAddress(), r.getPicture(), r.getDateOfBirth()));
    }

    default Organization findProfileOrganization(Integer orgId) {
        return OrganizationMapper.toOrganization(findOrganizationView(orgId));
    }

    default Organization updateProfileOrganization(Integer orgId, OrganizationRequest r) {
        return OrganizationMapper.toOrganization(updateOrganizationRow(orgId, r.getOrgName(), r.getAddress(), r.getLogo()));
    }

}
