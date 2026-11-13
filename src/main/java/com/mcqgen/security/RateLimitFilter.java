package com.mcqgen.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;

/** Per-IP limits. Sensitive auth endpoints get tight limits; everything else a generous ceiling. */
public class RateLimitFilter extends OncePerRequestFilter {
    private static final Set<String> OTP_SENDERS = Set.of("/api/auth/register", "/api/auth/resend-otp", "/api/auth/forgot-password");
    private static final Set<String> AUTH_ATTEMPTS = Set.of("/api/auth/login", "/api/auth/verify-otp", "/api/auth/reset-password");

    private final RateLimiter limiter;
    public RateLimitFilter(RateLimiter limiter) { this.limiter = limiter; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return "OPTIONS".equals(req.getMethod()) || !req.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        String ip = req.getRemoteAddr();
        long wait;
        if (OTP_SENDERS.contains(path)) wait = limiter.tryConsume("otp-send:" + ip, 6, Duration.ofMinutes(1));
        else if (AUTH_ATTEMPTS.contains(path)) wait = limiter.tryConsume("auth:" + ip, 10, Duration.ofMinutes(1));
        else wait = limiter.tryConsume("api:" + ip, 120, Duration.ofMinutes(1));

        if (wait > 0) {
            res.setStatus(429);
            res.setHeader("Retry-After", String.valueOf(wait));
            res.setContentType("application/json");
            res.setCharacterEncoding(StandardCharsets.UTF_8.name());
            res.getWriter().write("{\"message\":\"Too many requests. Try again in " + wait + "s.\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
