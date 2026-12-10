package com.example.eventmaster.repository;

import com.example.eventmaster.entity.RefreshTokenEntity;
import com.example.eventmaster.entity.RefreshTokenEntity.RevokeReason;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, Long> {
    Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

    /** Revokes every still-usable token of the member. Returns how many were revoked. */
    @Modifying
    @Query("""
            UPDATE RefreshTokenEntity t
               SET t.revokedAt = :now, t.revokeReason = :reason
             WHERE t.memberId = :memberId AND t.revokedAt IS NULL
            """)
    int revokeAllForMember(@Param("memberId") Integer memberId,
                           @Param("reason") RevokeReason reason,
                           @Param("now") Instant now);

    /** Deletes tokens past their expiry, used or not. Returns how many were deleted. */
    @Modifying
    @Query("DELETE FROM RefreshTokenEntity t WHERE t.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);
}
