package com.example.eventmaster.security;

import com.example.eventmaster.entity.RefreshTokenEntity;
import com.example.eventmaster.entity.RefreshTokenEntity.RevokeReason;
import com.example.eventmaster.exception.UnauthorizedException;
import com.example.eventmaster.repository.RefreshTokenRepository;
import com.example.eventmaster.security.LoginAttemptServiceTest.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import io.jsonwebtoken.Claims;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Rotation and reuse rules of {@link RefreshTokenStore}, against an in-memory stand-in for the
 * repository (no Spring, no Docker).
 */
class RefreshTokenStoreTest {
    private static final int MEMBER_ID = 7;
    private static final String EMAIL = "organiser@example.com";
    private static final String SECRET =
            Base64.getEncoder().encodeToString("unit-test-signing-key-at-least-32-bytes".getBytes());

    private final Map<String, RefreshTokenEntity> byHash = new HashMap<>();
    private RefreshTokenRepository repository;
    private MutableClock clock;
    private RefreshTokenStore store;
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        repository = mock(RefreshTokenRepository.class);
        when(repository.save(any())).thenAnswer(inv -> {
            RefreshTokenEntity e = inv.getArgument(0);
            byHash.put(e.getTokenHash(), e);
            return e;
        });
        when(repository.findByTokenHash(anyString())).thenAnswer(inv -> Optional.ofNullable(byHash.get(inv.<String>getArgument(0))));
        when(repository.revokeAllForMember(eq(MEMBER_ID), any(), any())).thenAnswer(inv -> {
            int n = 0;
            for (RefreshTokenEntity e : byHash.values()) {
                if (e.getMemberId() == MEMBER_ID && e.getRevokedAt() == null) {
                    e.setRevokedAt(inv.getArgument(2));
                    e.setRevokeReason(inv.getArgument(1));
                    n++;
                }
            }
            return n;
        });
        // starts at the real time: the JWT's own exp is checked against the real clock
        clock = new MutableClock(Instant.now());
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(jwtTokenProvider, "secret", SECRET);
        store = new RefreshTokenStore(repository, jwtTokenProvider, null, Duration.ofDays(7), Duration.ofSeconds(60), clock);
    }

    @Test
    void storesOnlyTheHashOfTheToken() {
        RefreshTokenStore.IssuedRefreshToken issued = store.issue(MEMBER_ID, EMAIL);

        assertThat(byHash).hasSize(1).doesNotContainKey(issued.token());
        assertThat(byHash).containsKey(RefreshTokenStore.hash(issued.token()));
        assertThat(issued.expiresAt()).isEqualTo(clock.instant().plus(Duration.ofDays(7)));
    }

    @Test
    void rotationReturnsANewTokenAndRetiresTheOldOne() {
        String first = store.issue(MEMBER_ID, EMAIL).token();

        RefreshTokenStore.Rotation rotation = store.rotate(first);

        assertThat(rotation.memberId()).isEqualTo(MEMBER_ID);
        assertThat(rotation.next().token()).isNotEqualTo(first);
        assertThat(byHash.get(RefreshTokenStore.hash(first)).getRevokeReason()).isEqualTo(RevokeReason.ROTATED);
        // the new one works
        assertThat(store.rotate(rotation.next().token()).memberId()).isEqualTo(MEMBER_ID);
    }

    @Test
    void parallelRefreshWithTheSameTokenWithinTheGracePeriodIsAllowed() {
        String first = store.issue(MEMBER_ID, EMAIL).token();
        store.rotate(first);
        clock.advance(Duration.ofSeconds(30));

        assertThat(store.rotate(first).memberId()).isEqualTo(MEMBER_ID);
    }

    @Test
    void reuseAfterTheGracePeriodRevokesEveryTokenOfTheMember() {
        String first = store.issue(MEMBER_ID, EMAIL).token();
        String second = store.rotate(first).next().token();
        clock.advance(Duration.ofMinutes(5));

        assertThatThrownBy(() -> store.rotate(first)).isInstanceOf(UnauthorizedException.class);
        verify(repository).revokeAllForMember(eq(MEMBER_ID), eq(RevokeReason.REUSE), any());
        // the legitimate holder's newer token is gone too: everyone logs in again
        assertThatThrownBy(() -> store.rotate(second)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = store.issue(MEMBER_ID, EMAIL).token();
        clock.advance(Duration.ofDays(7));

        assertThatThrownBy(() -> store.rotate(token)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void unknownTokenIsRejected() {
        assertThatThrownBy(() -> store.rotate("not-a-real-token")).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void refreshTokenIsAJwtWithTheRefreshClaims() {
        String token = store.issue(MEMBER_ID, EMAIL).token();

        Claims claims = jwtTokenProvider.parseRefreshToken(token);
        assertThat(claims.getIssuer()).isEqualTo("event-master-api");
        assertThat(claims.getSubject()).isEqualTo(EMAIL);
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
        assertThat(claims.get("typ", String.class)).isEqualTo("refresh");
        // nothing else: no role or organization in a refresh token
        assertThat(claims.keySet()).containsExactlyInAnyOrder("iss", "sub", "jti", "iat", "exp", "typ");
    }

    @Test
    void eachTokenHasItsOwnJti() {
        String a = store.issue(MEMBER_ID, EMAIL).token();
        String b = store.issue(MEMBER_ID, EMAIL).token();
        assertThat(jwtTokenProvider.parseRefreshToken(a).getId()).isNotEqualTo(jwtTokenProvider.parseRefreshToken(b).getId());
    }

    @Test
    void rotationKeepsTheSubject() {
        String first = store.issue(MEMBER_ID, EMAIL).token();
        String next = store.rotate(first).next().token();
        assertThat(jwtTokenProvider.parseRefreshToken(next).getSubject()).isEqualTo(EMAIL);
    }

    @Test
    void accessTokenCannotBeUsedAsARefreshToken() {
        com.example.eventmaster.security.Member member = new com.example.eventmaster.security.Member();
        member.setMemberId(MEMBER_ID);
        member.setEmail(EMAIL);
        member.setRole(com.example.eventmaster.entity.enums.Roles.ROLE_ADMIN);
        member.setOrganization(new com.example.eventmaster.dto.response.Organization(3, "Org", "ABC123", null, null));
        String access = jwtTokenProvider.generateAccessToken(member);

        assertThatThrownBy(() -> store.rotate(access)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void validlySignedRefreshTokenThatWasNeverIssuedIsRejected() {
        String forged = jwtTokenProvider.generateRefreshToken(EMAIL, "never-issued", Instant.now(), Instant.now().plusSeconds(600));
        assertThatThrownBy(() -> store.rotate(forged)).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void logoutRevokesEveryTokenOfTheMember() {
        String a = store.issue(MEMBER_ID, EMAIL).token();
        String b = store.issue(MEMBER_ID, EMAIL).token();

        assertThat(store.revokeAllFor(MEMBER_ID)).isEqualTo(2);

        assertThatThrownBy(() -> store.rotate(a)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> store.rotate(b)).isInstanceOf(UnauthorizedException.class);
    }
}
