package com.mcqgen.service;

import com.mcqgen.dto.Dtos.OtpChallenge;
import com.mcqgen.entity.OtpPurpose;
import com.mcqgen.entity.OtpToken;
import com.mcqgen.exception.ApiException;
import com.mcqgen.exception.RateLimitException;
import com.mcqgen.repository.OtpTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Issues and verifies one-time codes. Codes are 6 digits from a CSPRNG, stored only as an HMAC (a bare hash of a
 * 6-digit value would be trivially brute-forced), expire after a fixed TTL, and are invalidated after too many wrong guesses.
 */
@Service
public class OtpService {
    private static final String INVALID = "That code is invalid or has expired. Request a new one.";

    private final OtpTokenRepository repo;
    private final MailService mail;
    private final SecretKeySpec key;
    private final Duration ttl, cooldown;
    private final int maxAttempts, maxSendsPerHour;
    private final SecureRandom random = new SecureRandom();

    public OtpService(OtpTokenRepository repo, MailService mail,
                      @Value("${app.otp.secret}") String secret,
                      @Value("${app.otp.ttl-minutes}") long ttlMinutes,
                      @Value("${app.otp.resend-cooldown-seconds}") long cooldownSeconds,
                      @Value("${app.otp.max-attempts}") int maxAttempts,
                      @Value("${app.otp.max-sends-per-hour}") int maxSendsPerHour) {
        if (secret.length() < 32) throw new IllegalStateException("app.otp.secret must be at least 32 characters");
        this.repo = repo; this.mail = mail;
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.ttl = Duration.ofMinutes(ttlMinutes);
        this.cooldown = Duration.ofSeconds(cooldownSeconds);
        this.maxAttempts = maxAttempts; this.maxSendsPerHour = maxSendsPerHour;
    }

    /** Creates or refreshes the OTP for (email, purpose) and emails it. pendingName/pendingHash are only used for REGISTER. */
    public OtpChallenge issue(String email, OtpPurpose purpose, String name, String pendingPasswordHash) {
        Instant now = Instant.now();
        OtpToken t = repo.findByEmailAndPurpose(email, purpose).orElseGet(() -> {
            OtpToken n = new OtpToken();
            n.setEmail(email); n.setPurpose(purpose); n.setSendWindowStart(now);
            return n;
        });
        if (t.getLastSentAt() != null) {
            long wait = cooldown.getSeconds() - Duration.between(t.getLastSentAt(), now).getSeconds();
            if (wait > 0) throw new RateLimitException(wait, "Please wait " + wait + "s before requesting another code.");
        }
        if (t.getSendWindowStart().plus(Duration.ofHours(1)).isBefore(now)) { t.setSendWindowStart(now); t.setSendCount(0); }
        if (t.getSendCount() >= maxSendsPerHour) {
            long wait = Duration.between(now, t.getSendWindowStart().plus(Duration.ofHours(1))).getSeconds();
            throw new RateLimitException(wait, "Too many codes requested. Please try again later.");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        t.setCodeHash(hmac(email, purpose, code));
        t.setExpiresAt(now.plus(ttl));
        t.setAttempts(0);
        t.setSendCount(t.getSendCount() + 1);
        t.setLastSentAt(now);
        if (purpose == OtpPurpose.REGISTER) { t.setPendingFullName(name); t.setPendingPasswordHash(pendingPasswordHash); }
        repo.save(t);

        try {
            mail.sendOtp(email, name, purpose, code, ttl.toMinutes());
        } catch (ApiException e) {
            t.setLastSentAt(null);            // do not punish the user for our delivery failure
            repo.save(t);
            throw e;
        }
        return new OtpChallenge(email, "We sent a 6-digit code to " + email + ".", ttl.getSeconds(), cooldown.getSeconds());
    }

    /** Checks the code and consumes the token. Returns the token (holding pending signup data) on success. */
    @Transactional(noRollbackFor = ApiException.class)
    public OtpToken verifyAndConsume(String email, OtpPurpose purpose, String code) {
        OtpToken t = repo.findByEmailAndPurpose(email, purpose).orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, INVALID));
        if (t.getExpiresAt().isBefore(Instant.now())) {
            repo.delete(t);
            throw new ApiException(HttpStatus.BAD_REQUEST, INVALID);
        }
        if (!MessageDigest.isEqual(t.getCodeHash().getBytes(StandardCharsets.UTF_8), hmac(email, purpose, code).getBytes(StandardCharsets.UTF_8))) {
            t.setAttempts(t.getAttempts() + 1);
            if (t.getAttempts() >= maxAttempts) {
                repo.delete(t);
                throw new ApiException(HttpStatus.BAD_REQUEST, "Too many incorrect attempts. Request a new code.");
            }
            repo.save(t);
            int left = maxAttempts - t.getAttempts();
            throw new ApiException(HttpStatus.BAD_REQUEST, "Incorrect code. " + left + (left == 1 ? " attempt" : " attempts") + " left.");
        }
        repo.delete(t);
        return t;
    }

    public OtpToken findPending(String email, OtpPurpose purpose) {
        return repo.findByEmailAndPurpose(email, purpose).orElse(null);
    }

    /** Unverified signups simply disappear once their code expires, so nothing blocks a fresh signup later. */
    @Scheduled(fixedDelay = 300_000)
    @Transactional
    public void purgeExpired() {
        repo.deleteByExpiresAtBefore(Instant.now());
    }

    private String hmac(String email, OtpPurpose purpose, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal((email + '|' + purpose + '|' + code).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
