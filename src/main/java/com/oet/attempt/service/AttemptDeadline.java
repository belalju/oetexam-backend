package com.oet.attempt.service;

import com.oet.attempt.entity.TestAttempt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Server-side time limit of an attempt: it ends at startedAt plus the test's time limit, plus a short
 * grace period that absorbs network delay on the last auto-save or the final submit.
 */
@Component
public class AttemptDeadline {

    private final Clock clock;
    private final Duration grace;

    public AttemptDeadline(Clock clock, @Value("${app.attempt.deadline-grace-seconds:60}") long graceSeconds) {
        this.clock = clock;
        this.grace = Duration.ofSeconds(graceSeconds);
    }

    public boolean hasPassed(TestAttempt attempt) {
        LocalDateTime deadline = attempt.getStartedAt()
                .plusMinutes(attempt.getTest().getTotalTimeLimitMinutes())
                .plus(grace);
        return now().isAfter(deadline);
    }

    /** Attempts started before this time may have passed their deadline; later ones cannot have. */
    public LocalDateTime earliestPossibleExpiryStart() {
        return now().minus(grace);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
