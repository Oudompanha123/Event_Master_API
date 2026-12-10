package com.example.eventmaster.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Issues and checks the short-lived access token (a signed JWT).
 *
 * <p>Also signs the long-lived refresh token ({@code typ=refresh}: iss, sub, jti, iat, exp).
 * {@link RefreshTokenStore} keeps a hash of every refresh token it issues, so one can still be
 * revoked before it expires. Access tokens carry {@code typ=access}, and
 * {@link JwtAuthenticationFilter} accepts nothing else, so a refresh token cannot be used to call
 * the API.
 */
@Component
public class JwtTokenProvider {
    public static final String TOKEN_TYPE_CLAIM = "typ";
    public static final String ACCESS_TOKEN_TYPE = "access";
    public static final String REFRESH_TOKEN_TYPE = "refresh";

    /**
     * Base64-encoded HMAC key, supplied by the environment like every other
     * secret in this project. It used to be a constant in this file, which put
     * the signing key of every token in the repository - anyone who could read
     * the source could mint a token for any member and role.
     */
    @Value("${jwt.secret}")
    private String secret;

    /** The {@code iss} claim of every token this API signs. */
    @Value("${jwt.issuer:event-master-api}")
    private String issuer = "event-master-api";

    /** Lifetime of an access token. Short, because it cannot be revoked before it expires. */
    @Value("${jwt.access-token-ttl-seconds:900}")
    private long accessTokenTtlSeconds = 900;

    public long getAccessTokenTtlSeconds() {
        return accessTokenTtlSeconds;
    }

    /** Access token for the member: the email as subject plus the claims the frontend reads. */
    public String generateAccessToken(UserDetails userDetails) {
        Member member = (Member) userDetails;
        Map<String, Object> claims = new HashMap<>();
        claims.put(TOKEN_TYPE_CLAIM, ACCESS_TOKEN_TYPE);
        claims.put("memberId", member.getMemberId());
        claims.put("orgId", member.getOrganization().getOrgId());
        claims.put("role", member.getRole());
        claims.put("organization", member.getOrganization());
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setClaims(claims)
                .setIssuer(issuer)
                .setSubject(userDetails.getUsername())
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + accessTokenTtlSeconds * 1000))
                .signWith(getSignKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Refresh token: {@code {"iss", "sub": email, "jti", "iat", "exp", "typ": "refresh"}}. It
     * carries no role or organization; those come from the database when it is exchanged.
     */
    public String generateRefreshToken(String subject, String jti, Instant issuedAt, Instant expiresAt) {
        return Jwts.builder()
                .setIssuer(issuer)
                .setSubject(subject)
                .setId(jti)
                .setIssuedAt(Date.from(issuedAt))
                .setExpiration(Date.from(expiresAt))
                .claim(TOKEN_TYPE_CLAIM, REFRESH_TOKEN_TYPE)
                .signWith(getSignKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * Verifies a refresh token and returns its claims. Throws {@link io.jsonwebtoken.JwtException}
     * when the signature is wrong, it has expired, or it is not a refresh token.
     */
    public Claims parseRefreshToken(String token) {
        Claims claims = extractAllClaims(token);
        if (!REFRESH_TOKEN_TYPE.equals(claims.get(TOKEN_TYPE_CLAIM, String.class))) {
            throw new io.jsonwebtoken.MalformedJwtException("Not a refresh token");
        }
        return claims;
    }

    private Key getSignKey() {
        byte[] keyBytes = Base64.getDecoder().decode(secret);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * Parses and verifies the token. Throws {@link io.jsonwebtoken.JwtException} when the
     * signature is wrong, the token is malformed or it has expired.
     */
    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSignKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        return claimsResolver.apply(extractAllClaims(token));
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Date extractExpirationDate(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    /** True when the token was issued as an access token (and verifies). */
    public boolean isAccessToken(String token) {
        return ACCESS_TOKEN_TYPE.equals(extractClaim(token, c -> c.get(TOKEN_TYPE_CLAIM, String.class)));
    }

    private boolean isTokenExpired(String token) {
        return extractExpirationDate(token).before(new Date());
    }

    /** The token verifies, is an access token, belongs to this member and has not expired. */
    public boolean validateToken(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return username.equals(userDetails.getUsername()) && isAccessToken(token) && !isTokenExpired(token);
    }
}
