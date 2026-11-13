package com.mcqgen.repository;

import com.mcqgen.entity.OtpPurpose;
import com.mcqgen.entity.OtpToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.Optional;

public interface OtpTokenRepository extends JpaRepository<OtpToken, Long> {
    Optional<OtpToken> findByEmailAndPurpose(String email, OtpPurpose purpose);
    long deleteByExpiresAtBefore(Instant cutoff);
    long deleteByEmail(String email);
}
