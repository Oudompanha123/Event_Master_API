package com.example.eventmaster.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on @Scheduled jobs: closing past events and RefreshTokenCleanupJob. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
