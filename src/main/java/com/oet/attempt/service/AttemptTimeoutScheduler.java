package com.oet.attempt.service;

import com.oet.attempt.entity.TestAttempt;
import com.oet.attempt.repository.TestAttemptRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Grades in-progress attempts whose time limit has passed as TIMED_OUT, so an attempt the applicant
 * abandoned (closed tab, lost connection) still ends with the answers saved before the deadline.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AttemptTimeoutScheduler {

    private final TestAttemptRepository attemptRepository;
    private final AttemptService attemptService;
    private final AttemptDeadline attemptDeadline;

    @Scheduled(fixedDelayString = "${app.attempt.timeout-sweep-ms:60000}")
    public void timeOutExpiredAttempts() {
        List<Long> expiredIds = attemptRepository
                .findInProgressStartedBefore(attemptDeadline.earliestPossibleExpiryStart()).stream()
                .filter(attemptDeadline::hasPassed)
                .map(TestAttempt::getId)
                .toList();
        expiredIds.forEach(this::timeOut);
    }

    private void timeOut(Long attemptId) {
        try {
            attemptService.timeoutAttempt(attemptId);
        } catch (ObjectOptimisticLockingFailureException ex) {
            log.debug("Attempt {} changed while timing out; it was submitted concurrently", attemptId);
        } catch (RuntimeException ex) {
            log.error("Failed to time out attempt {}", attemptId, ex);
        }
    }
}
