package com.mcqgen.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

/** A generated quiz. Only COMPLETED quizzes appear in history; abandoned ones are purged by a scheduled job. */
@Entity
@Table(name = "quizzes")
@Getter @Setter @NoArgsConstructor
public class Quiz {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @Column(nullable = false, length = 120)
    private String topic;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10)
    private Difficulty difficulty;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12)
    private QuizStatus status = QuizStatus.GENERATED;
    /** Full questions incl. correct answers; never sent to the client before submit. */
    @Column(columnDefinition = "LONGTEXT", nullable = false)
    private String questionsJson;
    @Column(columnDefinition = "LONGTEXT")
    private String responsesJson;
    private int totalQuestions;
    /** Time limit in seconds, and the server-side deadline derived from it. */
    private int durationSeconds;
    private Instant expiresAt;
    private int correctCount;
    private double percentage;
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
    private Instant completedAt;
}
