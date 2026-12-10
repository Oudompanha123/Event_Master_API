package com.example.eventmaster.service.impl;

import com.example.eventmaster.exception.ApiException;
import com.example.eventmaster.exception.ErrorCode;
import com.example.eventmaster.dto.request.authentication.AdminRequest;
import com.example.eventmaster.dto.request.authentication.AuthRequest;
import com.example.eventmaster.dto.request.authentication.ForgetPasswordRequest;
import com.example.eventmaster.dto.request.authentication.RefreshTokenRequest;
import com.example.eventmaster.dto.request.authentication.UserRequest;
import com.example.eventmaster.dto.response.authentication.AuthResponse;
import com.example.eventmaster.dto.response.authentication.RegisterResponse;
import com.example.eventmaster.entity.OtpEntity;
import com.example.eventmaster.entity.enums.Roles;
import com.example.eventmaster.mapper.AuthMapper;
import com.example.eventmaster.mapper.UserMapper;
import com.example.eventmaster.repository.MemberRepository;
import com.example.eventmaster.repository.OrganizationRepository;
import com.example.eventmaster.repository.OtpRepository;
import com.example.eventmaster.security.JwtTokenProvider;
import com.example.eventmaster.security.LoginAttemptService;
import com.example.eventmaster.security.Member;
import com.example.eventmaster.security.RefreshTokenStore;
import com.example.eventmaster.service.AuthService;
import com.example.eventmaster.util.OtpUtil;
import com.example.eventmaster.util.RandomGenerator;
import com.example.eventmaster.util.Validation;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Sign-up, OTP verification, password reset, and login with an access + refresh token.
 *
 * <p>Login: {@link LoginAttemptService} locks the account after repeated wrong passwords,
 * {@link JwtTokenProvider} signs the access token, {@link RefreshTokenStore} issues the refresh
 * token. Refresh rotates the refresh token; logout revokes all of the member's refresh tokens.
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final MemberRepository memberRepository;
    private final OrganizationRepository organizationRepository;
    private final OtpRepository otpRepository;
    private final EmailingServiceImpl emailingService;
    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenStore refreshTokenStore;
    private final LoginAttemptService loginAttemptService;

    @Override
    @Transactional
    public RegisterResponse adminRegister(AdminRequest adminRequest) throws RuntimeException {
        // check email not duplicate
        List<String> emailList = memberRepository.getAllEmails();
        if(emailList.contains(adminRequest.getEmail()))
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);

        //check password and confirm password matched
        if(!adminRequest.getPassword().equals(adminRequest.getConfirmPassword())){
            throw new ApiException(ErrorCode.PASSWORD_MISMATCH);
        }

        // validate phone
        Validation.validatePhoneNumber(adminRequest.getPhone());

        // trim String
        adminRequest.setAdminName(adminRequest.getAdminName().trim());

        // insert data into organization table
        String orgCode = RandomGenerator.generateRandomString();
        Integer orgId = organizationRepository.createOrganization(orgCode);

        // insert data into member table
        adminRequest.setPassword(bCryptPasswordEncoder.encode(adminRequest.getPassword()));
        Member member = memberRepository.createAdmin(adminRequest, orgId);

        // set 2 default values for event category (Conferences, Marathons And Races Event)
        memberRepository.createDefaultEventCategory(orgId, member.getMemberId());

        String otp = OtpUtil.generateOtp();
        // insert data into otp table
        LocalDateTime expirationDate = LocalDateTime.now().plusSeconds(60 * 2);
        LocalDateTime issuedAt = LocalDateTime.now();
        otpRepository.createOTP(otp, issuedAt, expirationDate, member.getMemberId());

        // send mail
        try {
            emailingService.sendMail(adminRequest.getEmail(), otp);
        } catch (MessagingException e) {
            throw new RuntimeException(e);
        }

        return UserMapper.toRegisterResponse(member);
    }

    @Override
    @Transactional
    public RegisterResponse userRegister(UserRequest userRequest) {
        // check email not duplicate
        List<String> emailList = memberRepository.getAllEmails();
        if(emailList.contains(userRequest.getEmail()))
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);

        // validate phone
        Validation.validatePhoneNumber(userRequest.getPhone());

        //check password and confirm password matched
        if(!userRequest.getPassword().equals(userRequest.getConfirmPassword()))
            throw new ApiException(ErrorCode.PASSWORD_MISMATCH);

        // get org_id by org_code
        Integer orgId = organizationRepository.getOrgIdByOrgCode(userRequest.getOrgCode());
        if (orgId == null){
            throw new ApiException(ErrorCode.ORGANIZATION_CODE_NOT_FOUND);
        }

        // trim string
        userRequest.setUserName(userRequest.getUserName().trim());

        // insert data into member table
        userRequest.setPassword(bCryptPasswordEncoder.encode(userRequest.getPassword()));
        Member member = memberRepository.createUser(userRequest, orgId);

        String otp = OtpUtil.generateOtp();
        // insert data into otp table
        LocalDateTime issuedAt = LocalDateTime.now();
        LocalDateTime expirationDate = LocalDateTime.now().plusSeconds(60 * 2);
        otpRepository.createOTP(otp, issuedAt, expirationDate, member.getMemberId());

        // send mail
        try {
            emailingService.sendMail(userRequest.getEmail(), otp);
        } catch (MessagingException e) {
            throw new RuntimeException(e);
        }

        return UserMapper.toRegisterResponse(member);
    }

    @Override
    public String forgetPassword(String otp, String email, ForgetPasswordRequest forgetPasswordRequest) {
        if(otpRepository.findFirstByOtpCode(otp).isEmpty()) {
            throw new ApiException(ErrorCode.OTP_NOT_FOUND);
        }else {
            // check email have or not
            Member member = memberRepository.findByEmail(email);
            if (member == null){
                throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
            }

            // check member's OTP or not
            if(otpRepository.findFirstByOtpCodeAndMemberIdOrderByIssuedAtDesc(otp, member.getMemberId()).isEmpty())
                throw new ApiException(ErrorCode.OTP_EMAIL_MISMATCH);

            // check verify otp code or not
            boolean isVerify = otpRepository.isVerifiedOTP(member.getMemberId());
            if(!isVerify)
                throw new ApiException(ErrorCode.OTP_NOT_VERIFIED);

            // check password match or not
            if(!forgetPasswordRequest.getConfirmPassword().equals(forgetPasswordRequest.getPassword())){
                throw new ApiException(ErrorCode.PASSWORD_MISMATCH);
            }

            // new password to the member
            forgetPasswordRequest.setPassword(bCryptPasswordEncoder.encode(forgetPasswordRequest.getConfirmPassword()));
            memberRepository.newPassword(email,forgetPasswordRequest);

            return "Your password is changed successful";
        }
    }

    @Override
    @Transactional
    public String verifyOTP(String otp, String email) {
        // check otp code exist in table otp
        if(otpRepository.findFirstByOtpCode(otp).isEmpty())
            throw new ApiException(ErrorCode.OTP_WRONG);
        // check otp is member opt or not
        Member member = memberRepository.findByEmail(email);
        if(member == null)
            throw new ApiException(ErrorCode.EMAIL_NOT_FOUND);
        OtpEntity memberOtp = otpRepository
                .findFirstByOtpCodeAndMemberIdOrderByIssuedAtDesc(otp, member.getMemberId())
                .orElseThrow(() -> new ApiException(ErrorCode.OTP_WRONG));
        // check expired OTP (2 minutes long)
        // Both operands are anchored to the timeline before subtracting. A
        // LocalDateTime carries no zone, so Duration.between on two of them
        // measures clock-face difference rather than elapsed time - it would
        // read an hour short or long across a DST change, letting an expired
        // OTP verify or rejecting a fresh one.
        Instant otpIssuedAt = memberOtp.getIssuedAt()
                .atZone(ZoneId.systemDefault())
                .toInstant();
        if(Duration.between(otpIssuedAt, Instant.now()).getSeconds() < (60 * 2)){
            otpRepository.markVerified(memberOtp.getOtpId());
            if(member.getRole().equals(Roles.ROLE_ADMIN)) {
                // change is approve to true for admin
                memberRepository.updateIsApprovedToTrue(member.getMemberId());
            }
            return "Your account is verify successful";
        }
        else
            throw new ApiException(ErrorCode.OTP_EXPIRED);
    }

    @Override
    @Transactional
    public String resendOTP(String email, boolean passwordReset) {
        Member member = memberRepository.findByEmail(email);
        if(member == null)
            throw new ApiException(ErrorCode.EMAIL_NOT_FOUND);
        try {
            String otp = OtpUtil.generateOtp();
            // send mail: same OTP flow, but the reset wording when it is for a forgotten password
            if (passwordReset) {
                emailingService.sendPasswordResetMail(email, otp);
            } else {
                emailingService.sendMail(email, otp);
            }

            // delete member's old otp
            otpRepository.deleteByMemberIdQuery(member.getMemberId());

            // insert new record to OTP table
            LocalDateTime issuedAt = LocalDateTime.now();
            LocalDateTime expirationDate = LocalDateTime.now().plusSeconds(60 * 2);
            otpRepository.createOTP(otp, issuedAt, expirationDate, member.getMemberId());
        } catch (MessagingException e) {
            throw new ApiException(ErrorCode.OTP_SEND_FAILED);
        }
        return "Send new OTP code Successfully";
    }


    // ---------------------------------------------------------------- tokens

    @Override
    @Transactional
    public AuthResponse login(AuthRequest authRequest) {
        String email = authRequest.getEmail();
        loginAttemptService.lockRemaining(email).ifPresent(remaining -> {
            throw locked(remaining);
        });

        Member member = memberRepository.findByEmail(email);
        if (member == null) {
            throw failedLogin(email, ErrorCode.WRONG_EMAIL);
        }
        if (!bCryptPasswordEncoder.matches(authRequest.getPassword(), member.getPassword())) {
            throw failedLogin(email, ErrorCode.WRONG_PASSWORD);
        }
        loginAttemptService.loginSucceeded(email);

        checkCanLogIn(member);
        return issueTokens(member);
    }

    @Override
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshTokenStore.Rotation rotation = refreshTokenStore.rotate(request.getRefreshToken());
        Member member = memberRepository.findMemberById(rotation.memberId());
        if (member == null) {
            throw new ApiException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        // the member may have been deleted, demoted or un-approved since logging in
        checkCanLogIn(member);
        String accessToken = jwtTokenProvider.generateAccessToken(member);
        return AuthMapper.toAuthResponse(accessToken, jwtTokenProvider.getAccessTokenTtlSeconds(),
                rotation.next(), refreshTokenStore.getTtlSeconds());
    }

    @Override
    @Transactional
    public void logout(RefreshTokenRequest request) {
        Integer memberId = refreshTokenStore.findMemberId(request.getRefreshToken());
        if (memberId != null) {
            refreshTokenStore.revokeAllFor(memberId);
        }
    }

    private AuthResponse issueTokens(Member member) {
        String accessToken = jwtTokenProvider.generateAccessToken(member);
        RefreshTokenStore.IssuedRefreshToken refreshToken = refreshTokenStore.issue(member.getMemberId(), member.getEmail());
        return AuthMapper.toAuthResponse(accessToken, jwtTokenProvider.getAccessTokenTtlSeconds(),
                refreshToken, refreshTokenStore.getTtlSeconds());
    }

    /** Records the failure; locks the account (423) on the last allowed attempt. */
    private ApiException failedLogin(String email, ErrorCode wrong) {
        int attemptsLeft = loginAttemptService.loginFailed(email);
        if (attemptsLeft == 0) {
            return locked(loginAttemptService.lockRemaining(email).orElse(Duration.ZERO));
        }
        return new ApiException(wrong, attemptsLeft);
    }

    private static ApiException locked(Duration remaining) {
        long minutes = Math.max(1, (remaining.toSeconds() + 59) / 60);
        return new ApiException(ErrorCode.ACCOUNT_LOCKED, minutes);
    }

    /** The checks login always made before issuing a token: a known role, and verified/approved. */
    private void checkCanLogIn(Member member) {
        if (!isValidRole(member.getRole())) {
            throw new ApiException(ErrorCode.ROLE_INVALID);
        }
        // for role admin, if didn't approved, means never verify otp
        if (member.getRole().equals(Roles.ROLE_ADMIN)) {
            if (!member.isApprove())
                throw new ApiException(ErrorCode.ADMIN_NOT_VERIFIED);
        } else if (member.getRole().equals(Roles.ROLE_USER) || member.getRole().equals(Roles.ROLE_SUB_ADMIN)) {
            if (!member.isApprove()) {
                if (!otpRepository.isVerifiedOTP(member.getMemberId())) {
                    throw new ApiException(ErrorCode.ACCOUNT_NOT_VERIFIED);
                } else {
                    throw new ApiException(ErrorCode.ACCOUNT_NOT_APPROVED);
                }
            }
        }
    }

    private boolean isValidRole(Roles role) {
        return role.equals(Roles.ROLE_USER) || role.equals(Roles.ROLE_SUB_ADMIN) || role.equals(Roles.ROLE_ADMIN);
    }
}
