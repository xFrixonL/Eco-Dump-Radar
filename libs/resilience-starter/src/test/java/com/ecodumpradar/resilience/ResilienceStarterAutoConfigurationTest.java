package com.ecodumpradar.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResilienceStarterAutoConfigurationTest {

    private final ResilienceStarterAutoConfiguration configuration = new ResilienceStarterAutoConfiguration();

    @Test
    void synchronousProfilesRequireCircuitBreakerFourSecondTimeoutAndThreeRetries() {
        CircuitBreakerRegistry circuitBreakers = configuration.resilienceStarterCircuitBreakerRegistry();
        TimeLimiterRegistry timeLimiters = configuration.resilienceStarterTimeLimiterRegistry();
        RetryRegistry retries = configuration.resilienceStarterRetryRegistry();

        for (String profile : new String[]{
                ResilienceProfiles.SYNC_EXTERNAL_API,
                ResilienceProfiles.SYNC_INTERNAL_RPC
        }) {
            assertTrue(circuitBreakers.find(profile).isPresent());
            assertEquals(Duration.ofSeconds(4), timeLimiters.timeLimiter(profile).getTimeLimiterConfig().getTimeoutDuration());
            assertEquals(3, retries.retry(profile).getRetryConfig().getMaxAttempts());
        }
    }

    @Test
    void asynchronousProfileHasProgressiveRetriesAndNoTimeLimiter() {
        RetryRegistry retries = configuration.resilienceStarterRetryRegistry();
        TimeLimiterRegistry timeLimiters = configuration.resilienceStarterTimeLimiterRegistry();

        assertEquals(3, retries.retry(ResilienceProfiles.ASYNC_BROKER_CONSUMER).getRetryConfig().getMaxAttempts());
        assertTrue(retries.retry(ResilienceProfiles.ASYNC_BROKER_CONSUMER)
                .getRetryConfig().getIntervalFunction().apply(2)
                > retries.retry(ResilienceProfiles.ASYNC_BROKER_CONSUMER)
                .getRetryConfig().getIntervalFunction().apply(1));
        assertFalse(timeLimiters.find(ResilienceProfiles.ASYNC_BROKER_CONSUMER).isPresent());
        assertEquals("reports.created.dlq", com.ecodumpradar.resilience.messaging.RabbitDeadLetterPublisher
                .deadLetterQueue("reports.created"));
        assertEquals("reports.created.dlt", com.ecodumpradar.resilience.messaging.KafkaDeadLetterPublisher
                .deadLetterTopic("reports.created"));
    }
}
