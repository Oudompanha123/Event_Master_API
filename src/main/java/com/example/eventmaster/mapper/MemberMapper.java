package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.Organization;
import com.example.eventmaster.dto.response.member.MemberResponse;
import com.example.eventmaster.entity.MemberEntity;
import com.example.eventmaster.entity.enums.Roles;
import com.example.eventmaster.security.Member;

/** Member entity to API models and to the security principal; registration data to a new entity. */
public final class MemberMapper {

    private MemberMapper() {
    }

    /**
     * Builds the member the old INSERTs created; the columns they left out get the same
     * values the database defaults gave them (address "No Address", status true, not approved).
     */
    public static MemberEntity newMember(String name, String phone, String email, String password,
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

    public static MemberResponse toMemberResponse(MemberEntity e) {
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

    public static Member toMember(MemberEntity e, Organization organization) {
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
        member.setOrganization(organization);
        return member;
    }
}
