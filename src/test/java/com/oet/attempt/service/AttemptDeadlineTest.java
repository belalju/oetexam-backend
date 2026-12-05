package com.oet.attempt.service;

import com.oet.attempt.entity.TestAttempt;
import com.oet.test.entity.OetTest;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class AttemptDeadlineTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 10, 0);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    private final AttemptDeadline deadline = new AttemptDeadline(CLOCK, 60);

    private TestAttempt attemptStartedAt(LocalDateTime startedAt, int limitMinutes) {
        return TestAttempt.builder()
                .startedAt(startedAt)
                .test(OetTest.builder().totalTimeLimitMinutes(limitMinutes).build())
                .build();
    }

    @Test
    void hasPassed_withinTimeLimit_isFalse() {
        assertThat(deadline.hasPassed(attemptStartedAt(NOW.minusMinutes(30), 60))).isFalse();
    }

    @Test
    void hasPassed_withinGracePeriod_isFalse() {
        assertThat(deadline.hasPassed(attemptStartedAt(NOW.minusMinutes(60).minusSeconds(59), 60))).isFalse();
    }

    @Test
    void hasPassed_afterGracePeriod_isTrue() {
        assertThat(deadline.hasPassed(attemptStartedAt(NOW.minusMinutes(60).minusSeconds(61), 60))).isTrue();
    }

    @Test
    void earliestPossibleExpiryStart_isNowMinusGrace() {
        assertThat(deadline.earliestPossibleExpiryStart()).isEqualTo(NOW.minusSeconds(60));
    }
}
