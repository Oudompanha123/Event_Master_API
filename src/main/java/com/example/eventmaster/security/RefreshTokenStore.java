package com.example.eventmaster.security;

import com.example.eventmaster.exception.ApiException;
import com.example.eventmaster.exception.ErrorCode;
import com.example.eventmaster.entity.RefreshTokenEntity;
import com.example.eventmaster.entity.RefreshTokenEntity.RevokeReason;
import com.example.eventmaster.repository.RefreshTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issues, rotates and revokes refresh tokens.
 *
 * <p>A refresh token is a JWT signed by {@link JwtTokenProvider} ({@code typ=refresh}, with a
 * random {@code jti}); only its SHA-256 hash is stored, so the database can revoke it. Each token
 * works once: {@link #rotate} revokes it and issues the next one. Presenting a token that was
 * already exchanged means it was copied, so every token of that member is revoked (they have to
 * log in again). A short grace period lets two requests that refresh at the same moment with
 * the same token both succeed instead of logging the member out.
 */
@Slf4j
@Component
public class RefreshTokenStore {
    private final RefreshTokenRepository repository;
    private final JwtTokenProvider jwtTokenProvider;
    private final JdbcTemplate jdbcTemplate;
    private final Duration ttl;
    private final Duration reuseGrace;
    private final Clock clock;

    /** A freshly issued token: the raw value is only ever returned to the client, never stored. */
    public record IssuedRefreshToken(String token, Instant expiresAt) {
    }

    /** Result of a successful rotation: whose token it was, and the replacement. */
    public record Rotation(Integer memberId, IssuedRefreshToken next) {
    }

    @Autowired
    public RefreshTokenStore(RefreshTokenRepository repository,
                             JwtTokenProvider jwtTokenProvider,
                             JdbcTemplate jdbcTemplate,
                             @Value("${jwt.refresh-token-ttl-seconds:604800}") long ttlSeconds,
                             @Value("${jwt.refresh-token-reuse-grace-seconds:120}") long reuseGraceSeconds) {
        this(repository, jwtTokenProvider, jdbcTemplate, Duration.ofSeconds(ttlSeconds), Duration.ofSeconds(reuseGraceSeconds), Clock.systemUTC());
    }

    RefreshTokenStore(RefreshTokenRepository repository, JwtTokenProvider jwtTokenProvider, JdbcTemplate jdbcTemplate,
                      Duration ttl, Duration reuseGrace, Clock clock) {
        this.repository = repository;
        this.jwtTokenProvider = jwtTokenProvider;
        this.jdbcTemplate = jdbcTemplate;
        this.ttl = ttl;
        this.reuseGrace = reuseGrace;
        this.clock = clock;
    }

    public long getTtlSeconds() {
        return ttl.toSeconds();
    }

    /**
     * Creates the table on databases that predate it (such as the deployed one), so deploying this
     * version needs no manual migration. Same definition as script/scheme.sql. A failure is only
     * logged: the app still starts, and refresh calls report the problem.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void ensureTable() {
        try {
            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS refresh_token
                    (
                        refresh_token_id bigserial primary key,
                        member_id        integer     not null
                            constraint member_id_refresh_token_fk references member (member_id) on delete cascade,
                        token_hash       varchar(64) not null unique,
                        created_at       timestamptz not null,
                        expires_at       timestamptz not null,
                        revoked_at       timestamptz,
                        revoke_reason    varchar(16)
                    )""");
            jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS refresh_token_member_idx ON refresh_token (member_id)");
        } catch (DataAccessException e) {
            log.warn("Could not create the refresh_token table: {}", e.getMostSpecificCause().getMessage());
        }
    }

    @Transactional
    public IssuedRefreshToken issue(Integer memberId, String email) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(ttl);
        String token = jwtTokenProvider.generateRefreshToken(email, UUID.randomUUID().toString(), now, expiresAt);
        repository.save(RefreshTokenEntity.builder()
                .memberId(memberId)
                .tokenHash(hash(token))
                .createdAt(now)
                .expiresAt(expiresAt)
                .build());
        return new IssuedRefreshToken(token, expiresAt);
    }

    /**
     * Exchanges a refresh token for a new one. Throws {@link ApiException} ({@link ErrorCode#REFRESH_TOKEN_INVALID}) when the
     * token is unknown, expired, logged out, or reused after the grace period.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public Rotation rotate(String token) {
        // signature, expiry and typ=refresh first: a forged or wrong-kind token never reaches the database
        Claims claims;
        try {
            claims = jwtTokenProvider.parseRefreshToken(token);
        } catch (JwtException | IllegalArgumentException e) {
            throw invalid();
        }
        RefreshTokenEntity current = repository.findByTokenHash(hash(token))
                .orElseThrow(RefreshTokenStore::invalid);
        Instant now = clock.instant();
        if (!now.isBefore(current.getExpiresAt())) {
            throw invalid();
        }
        if (current.getRevokedAt() != null) {
            boolean justRotated = current.getRevokeReason() == RevokeReason.ROTATED
                    && now.isBefore(current.getRevokedAt().plus(reuseGrace));
            if (!justRotated) {
                if (current.getRevokeReason() == RevokeReason.ROTATED) {
                    // An exchanged token came back: someone holds a copy. Log every session out.
                    int revoked = repository.revokeAllForMember(current.getMemberId(), RevokeReason.REUSE, now);
                    log.warn("Refresh token reused for member {}; revoked {} token(s)", current.getMemberId(), revoked);
                }
                throw invalid();
            }
            // Same token used twice within the grace period (parallel requests): allow it.
        } else {
            current.setRevokedAt(now);
            current.setRevokeReason(RevokeReason.ROTATED);
            repository.save(current);
        }
        return new Rotation(current.getMemberId(), issue(current.getMemberId(), claims.getSubject()));
    }

    /** Member the token was issued to, whatever its state; null when unknown. */
    public Integer findMemberId(String token) {
        return repository.findByTokenHash(hash(token)).map(RefreshTokenEntity::getMemberId).orElse(null);
    }

    /** Logs the member out everywhere: every token they still have stops working. */
    @Transactional
    public int revokeAllFor(Integer memberId) {
        return repository.revokeAllForMember(memberId, RevokeReason.LOGOUT, clock.instant());
    }

    /** Deletes expired tokens; called by {@link RefreshTokenCleanupJob}. */
    @Transactional
    public int deleteExpired() {
        return repository.deleteExpired(clock.instant());
    }

    private static ApiException invalid() {
        return new ApiException(ErrorCode.REFRESH_TOKEN_INVALID);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
