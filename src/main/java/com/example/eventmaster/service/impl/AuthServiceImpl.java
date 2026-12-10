package com.example.eventmaster.service.impl;

import com.example.eventmaster.dto.request.authentication.AdminRequest;
import com.example.eventmaster.dto.request.authentication.AuthRequest;
import com.example.eventmaster.dto.request.authentication.ForgetPasswordRequest;
import com.example.eventmaster.dto.request.authentication.RefreshTokenRequest;
import com.example.eventmaster.dto.request.authentication.UserRequest;
import com.example.eventmaster.dto.response.authentication.AuthResponse;
import com.example.eventmaster.dto.response.authentication.RegisterResponse;
import com.example.eventmaster.entity.OtpEntity;
import com.example.eventmaster.entity.enums.Roles;
import com.example.eventmaster.exception.AccountLockedException;
import com.example.eventmaster.exception.BadRequestException;
import com.example.eventmaster.exception.NotFoundException;
import com.example.eventmaster.exception.UnauthorizedException;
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
            throw new BadRequestException("This email is already register");

        //check password and confirm password matched
        if(!adminRequest.getPassword().equals(adminRequest.getConfirmPassword())){
            throw new BadRequestException("Password and Confirm password do not matched");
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
            throw new BadRequestException("This email is already register");

        // validate phone
        Validation.validatePhoneNumber(userRequest.getPhone());

        //check password and confirm password matched
        if(!userRequest.getPassword().equals(userRequest.getConfirmPassword()))
            throw new BadRequestException("Password and Confirm password do not matched");

        // get org_id by org_code
        Integer orgId = organizationRepository.getOrgIdByOrgCode(userRequest.getOrgCode());
        if (orgId == null){
            throw new NotFoundException("Organization code is not found");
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
            throw new NotFoundException("OTP code is not found");
        }else {
            // check email have or not
            Member member = memberRepository.findByEmail(email);
            if (member == null){
                throw new NotFoundException("Member not found");
            }

            // check member's OTP or not
            if(otpRepository.findFirstByOtpCodeAndMemberIdOrderByIssuedAtDesc(otp, member.getMemberId()).isEmpty())
                throw new BadRequestException("This OTP code is not match with your email");

            // check verify otp code or not
            boolean isVerify = otpRepository.isVerifiedOTP(member.getMemberId());
            if(!isVerify)
                throw new BadRequestException("OTP code is not verified");

            // check password match or not
            if(!forgetPasswordRequest.getConfirmPassword().equals(forgetPasswordRequest.getPassword())){
                throw new BadRequestException("Password and Confirm password do not matched");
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
            throw new NotFoundException("Wrong OTP code");
        // check otp is member opt or not
        Member member = memberRepository.findByEmail(email);
        if(member == null)
            throw new NotFoundException("Email does not exist");
        OtpEntity memberOtp = otpRepository
                .findFirstByOtpCodeAndMemberIdOrderByIssuedAtDesc(otp, member.getMemberId())
                .orElseThrow(() -> new NotFoundException("Wrong OTP code"));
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
            throw new BadRequestException("OTP code is expired");
    }

    @Override
    @Transactional
    public String resendOTP(String email, boolean passwordReset) {
        Member member = memberRepository.findByEmail(email);
        if(member == null)
            throw new NotFoundException("Email does not exist");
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
            throw new RuntimeException("Unable to send OTP code.");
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
            throw failedLogin(email, "Wrong Email");
        }
        if (!bCryptPasswordEncoder.matches(authRequest.getPassword(), member.getPassword())) {
            throw failedLogin(email, "Wrong Password");
        }
        loginAttemptService.loginSucceeded(email);

        checkCanLogIn(member);
        return issueTokens(member);
    }

    @Override
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshTokenStore.Rotation rotation = refreshTokenStore.rotate(request.getRefreshToken());
        Member member = memberRepository.findMemberById(rotation.memberId());
        if (member == null) {
            throw new UnauthorizedException("Refresh token is invalid or expired");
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
    private RuntimeException failedLogin(String email, String reason) {
        int attemptsLeft = loginAttemptService.loginFailed(email);
        if (attemptsLeft == 0) {
            return locked(loginAttemptService.lockRemaining(email).orElse(Duration.ZERO));
        }
        return new BadRequestException(reason + " (" + attemptsLeft + (attemptsLeft == 1 ? " attempt" : " attempts") + " left)");
    }

    private static AccountLockedException locked(Duration remaining) {
        long minutes = Math.max(1, (remaining.toSeconds() + 59) / 60);
        return new AccountLockedException("Too many failed login attempts. Try again in " + minutes
                + (minutes == 1 ? " minute." : " minutes."));
    }

    /** The checks login always made before issuing a token: a known role, and verified/approved. */
    private void checkCanLogIn(Member member) {
        if (!isValidRole(member.getRole())) {
            throw new NotFoundException("Role is invalid");
        }
        // for role admin, if didn't approved, means never verify otp
        if (member.getRole().equals(Roles.ROLE_ADMIN)) {
            if (!member.isApprove())
                throw new BadRequestException("This account is not verified otp code");
        } else if (member.getRole().equals(Roles.ROLE_USER) || member.getRole().equals(Roles.ROLE_SUB_ADMIN)) {
            if (!member.isApprove()) {
                if (!otpRepository.isVerifiedOTP(member.getMemberId())) {
                    throw new BadRequestException("This account is not verified yet");
                } else {
                    throw new BadRequestException("This account is not approved yet");
                }
            }
        }
    }

    private boolean isValidRole(Roles role) {
        return role.equals(Roles.ROLE_USER) || role.equals(Roles.ROLE_SUB_ADMIN) || role.equals(Roles.ROLE_ADMIN);
    }
}
