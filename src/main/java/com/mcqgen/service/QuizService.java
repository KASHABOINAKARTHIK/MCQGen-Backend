package com.mcqgen.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcqgen.dto.Dtos.*;
import com.mcqgen.entity.Quiz;
import com.mcqgen.entity.QuizStatus;
import com.mcqgen.entity.User;
import com.mcqgen.exception.ApiException;
import com.mcqgen.exception.RateLimitException;
import com.mcqgen.security.RateLimiter;
import com.mcqgen.repository.QuizRepository;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class QuizService {
    private final QuizRepository quizzes;
    private final GeminiClient gemini;
    private final ObjectMapper om;
    private final RateLimiter limiter;
    /** Allowance for network latency when a client auto-submits exactly at the deadline. */
    private static final long GRACE_SECONDS = 20;

    public QuizService(QuizRepository quizzes, GeminiClient gemini, ObjectMapper om, RateLimiter limiter) {
        this.quizzes = quizzes; this.gemini = gemini; this.om = om; this.limiter = limiter;
    }

    public GenerateResponse generate(User user, GenerateRequest req) {
        long wait = limiter.tryConsume("gen-min:" + user.getId(), 5, Duration.ofMinutes(1));
        if (wait == 0) wait = limiter.tryConsume("gen-day:" + user.getId(), 60, Duration.ofDays(1));
        if (wait > 0) throw new RateLimitException(wait, "You are generating quizzes too quickly. Try again in " + wait + "s.");
        String topic = req.topic().trim();
        List<Question> qs = gemini.generate(topic, req.difficulty(), req.numberOfQuestions());
        Quiz q = new Quiz();
        q.setUser(user);
        q.setTopic(topic);
        q.setDifficulty(req.difficulty());
        q.setTotalQuestions(qs.size());
        q.setQuestionsJson(write(qs));
        int duration = qs.size() * req.difficulty().secondsPerQuestion();
        q.setDurationSeconds(duration);
        q.setExpiresAt(q.getCreatedAt().plusSeconds(duration));
        quizzes.save(q);
        var pub = qs.stream().map(x -> new PublicQuestion(x.id(), x.questionText(), x.options())).toList();
        return new GenerateResponse(q.getId(), topic, q.getDifficulty(), duration, duration, pub);   // correct answers stay server-side
    }

    @Transactional
    public QuizResult submit(User user, SubmitRequest req) {
        Quiz q = owned(user, req.quizId());
        if (q.getStatus() == QuizStatus.COMPLETED) throw new ApiException(HttpStatus.CONFLICT, "This quiz was already submitted");
        if (q.getExpiresAt() != null && Instant.now().isAfter(q.getExpiresAt().plusSeconds(GRACE_SECONDS)))
            throw new ApiException(HttpStatus.GONE, "The time limit has passed, so this attempt was not recorded.");
        List<Question> qs = readQuestions(q);
        Map<String, Integer> sel = new HashMap<>();
        for (Answer a : req.responses()) sel.put(a.questionId(), a.selectedIndex());
        int correct = 0;
        for (Question x : qs) if (sel.getOrDefault(x.id(), -1) == x.correctIndex()) correct++;
        q.setCorrectCount(correct);
        q.setPercentage(Math.round(correct * 1000.0 / qs.size()) / 10.0);
        q.setResponsesJson(write(sel));
        q.setStatus(QuizStatus.COMPLETED);
        q.setCompletedAt(Instant.now());
        return toResult(q, qs, sel);
    }

    public List<HistoryItem> history(User user) {
        return quizzes.findByUserIdAndStatusOrderByCompletedAtDesc(user.getId(), QuizStatus.COMPLETED).stream()
            .map(q -> new HistoryItem(q.getId(), q.getTopic(), q.getDifficulty(), q.getCorrectCount(),
                q.getTotalQuestions(), q.getPercentage(), q.getCompletedAt())).toList();
    }

    public QuizResult detail(User user, Long id) {
        Quiz q = owned(user, id);
        if (q.getStatus() != QuizStatus.COMPLETED) throw new ApiException(HttpStatus.NOT_FOUND, "Quiz not found");
        Map<String, Integer> sel = read(q.getResponsesJson(), new TypeReference<>() {});
        return toResult(q, readQuestions(q), sel);
    }

    /** Abandoned (never submitted) quizzes are never part of history; purge them hourly. */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void purgeAbandoned() {
        quizzes.deleteByStatusAndCreatedAtBefore(QuizStatus.GENERATED, Instant.now().minus(Duration.ofHours(24)));
    }

    // ---- helpers
    private Quiz owned(User user, Long id) {
        return quizzes.findByIdAndUserId(id, user.getId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Quiz not found"));
    }
    private List<Question> readQuestions(Quiz q) { return read(q.getQuestionsJson(), new TypeReference<>() {}); }

    private QuizResult toResult(Quiz q, List<Question> qs, Map<String, Integer> sel) {
        List<BreakdownItem> b = qs.stream().map(x -> {
            int s = sel.getOrDefault(x.id(), -1);
            return new BreakdownItem(x.id(), x.questionText(), x.options(), s, x.correctIndex(), s == x.correctIndex(), x.explanation());
        }).toList();
        return new QuizResult(q.getId(), q.getTopic(), q.getDifficulty(), qs.size(), q.getCorrectCount(),
            qs.size() - q.getCorrectCount(), q.getPercentage(), q.getCompletedAt(), b);
    }
    private String write(Object o) { try { return om.writeValueAsString(o); } catch (Exception e) { throw new IllegalStateException(e); } }
    private <T> T read(String s, TypeReference<T> t) { try { return om.readValue(s, t); } catch (Exception e) { throw new IllegalStateException(e); } }
}
