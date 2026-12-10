package com.example.eventmaster.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Hourly: deletes expired refresh tokens and forgets ended login locks. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RefreshTokenCleanupJob {
    private final RefreshTokenStore refreshTokenStore;
    private final LoginAttemptService loginAttemptService;

    @Scheduled(cron = "${app.security.refresh-token-cleanup-cron:0 30 * * * *}")
    public void cleanUp() {
        loginAttemptService.purgeExpired();
        try {
            int deleted = refreshTokenStore.deleteExpired();
            if (deleted > 0) {
                log.info("Deleted {} expired refresh token(s)", deleted);
            }
        } catch (DataAccessException e) {
            // The database may be briefly unreachable; the next run will retry.
            log.warn("Refresh token cleanup skipped - database unavailable: {}", e.getMostSpecificCause().getMessage());
        }
    }
}
