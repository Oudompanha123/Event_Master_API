package com.example.eventmaster.controller;

import com.example.eventmaster.dto.request.authentication.AdminRequest;
import com.example.eventmaster.dto.request.authentication.AuthRequest;
import com.example.eventmaster.dto.request.authentication.ForgetPasswordRequest;
import com.example.eventmaster.dto.request.authentication.RefreshTokenRequest;
import com.example.eventmaster.dto.request.authentication.UserRequest;
import com.example.eventmaster.dto.response.GetResponse;
import com.example.eventmaster.dto.response.PostResponse;
import com.example.eventmaster.dto.response.UpdateResponse;
import com.example.eventmaster.service.AuthService;
import com.example.eventmaster.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@AllArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final MemberService memberService;

    @PostMapping("/login")
    @Operation(summary = "Login: returns an access token (15 min) and a refresh token (7 days). 5 wrong passwords lock the account for 15 minutes.")
    public ResponseEntity<?> authenticate(@RequestBody @Valid AuthRequest authRequest) {
        return GetResponse.getResponse("Login successfully", authService.login(authRequest));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a refresh token for a new access token and refresh token (the old refresh token stops working)")
    public ResponseEntity<?> refresh(@RequestBody @Valid RefreshTokenRequest request) {
        return GetResponse.getResponse("Token refreshed successfully", authService.refresh(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout: revokes every refresh token of the member")
    public ResponseEntity<?> logout(@RequestBody @Valid RefreshTokenRequest request) {
        authService.logout(request);
        return GetResponse.getResponse("Logout successfully", null);
    }

    @PostMapping("/admin-register")
    @Operation(summary = "Register for admin")
    public ResponseEntity<?> adminRegister(@RequestBody @Valid AdminRequest adminRequest){
        return PostResponse.postResponse("Register successfully as admin", authService.adminRegister(adminRequest));
    }

    @PostMapping("/user-register")
    @Operation(summary = "Register for user")
    public ResponseEntity<?> userRegister(@RequestBody @Valid UserRequest userRequest){
        return PostResponse.postResponse("Register successfully as user", authService.userRegister(userRequest));

    }
    @PutMapping("/set-new-password")
    @Operation(summary = "Set new password")
    public ResponseEntity<?> forgetPassword(
            @Parameter(description = "Format : 1234")
            @RequestParam @NotBlank @NotNull @Pattern(regexp = "^\\d{4}$", message = "OTP is 4 digits and must be number") String otp,
            @Parameter(description = "Format : example@gmail.com")
            @RequestParam @NotBlank @NotBlank @Email(message = "Invalid email format")
            String email,
            @RequestBody @Valid ForgetPasswordRequest forgetPasswordRequest
    ){
        return UpdateResponse.updateResponse(authService.forgetPassword(otp, email, forgetPasswordRequest), null);
    }

    @PutMapping("/verify")
    @Operation(summary = "Verify email by OTP code")
    public ResponseEntity<?> verifyOTP(
            @Parameter(description = "Format : 1234")
            @RequestParam @NotBlank @NotNull @Pattern(regexp = "^\\d{4}$", message = "OTP is 4 digits and must be number") String otp,
            @Parameter(description = "Format : example@gmail.com")
            @RequestParam @NotBlank @NotNull @Size(min = 11, max = 40) @Email(message = "Invalid email format")
            String email
    ){
        return UpdateResponse.updateResponse(authService.verifyOTP(otp, email), null);
    }

    @PostMapping("/resend")
    @Operation(summary = "Resend OTP code to email")
    public ResponseEntity<?> resendOTP(
            @Parameter(description = "Format : example@gmail.com")
            @RequestParam @NotBlank @NotBlank @Size(min = 11, max = 40)
            @Email(message = "Invalid email format")
            String email,
            @Parameter(description = "verify (default): account verification email. reset: forgot-password email")
            @RequestParam(defaultValue = "verify")
            @Pattern(regexp = "^(verify|reset)$", message = "purpose must be verify or reset")
            String purpose
    ){
        return PostResponse.postResponse(authService.resendOTP(email, "reset".equals(purpose)), null);
    }

    @GetMapping("/org/{code}")
    @Operation(summary = "Get organization by organization code")
    public ResponseEntity<?> getOrganizationByCode(
            @Size(min = 6, max = 6, message = "Organization code must be 6 lengths")
            @Parameter(description = "Format : 12v9d0")
            @PathVariable(name = "code") @NotBlank @NotNull String orgCode
    ){
        return GetResponse.getResponse("Get organization successfully", memberService.getOrganizationByCode(orgCode));
    }

}
