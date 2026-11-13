package com.mcqgen.service;

import com.mcqgen.dto.Dtos.*;
import com.mcqgen.entity.Quiz;
import com.mcqgen.entity.QuizStatus;
import com.mcqgen.entity.User;
import com.mcqgen.exception.ApiException;
import com.mcqgen.repository.OtpTokenRepository;
import com.mcqgen.repository.QuizRepository;
import com.mcqgen.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProfileService {
    private final UserRepository users;
    private final QuizRepository quizzes;
    private final OtpTokenRepository otpTokens;
    private final PasswordEncoder encoder;

    public ProfileService(UserRepository users, QuizRepository quizzes, OtpTokenRepository otpTokens, PasswordEncoder encoder) {
        this.users = users; this.quizzes = quizzes; this.otpTokens = otpTokens; this.encoder = encoder;
    }

    public ProfileResponse get(Long userId) { return toProfile(load(userId)); }

    @Transactional
    public ProfileResponse update(Long userId, UpdateProfileRequest r) {
        User u = load(userId);
        u.setFullName(r.fullName().trim());
        return toProfile(u);
    }

    @Transactional
    public MessageResponse changePassword(Long userId, ChangePasswordRequest r) {
        User u = load(userId);
        if (!encoder.matches(r.currentPassword(), u.getPasswordHash()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        u.setPasswordHash(encoder.encode(r.newPassword()));
        return new MessageResponse("Password changed");
    }

    @Transactional
    public MessageResponse delete(Long userId, DeleteAccountRequest r) {
        User u = load(userId);
        if (!encoder.matches(r.password(), u.getPasswordHash()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is incorrect");
        quizzes.deleteByUserId(userId);
        otpTokens.deleteByEmail(u.getEmail());
        users.delete(u);
        return new MessageResponse("Account deleted");
    }

    private User load(Long id) { return users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found")); }

    private ProfileResponse toProfile(User u) {
        List<Quiz> done = quizzes.findByUserIdAndStatusOrderByCompletedAtDesc(u.getId(), QuizStatus.COMPLETED);
        double avg = done.stream().mapToDouble(Quiz::getPercentage).average().orElse(0);
        double best = done.stream().mapToDouble(Quiz::getPercentage).max().orElse(0);
        Map<String, Long> counts = done.stream().collect(Collectors.groupingBy(q -> q.getTopic().toLowerCase(), Collectors.counting()));
        String top = counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        return new ProfileResponse(u.getId(), u.getFullName(), u.getEmail(), u.getCreatedAt(),
            new Stats(done.size(), Math.round(avg * 10) / 10.0, best, top));
    }
}
