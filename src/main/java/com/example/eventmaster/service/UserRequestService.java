package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.member.NotificationResponse;

import java.util.List;

public interface UserRequestService {
    List<NotificationResponse> findAllMember(Integer offset, Integer limit);

    Boolean approveMember(Integer memberId);

    void rejectMemberById(Integer memberId);

    Integer getUserRequestRecords();
}
