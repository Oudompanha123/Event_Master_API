package com.example.final_project.repository;

import com.example.final_project.entity.MemberEntity;
import com.example.final_project.model.Organization;
import com.example.final_project.model.dto.request.profile.MemberRequest;
import com.example.final_project.model.dto.request.profile.OrganizationRequest;
import com.example.final_project.model.dto.response.profile.MemberProfileResponse;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** The logged-in member's profile and their organization's profile. */
public interface ProfileRepository extends Repository<MemberEntity, Integer> {

    interface ProfileView {
        Integer getMemberId();
        String getMemberName();
        String getGender();
        String getEmail();
        String getAddress();
        String getPicture();
        String getPhone();
        String getDateOfBirth(); // the API returns the date as text (yyyy-MM-dd), as MyBatis did
    }

    interface OrganizationView {
        Integer getOrgId();
        String getOrgName();
        String getCode();
        String getAddress();
        String getLogo();
    }

    String PROFILE_COLUMNS = """
        member_id AS "memberId", member_name AS "memberName", gender, email, address, picture, phone,
        CAST(date_of_birth AS text) AS "dateOfBirth"
        """;

    String ORG_COLUMNS = "org_id AS \"orgId\", org_name AS \"orgName\", code, address, logo";

    @Query(nativeQuery = true, value = "SELECT " + PROFILE_COLUMNS
            + " FROM member WHERE member_id = :memberId AND org_id = :orgId")
    ProfileView findProfileView(@Param("memberId") Integer memberId, @Param("orgId") Integer orgId);

    // no org filter on the update itself: the service checks the member belongs to the org first
    @Transactional
    @Query(nativeQuery = true, value = """
        UPDATE member
        SET member_name = :memberName, gender = :gender, phone = :phone, address = :address,
            picture = :picture, date_of_birth = CAST(:dateOfBirth AS date)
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
        return toProfile(findProfileView(memberId, orgId));
    }

    default MemberProfileResponse updateProfile(Integer profileId, MemberRequest r) {
        return toProfile(updateProfileRow(profileId, r.getMemberName(), r.getGender(), r.getPhone(),
                r.getAddress(), r.getPicture(), r.getDateOfBirth()));
    }

    default Organization findProfileOrganization(Integer orgId) {
        return toOrganization(findOrganizationView(orgId));
    }

    default Organization updateProfileOrganization(Integer orgId, OrganizationRequest r) {
        return toOrganization(updateOrganizationRow(orgId, r.getOrgName(), r.getAddress(), r.getLogo()));
    }

    private static MemberProfileResponse toProfile(ProfileView v) {
        if (v == null) return null;
        return new MemberProfileResponse(v.getMemberId(), v.getMemberName(), v.getGender(), v.getEmail(),
                v.getAddress(), v.getPicture(), v.getPhone(), v.getDateOfBirth());
    }

    private static Organization toOrganization(OrganizationView v) {
        if (v == null) return null;
        return new Organization(v.getOrgId(), v.getOrgName(), v.getCode(), v.getAddress(), v.getLogo());
    }
}
