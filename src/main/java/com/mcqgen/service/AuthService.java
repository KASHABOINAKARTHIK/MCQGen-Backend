package com.mcqgen.service;

import com.mcqgen.dto.Dtos.*;
import com.mcqgen.entity.OtpPurpose;
import com.mcqgen.entity.OtpToken;
import com.mcqgen.entity.User;
import com.mcqgen.exception.ApiException;
import com.mcqgen.exception.RateLimitException;
import com.mcqgen.repository.UserRepository;
import com.mcqgen.security.JwtService;
import com.mcqgen.security.RateLimiter;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.time.Duration;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final OtpService otp;
    private final RateLimiter limiter;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, OtpService otp, RateLimiter limiter) {
        this.users = users; this.encoder = encoder; this.jwt = jwt; this.otp = otp; this.limiter = limiter;
    }

    /** Step 1 of signup: nothing is stored in `users`; the details wait in an expiring OTP record. */
    public OtpChallenge register(RegisterRequest r) {
        String email = norm(r.email());
        if (users.existsByEmailIgnoreCase(email)) throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        return otp.issue(email, OtpPurpose.REGISTER, r.fullName().trim(), encoder.encode(r.password()));
    }

    public OtpChallenge resendRegisterOtp(String rawEmail) {
        String email = norm(rawEmail);
        OtpToken pending = otp.findPending(email, OtpPurpose.REGISTER);
        if (pending == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Your signup has expired. Please start again.");
        return otp.issue(email, OtpPurpose.REGISTER, pending.getPendingFullName(), pending.getPendingPasswordHash());
    }

    /** Step 2 of signup: the account is created only now. */
    // Not @Transactional: a failed attempt must keep its incremented counter (OtpService owns that transaction).
    public AuthResponse verifyRegistration(VerifyOtpRequest r) {
        String email = norm(r.email());
        OtpToken t = otp.verifyAndConsume(email, OtpPurpose.REGISTER, r.otp());
        if (users.existsByEmailIgnoreCase(email)) throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        User u = new User();
        u.setFullName(t.getPendingFullName());
        u.setEmail(email);
        u.setPasswordHash(t.getPendingPasswordHash());
        users.save(u);
        return session(u);
    }

    public AuthResponse login(LoginRequest r) {
        String email = norm(r.email());
        long wait = limiter.tryConsume("login:" + email, 8, Duration.ofMinutes(15));
        if (wait > 0) throw new RateLimitException(wait, "Too many sign-in attempts. Try again in " + wait + "s.");
        User u = users.findByEmailIgnoreCase(email)
            .filter(x -> encoder.matches(r.password(), x.getPasswordHash()))
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return session(u);
    }

    /** Always answers the same way so the endpoint cannot be used to discover registered emails. */
    public OtpChallenge forgotPassword(String rawEmail) {
        String email = norm(rawEmail);
        var user = users.findByEmailIgnoreCase(email);
        if (user.isPresent()) return otp.issue(email, OtpPurpose.RESET, user.get().getFullName(), null);
        return new OtpChallenge(email, "If that email has an account, we sent a 6-digit code to " + email + ".", 600, 60);
    }

    public MessageResponse resetPassword(ResetRequest r) {
        String email = norm(r.email());
        otp.verifyAndConsume(email, OtpPurpose.RESET, r.otp());
        User u = users.findByEmailIgnoreCase(email).orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "That code is invalid or has expired. Request a new one."));
        u.setPasswordHash(encoder.encode(r.newPassword()));
        users.save(u);
        return new MessageResponse("Password updated. You can sign in now.");
    }

    private AuthResponse session(User u) {
        return new AuthResponse(jwt.generate(u.getId(), u.getEmail()), new UserDto(u.getId(), u.getFullName(), u.getEmail()));
    }
    private static String norm(String email) { return email.trim().toLowerCase(); }
}
