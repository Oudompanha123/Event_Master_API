package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.Organization;
import com.example.eventmaster.entity.enums.Roles;
import com.example.eventmaster.dto.response.member.MemberResponse;

import java.util.List;

public interface MemberService {

    List<MemberResponse> getAllMembers(Integer offset, Integer limit);

    void deleteMemberById(Integer memberId);

    MemberResponse updateMemberRole(Integer memberId, Roles role);

    List<MemberResponse> searchMemberByName(String memberName, Integer offset, Integer limit);

    Integer getTotalMemberRecords();

    Integer getTotalMemberRecordsFromSearch(String memberName);

    Organization getOrganizationByCode(String orgCode);

}
