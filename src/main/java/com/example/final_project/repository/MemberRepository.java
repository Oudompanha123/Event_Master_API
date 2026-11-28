package com.example.final_project.repository;

import com.example.final_project.entity.MemberEntity;
import com.example.final_project.entity.OrganizationEntity;
import com.example.final_project.model.Member;
import com.example.final_project.model.Organization;
import com.example.final_project.model.constant.Roles;
import com.example.final_project.model.dto.request.authentication.AdminRequest;
import com.example.final_project.model.dto.request.authentication.ForgetPasswordRequest;
import com.example.final_project.model.dto.request.authentication.UserRequest;
import com.example.final_project.model.dto.request.profile.ChangePasswordRequest;
import com.example.final_project.model.dto.response.member.MemberResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<MemberEntity, Integer> {

    // ---- queries ----

    Optional<MemberEntity> findMemberEntityByEmail(String email);

    Optional<MemberEntity> findMemberEntityByMemberIdAndOrgId(Integer memberId, Integer orgId);

    @Query("select o from OrganizationEntity o where o.orgId = :orgId")
    Optional<OrganizationEntity> findOrganizationEntity(@Param("orgId") Integer orgId);

    @Query("select m.email from MemberEntity m")
    List<String> getAllEmails();

    // native: offset/limit are raw row counts, as in the original SQL
    @Query(nativeQuery = true, value = """
            SELECT * FROM member
            WHERE org_id = :orgId AND is_approve = true
            ORDER BY role
            LIMIT :limit OFFSET :offset
            """)
    List<MemberEntity> findApprovedMembers(@Param("offset") Integer offset,
                                           @Param("limit") Integer limit,
                                           @Param("orgId") Integer orgId);

    // matches a word start: "dav" finds "Davin", "Sok Davin" and "Sok Davin Ly"
    @Query(nativeQuery = true, value = """
            SELECT * FROM member
            WHERE org_id = :orgId AND is_approve = true
              AND (member_name ILIKE CONCAT(:name, '%')
                   OR member_name ILIKE CONCAT('% ', :name)
                   OR member_name ILIKE CONCAT('% ', :name, ' %'))
            LIMIT :limit OFFSET :offset
            """)
    List<MemberEntity> searchApprovedMembers(@Param("name") String memberName,
                                             @Param("offset") Integer offset,
                                             @Param("limit") Integer limit,
                                             @Param("orgId") Integer orgId);

    @Query("select count(m) from MemberEntity m where m.orgId = :orgId and m.isApprove = true")
    long countApprovedMembers(@Param("orgId") Integer orgId);

    @Query("""
            select count(m) from MemberEntity m
            where m.orgId = :orgId and m.isApprove = true
              and (m.memberName ilike concat(:name, '%')
                   or m.memberName ilike concat('% ', :name)
                   or m.memberName ilike concat('% ', :name, ' %'))
            """)
    long countApprovedMembersByName(@Param("orgId") Integer orgId, @Param("name") String memberName);

    @Query("select c.categoryId from CategoryEntity c where c.createdBy = :memberId")
    List<Integer> findCategoryIdsCreatedBy(@Param("memberId") Integer memberId);

    @Modifying
    @Transactional
    @Query("update MemberEntity m set m.password = :password where m.email = :email")
    void updatePasswordByEmail(@Param("email") String email, @Param("password") String password);

    @Modifying
    @Transactional
    @Query("update MemberEntity m set m.isApprove = true where m.memberId = :memberId")
    void updateIsApprovedToTrue(@Param("memberId") Integer memberId);

    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO category(cate_name, org_id, created_by)
            VALUES ('Conferences', :orgId, :memberId),
                   ('Marathons And Races', :orgId, :memberId)
            """, nativeQuery = true)
    void createDefaultEventCategory(@Param("orgId") Integer orgId, @Param("memberId") Integer memberId);

    // ---- methods the services call (signatures kept from the MyBatis mapper) ----

    /** Loads the security principal: the member with their organization, role and approval. */
    default Member findByEmail(String email) {
        return findMemberEntityByEmail(email).map(this::toMember).orElse(null);
    }

    default Member getMemberByMemberId(Integer memberId, Integer orgId) {
        return findMemberEntityByMemberIdAndOrgId(memberId, orgId).map(this::toMember).orElse(null);
    }

    default Organization getOrganizationById(Integer orgId) {
        return findOrganizationEntity(orgId).map(OrganizationRepository::toOrganization).orElse(null);
    }

    /** New organization admin; must verify their OTP before is_approve becomes true. */
    default Member createAdmin(AdminRequest admin, Integer orgId) {
        return toMember(save(newMember(admin.getAdminName(), admin.getPhone(), admin.getEmail(),
                admin.getPassword(), orgId, Roles.ROLE_ADMIN)));
    }

    /** New member joining with an organization code; an admin approves them later. */
    default Member createUser(UserRequest user, Integer orgId) {
        return toMember(save(newMember(user.getUserName(), user.getPhone(), user.getEmail(),
                user.getPassword(), orgId, Roles.ROLE_USER)));
    }

    default void newPassword(String email, ForgetPasswordRequest request) {
        updatePasswordByEmail(email, request.getPassword());
    }

    default void changePassword(String email, ChangePasswordRequest request) {
        updatePasswordByEmail(email, request.getPassword());
    }

    default List<MemberResponse> getAllMembers(Integer offset, Integer limit, Integer orgId) {
        return findApprovedMembers(offset, limit, orgId).stream().map(MemberRepository::toMemberResponse).toList();
    }

    default void deleteMemberById(Integer memberId) {
        deleteById(memberId);
    }

    default MemberResponse updateMemberRole(Integer memberId, Roles role) {
        return findById(memberId).map(member -> {
            member.setRole(role);
            return toMemberResponse(save(member));
        }).orElse(null);
    }

    default List<MemberResponse> searchMemberByName(String memberName, Integer offset, Integer limit, Integer orgId) {
        return searchApprovedMembers(memberName, offset, limit, orgId).stream()
                .map(MemberRepository::toMemberResponse).toList();
    }

    default Integer getTotalMemberRecords(Integer orgId) {
        return (int) countApprovedMembers(orgId);
    }

    default Integer getTotalMemberRecordsFromSearch(Integer orgId, String memberName) {
        return (int) countApprovedMembersByName(orgId, memberName);
    }

    /** Id of a category the member created, or null if they created none. */
    default Integer getCreatedByInCategory(Integer memberId) {
        return findCategoryIdsCreatedBy(memberId).stream().findFirst().orElse(null);
    }

    // ---- mapping ----

    /**
     * Builds the member the old INSERTs created; the columns they left out get the same
     * values the database defaults gave them (address "No Address", status true, not approved).
     */
    private static MemberEntity newMember(String name, String phone, String email, String password,
                                          Integer orgId, Roles role) {
        return MemberEntity.builder()
                .memberName(name)
                .phone(phone)
                .email(email)
                .password(password)
                .orgId(orgId)
                .role(role)
                .isApprove(false)
                .address("No Address")
                .status(true)
                .build();
    }

    private Member toMember(MemberEntity e) {
        Member member = new Member();
        member.setMemberId(e.getMemberId());
        member.setMemberName(e.getMemberName());
        member.setGender(e.getGender());
        member.setPhone(e.getPhone());
        member.setEmail(e.getEmail());
        member.setPassword(e.getPassword());
        member.setAddress(e.getAddress());
        member.setPicture(e.getPicture());
        member.setDateOfBirth(e.getDateOfBirth());
        member.setRole(e.getRole());
        member.setApprove(Boolean.TRUE.equals(e.getIsApprove()));
        // isVerify is never loaded from the otp table (the MyBatis mapping did not either)
        member.setOrganization(getOrganizationById(e.getOrgId()));
        return member;
    }

    private static MemberResponse toMemberResponse(MemberEntity e) {
        MemberResponse response = new MemberResponse();
        response.setMemberId(e.getMemberId());
        response.setMemberName(e.getMemberName());
        response.setGender(e.getGender());
        response.setEmail(e.getEmail());
        response.setAddress(e.getAddress());
        response.setPicture(e.getPicture());
        response.setRole(e.getRole() == null ? null : e.getRole().name());
        response.setPhone(e.getPhone());
        response.setDateOfBirth(e.getDateOfBirth() == null ? null : e.getDateOfBirth().toString());
        return response;
    }
}
