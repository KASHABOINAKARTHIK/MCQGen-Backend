package com.mcqgen.exception;

import org.springframework.http.HttpStatus;

public class RateLimitException extends ApiException {
    private final long retryAfterSeconds;
    public RateLimitException(long retryAfterSeconds, String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }
    public long getRetryAfterSeconds() { return retryAfterSeconds; }
}
