package com.example.final_project.repository;

import com.example.final_project.entity.MemberEntity;
import com.example.final_project.model.Member;
import com.example.final_project.model.Organization;
import com.example.final_project.model.dto.response.member.NotificationResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Sign-up requests waiting for an admin: verified members of the organization not yet approved. */
public interface UserRequestRepository extends Repository<MemberEntity, Integer> {

    interface NotificationView {
        Integer getMemberId();
        String getMemberName();
        String getGender();
        String getEmail();
        String getPicture();
        String getPhone();
    }

    interface OrganizationView {
        Integer getOrgId();
        String getOrgName();
        String getCode();
        String getAddress();
        String getLogo();
    }

    // a member with several verified OTP rows is listed once per row, as before
    @Query(nativeQuery = true, value = """
        SELECT member.member_id AS "memberId", member_name AS "memberName", gender, phone, email, picture
        FROM member INNER JOIN otp ON member.member_id = otp.member_id
        WHERE is_approve = false AND member.role = 'ROLE_USER' AND otp.is_verify = true AND org_id = :orgId
        LIMIT :limit OFFSET :offset
        """)
    List<NotificationView> findRequests(@Param("orgId") Integer orgId, @Param("offset") Integer offset,
                                        @Param("limit") Integer limit);

    Optional<MemberEntity> findByMemberIdAndOrgId(Integer memberId, Integer orgId);

    @Query(nativeQuery = true, value = """
        SELECT org_id AS "orgId", org_name AS "orgName", code, address, logo FROM organization WHERE org_id = :orgId
        """)
    OrganizationView findOrganization(@Param("orgId") Integer orgId);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = "UPDATE member SET is_approve = true WHERE member_id = :memberId AND org_id = :orgId")
    int approve(@Param("memberId") Integer memberId, @Param("orgId") Integer orgId);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = "DELETE FROM member WHERE member_id = :memberId AND org_id = :orgId")
    void rejectMemberById(@Param("memberId") Integer memberId, @Param("orgId") Integer orgId);

    @Query(nativeQuery = true, value = """
        SELECT COUNT(*)::int
        FROM member INNER JOIN otp ON member.member_id = otp.member_id
        WHERE is_approve = false AND member.role = 'ROLE_USER' AND otp.is_verify = true AND org_id = :orgId
        """)
    Integer getAllUserRequestRecords(@Param("orgId") Integer orgId);

    // ---- methods the services call, returning the API model ----

    default List<NotificationResponse> getAllNotifications(Integer orgId, Integer offset, Integer limit) {
        return findRequests(orgId, offset, limit).stream()
                .map(v -> new NotificationResponse(v.getMemberId(), v.getMemberName(), v.getGender(),
                        v.getEmail(), v.getPicture(), v.getPhone()))
                .toList();
    }

    /**
     * Member with its organization. Like the old mapper, isApprove and isVerify are left at
     * their defaults (false); callers only use the email and the null check.
     */
    default Member getMemberByMemberId(Integer memberId, Integer orgId) {
        return findByMemberIdAndOrgId(memberId, orgId).map(e -> {
            Member m = new Member();
            m.setMemberId(e.getMemberId());
            m.setMemberName(e.getMemberName());
            m.setGender(e.getGender());
            m.setPhone(e.getPhone());
            m.setEmail(e.getEmail());
            m.setPassword(e.getPassword());
            m.setAddress(e.getAddress());
            m.setPicture(e.getPicture());
            m.setDateOfBirth(e.getDateOfBirth());
            m.setRole(e.getRole());
            OrganizationView o = findOrganization(e.getOrgId());
            if (o != null) {
                m.setOrganization(new Organization(o.getOrgId(), o.getOrgName(), o.getCode(), o.getAddress(), o.getLogo()));
            }
            return m;
        }).orElse(null);
    }

    /** Approves the member. The old UPDATE returned no row, so the result was always null; kept as is. */
    default Boolean isApprove(Integer memberId, Integer orgId) {
        approve(memberId, orgId);
        return null;
    }
}
