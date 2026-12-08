package com.example.eventmaster.service;

import com.example.eventmaster.dto.response.Organization;
import com.example.eventmaster.entity.enums.Roles;
import com.example.eventmaster.dto.request.authentication.AdminRequest;
import com.example.eventmaster.dto.request.authentication.ForgetPasswordRequest;
import com.example.eventmaster.dto.request.authentication.UserRequest;
import com.example.eventmaster.dto.response.authentication.RegisterResponse;
import com.example.eventmaster.dto.response.member.MemberResponse;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.List;

public interface MemberService extends UserDetailsService {
    RegisterResponse adminRegister(AdminRequest adminRequest) throws RuntimeException;

    RegisterResponse userRegister(UserRequest userRequest);

    String forgetPassword(String otp, String email, ForgetPasswordRequest forgetPasswordRequest);

    String verifyOTP(String otp, String email);

    String resendOTP(String email, boolean passwordReset);

    void authenticate(String email, String password) throws Exception;

    Object getToken(String email);

    List<MemberResponse> getAllMembers(Integer offset, Integer limit);

    void deleteMemberById(Integer memberId);

    MemberResponse updateMemberRole(Integer memberId, Roles role);

    List<MemberResponse> searchMemberByName(String memberName, Integer offset, Integer limit);

    Integer getTotalMemberRecords();

    Integer getTotalMemberRecordsFromSearch(String memberName);

    Organization getOrganizationByCode(String orgCode);

}
