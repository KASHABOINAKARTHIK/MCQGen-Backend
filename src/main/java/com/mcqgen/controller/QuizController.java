package com.mcqgen.controller;

import com.mcqgen.dto.Dtos.*;
import com.mcqgen.entity.User;
import com.mcqgen.service.QuizService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/quiz")
public class QuizController {
    private final QuizService quiz;
    public QuizController(QuizService quiz) { this.quiz = quiz; }

    @PostMapping("/generate")
    public GenerateResponse generate(@AuthenticationPrincipal User u, @Valid @RequestBody GenerateRequest r) { return quiz.generate(u, r); }

    @PostMapping("/submit")
    public QuizResult submit(@AuthenticationPrincipal User u, @Valid @RequestBody SubmitRequest r) { return quiz.submit(u, r); }

    @GetMapping("/history")
    public List<HistoryItem> history(@AuthenticationPrincipal User u) { return quiz.history(u); }

    @GetMapping("/history/{id}")
    public QuizResult detail(@AuthenticationPrincipal User u, @PathVariable Long id) { return quiz.detail(u, id); }
}
