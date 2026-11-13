package com.mcqgen.repository;

import com.mcqgen.entity.Quiz;
import com.mcqgen.entity.QuizStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface QuizRepository extends JpaRepository<Quiz, Long> {
    Optional<Quiz> findByIdAndUserId(Long id, Long userId);
    List<Quiz> findByUserIdAndStatusOrderByCompletedAtDesc(Long userId, QuizStatus status);
    long deleteByStatusAndCreatedAtBefore(QuizStatus status, Instant before);
    long deleteByUserId(Long userId);
}
