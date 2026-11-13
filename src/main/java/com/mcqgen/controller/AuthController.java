package com.mcqgen.controller;

import com.mcqgen.dto.Dtos.*;
import com.mcqgen.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register")
    public OtpChallenge register(@Valid @RequestBody RegisterRequest r) { return auth.register(r); }

    @PostMapping("/resend-otp")
    public OtpChallenge resend(@Valid @RequestBody EmailRequest r) { return auth.resendRegisterOtp(r.email()); }

    @PostMapping("/verify-otp")
    public AuthResponse verify(@Valid @RequestBody VerifyOtpRequest r) { return auth.verifyRegistration(r); }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest r) { return auth.login(r); }

    @PostMapping("/forgot-password")
    public OtpChallenge forgot(@Valid @RequestBody EmailRequest r) { return auth.forgotPassword(r.email()); }

    @PostMapping("/reset-password")
    public MessageResponse reset(@Valid @RequestBody ResetRequest r) { return auth.resetPassword(r); }
}
