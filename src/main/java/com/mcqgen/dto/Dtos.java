package com.mcqgen.dto;

import com.mcqgen.entity.Difficulty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public final class Dtos {
    private Dtos() {}

    // ---- auth
    public record RegisterRequest(@NotBlank @Size(max = 100) String fullName,
                                  @NotBlank @Email @Size(max = 190) String email,
                                  @NotBlank @Size(min = 8, max = 100) String password) {}
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record VerifyOtpRequest(@NotBlank @Email String email, @NotBlank @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String otp) {}
    public record EmailRequest(@NotBlank @Email String email) {}
    public record ResetRequest(@NotBlank @Email String email,
                               @NotBlank @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String otp,
                               @NotBlank @Size(min = 8, max = 100) String newPassword) {}
    public record UserDto(Long id, String fullName, String email) {}
    public record AuthResponse(String token, UserDto user) {}
    public record MessageResponse(String message) {}
    /** Returned whenever an OTP is (or appears to be) sent. */
    public record OtpChallenge(String email, String message, long expiresInSeconds, long resendAfterSeconds) {}

    // ---- quiz
    public record GenerateRequest(@NotBlank @Size(max = 120) String topic,
                                  @NotNull Difficulty difficulty,
                                  @Min(5) @Max(20) int numberOfQuestions) {}
    public record PublicQuestion(String id, String questionText, List<String> options) {}
    public record GenerateResponse(Long quizId, String topic, Difficulty difficulty, int durationSeconds, int secondsRemaining,
                                   List<PublicQuestion> questions) {}
    public record Answer(@NotBlank String questionId, @Min(0) @Max(3) int selectedIndex) {}
    public record SubmitRequest(@NotNull Long quizId, @NotNull List<@Valid Answer> responses) {}
    public record BreakdownItem(String questionId, String questionText, List<String> options,
                                int selectedIndex, int correctIndex, boolean correct, String explanation) {}
    public record QuizResult(Long quizId, String topic, Difficulty difficulty, int totalQuestions, int correctCount,
                             int incorrectCount, double percentage, Instant completedAt, List<BreakdownItem> breakdown) {}
    public record HistoryItem(Long id, String topic, Difficulty difficulty, int correctCount, int totalQuestions,
                              double percentage, Instant completedAt) {}

    // ---- profile
    public record Stats(int totalQuizzes, double averagePercentage, double bestPercentage, String topTopic) {}
    public record ProfileResponse(Long id, String fullName, String email, Instant createdAt, Stats stats) {}
    public record UpdateProfileRequest(@NotBlank @Size(max = 100) String fullName) {}
    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 100) String newPassword) {}
    public record DeleteAccountRequest(@NotBlank String password) {}
}
