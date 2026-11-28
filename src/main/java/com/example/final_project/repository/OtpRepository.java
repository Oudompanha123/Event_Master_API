package com.example.final_project.repository;

import com.example.final_project.entity.OtpEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

public interface OtpRepository extends JpaRepository<OtpEntity, Integer> {

    /** Any OTP with this code (codes are 4 digits, so several members can share one). */
    Optional<OtpEntity> findFirstByOtpCode(String otpCode);

    Optional<OtpEntity> findFirstByOtpCodeAndMemberIdOrderByIssuedAtDesc(String otpCode, Integer memberId);

    Optional<OtpEntity> findFirstByMemberIdOrderByIssuedAtDesc(Integer memberId);

    /**
     * issued_at is written from the application clock, not the database default: verifyOTP
     * compares it with the JVM's "now", so both must come from the same clock.
     */
    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO otp (otp_code, issued_at, expiration, member_id)
            VALUES (:otp, :issuedAt, :expiration, :memberId)
            """, nativeQuery = true)
    void createOTP(@Param("otp") String otp,
                   @Param("issuedAt") LocalDateTime issuedAt,
                   @Param("expiration") LocalDateTime expiration,
                   @Param("memberId") Integer memberId);

    @Modifying
    @Transactional
    @Query("update OtpEntity o set o.isVerify = true where o.otpId = :otpId")
    void markVerified(@Param("otpId") Integer otpId);

    @Modifying
    @Transactional
    @Query("delete from OtpEntity o where o.memberId = :memberId")
    void deleteByMemberIdQuery(@Param("memberId") Integer memberId);

    /** Whether the member's most recent OTP was verified (false when they have none). */
    default boolean isVerifiedOTP(Integer memberId) {
        return findFirstByMemberIdOrderByIssuedAtDesc(memberId)
                .map(otp -> Boolean.TRUE.equals(otp.getIsVerify()))
                .orElse(false);
    }
}
