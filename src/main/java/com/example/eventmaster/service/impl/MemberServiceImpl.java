package com.example.eventmaster.service.impl;

import com.example.eventmaster.exception.BadRequestException;
import com.example.eventmaster.exception.NotFoundException;
import com.example.eventmaster.security.Member;
import com.example.eventmaster.dto.response.Organization;
import com.example.eventmaster.entity.enums.Roles;
import com.example.eventmaster.dto.response.member.MemberResponse;
import com.example.eventmaster.repository.MemberHistoryRepository;
import com.example.eventmaster.repository.MemberRepository;
import com.example.eventmaster.repository.OrganizationRepository;
import com.example.eventmaster.service.MemberService;
import com.example.eventmaster.security.Token;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@AllArgsConstructor
@Service
public class MemberServiceImpl implements MemberService {
    private final MemberRepository memberRepository;
    private final OrganizationRepository organizationRepository;
    private final MemberHistoryRepository memberHistoryRepository;




    @Override
    public List<MemberResponse> getAllMembers(Integer offset, Integer limit) {
        offset = (offset - 1) * limit;
        Integer orgId = Token.getOrgIdByToken();
        return memberRepository.getAllMembers(offset, limit, orgId);
    }

    @Override
    @Transactional
    public void deleteMemberById(Integer memberId) {
        // check member is existed or not
        Member member = memberRepository.getMemberByMemberId(memberId, Token.getOrgIdByToken());
        if(member == null)
            throw new NotFoundException("Member not found");
        else{
            // check member is admin or not
            if(member.getRole().equals(Roles.ROLE_ADMIN))
                throw new BadRequestException("You can't delete whose role as admin");
            if(memberRepository.getCreatedByInCategory(memberId) != null)
                throw new BadRequestException("Cannot delete this member because this member has create category");

            memberHistoryRepository.insertToHistory(member);
            memberRepository.deleteMemberById(memberId);
        }

    }

    @Override
    public MemberResponse updateMemberRole(Integer memberId, Roles role) {
        // check member is existed or not
        Member member = memberRepository.getMemberByMemberId(memberId, Token.getOrgIdByToken());
        if(member == null)
            throw new NotFoundException("Member not found");
        return memberRepository.updateMemberRole(memberId, role);
    }

    @Override
    public List<MemberResponse> searchMemberByName(String memberName, Integer offset, Integer limit) {
        memberName = memberName.trim();
        offset = (offset - 1) * limit;
        Integer orgId = Token.getOrgIdByToken();
        return memberRepository.searchMemberByName(memberName, offset, limit, orgId);
    }

    @Override
    public Integer getTotalMemberRecords(){
        Integer orgId = Token.getOrgIdByToken();
        return memberRepository.getTotalMemberRecords(orgId);
    }

    @Override
    public Integer getTotalMemberRecordsFromSearch(String memberName){
        Integer orgId = Token.getOrgIdByToken();
        return memberRepository.getTotalMemberRecordsFromSearch(orgId, memberName);
    }

    @Override
    public Organization getOrganizationByCode(String orgCode) {
        Organization organization = organizationRepository.getOrganizationByCode(orgCode);
        if(organization == null)
            throw new NotFoundException("Organization not found");
        return organization;
    }
}
