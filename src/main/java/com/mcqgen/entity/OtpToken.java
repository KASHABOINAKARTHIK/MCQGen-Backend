package com.mcqgen.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

/**
 * One live OTP per (email, purpose). For REGISTER it also holds the pending signup details, so no
 * user row exists until the code is verified; expired rows are purged by a scheduled job.
 */
@Entity
@Table(name = "otp_tokens", uniqueConstraints = @UniqueConstraint(columnNames = {"email", "purpose"}))
@Getter @Setter @NoArgsConstructor
public class OtpToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 190)
    private String email;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12)
    private OtpPurpose purpose;
    @Column(nullable = false, length = 64)
    private String codeHash;
    @Column(nullable = false)
    private Instant expiresAt;
    private int attempts;
    private int sendCount;
    private Instant sendWindowStart;
    private Instant lastSentAt;
    @Column(length = 100)
    private String pendingFullName;
    private String pendingPasswordHash;
}
