package com.example.eventmaster.service.impl;

import com.example.eventmaster.exception.ApiException;
import com.example.eventmaster.exception.ErrorCode;
import com.example.eventmaster.security.Member;
import com.example.eventmaster.dto.response.member.NotificationResponse;
import com.example.eventmaster.repository.UserRequestRepository;
import com.example.eventmaster.service.UserRequestService;
import com.example.eventmaster.security.Token;
import jakarta.mail.MessagingException;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@AllArgsConstructor
public class UserRequestServiceImpl implements UserRequestService {
    private final UserRequestRepository userRequestRepository;
    private final EmailingServiceImpl emailingService;

    @Override
    public List<NotificationResponse> findAllMember(Integer offset, Integer limit) {
        offset = (offset - 1) * limit;
        return userRequestRepository.getAllNotifications(Token.getOrgIdByToken(), offset, limit);
    }

    @Override
    public Boolean approveMember(Integer memberId) {
        Member member = userRequestRepository.getMemberByMemberId(memberId, Token.getOrgIdByToken());
        if(member == null)
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        // send mail to user
        try {
            emailingService.approveMail(member.getEmail());
        } catch (MessagingException e) {
            throw new RuntimeException(e);
        }
        return userRequestRepository.isApprove(memberId, Token.getOrgIdByToken());
    }

    @Override
    public void rejectMemberById(Integer memberId) {
        Member member = userRequestRepository.getMemberByMemberId(memberId, Token.getOrgIdByToken());
        if(member == null)
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);

        userRequestRepository.rejectMemberById(memberId, Token.getOrgIdByToken());
    }

    @Override
    public Integer getUserRequestRecords() {
        return userRequestRepository.getAllUserRequestRecords(Token.getOrgIdByToken());
    }
}
