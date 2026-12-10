package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.authentication.RegisterResponse;
import com.example.eventmaster.security.Member;

/** A newly registered member to the sign-up response. */
public final class UserMapper {
    private UserMapper() {
    }

    public static RegisterResponse toRegisterResponse(Member member) {
        return new RegisterResponse(
                member.getMemberId(),
                member.getMemberName(),
                member.getPhone(),
                member.getEmail(),
                member.getIsVerify());
    }
}
