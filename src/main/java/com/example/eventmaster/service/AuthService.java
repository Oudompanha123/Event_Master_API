package com.example.eventmaster.service;

import com.example.eventmaster.dto.request.authentication.AdminRequest;
import com.example.eventmaster.dto.request.authentication.AuthRequest;
import com.example.eventmaster.dto.request.authentication.ForgetPasswordRequest;
import com.example.eventmaster.dto.request.authentication.RefreshTokenRequest;
import com.example.eventmaster.dto.request.authentication.UserRequest;
import com.example.eventmaster.dto.response.authentication.AuthResponse;
import com.example.eventmaster.dto.response.authentication.RegisterResponse;

/** Sign-up, OTP verification, password reset, and the access/refresh token lifecycle. */
public interface AuthService {
    RegisterResponse adminRegister(AdminRequest adminRequest);

    RegisterResponse userRegister(UserRequest userRequest);

    String verifyOTP(String otp, String email);

    String resendOTP(String email, boolean passwordReset);

    String forgetPassword(String otp, String email, ForgetPasswordRequest forgetPasswordRequest);

    /** Checks the password (5 failures lock the account) and issues an access + refresh token. */
    AuthResponse login(AuthRequest authRequest);

    /** Exchanges a refresh token for a new access + refresh token. */
    AuthResponse refresh(RefreshTokenRequest request);

    /** Revokes every refresh token of the member the given token belongs to. */
    void logout(RefreshTokenRequest request);
}
