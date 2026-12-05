package com.oet.attempt.service;

import com.oet.attempt.dto.AttemptAnswerResult;
import com.oet.attempt.dto.AttemptHistoryResponse;
import com.oet.attempt.dto.AttemptResultResponse;
import com.oet.attempt.dto.SaveAnswerRequest;
import com.oet.attempt.dto.StartAttemptResponse;
import com.oet.attempt.dto.SubmitAttemptResponse;
import com.oet.attempt.entity.AttemptAnswer;
import com.oet.attempt.mapper.AttemptMapper;
import com.oet.attempt.entity.AttemptStatus;
import com.oet.attempt.entity.TestAttempt;
import com.oet.attempt.repository.AttemptAnswerRepository;
import com.oet.attempt.repository.TestAttemptRepository;
import com.oet.common.exception.BusinessException;
import com.oet.common.exception.NotFoundException;
import com.oet.test.entity.OetTest;
import com.oet.test.entity.Question;
import com.oet.test.entity.QuestionOption;
import com.oet.test.repository.QuestionOptionRepository;
import com.oet.test.repository.QuestionRepository;
import com.oet.test.repository.TestRepository;
import com.oet.test.service.TestAccessService;
import com.oet.test.service.TestService;
import com.oet.user.entity.User;
import com.oet.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AttemptService {

    private final TestAttemptRepository attemptRepository;
    private final AttemptAnswerRepository answerRepository;
    private final TestRepository testRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final UserRepository userRepository;
    private final GradingService gradingService;
    private final TestService testService;
    private final TestAccessService testAccessService;
    private final AttemptDeadline attemptDeadline;

    @Transactional
    public StartAttemptResponse startAttempt(Long testId, String userEmail) {
        User user = findUserByEmail(userEmail);
        OetTest test = testRepository.findById(testId)
                .orElseThrow(() -> new NotFoundException("Test not found: " + testId));

        if (!test.isPublished()) {
            throw new BusinessException("Test is not published");
        }
        testAccessService.assertCanAccess(user, test);

//        // Check for existing in-progress attempt
//        boolean hasActive = attemptRepository
//                .findByUserIdOrderByStartedAtDesc(user.getId(), Pageable.ofSize(1))
//                .stream()
//                .anyMatch(a -> a.getTest().getId().equals(testId) && a.getStatus() == AttemptStatus.IN_PROGRESS);
//
//        if (hasActive) {
//            throw new BusinessException("You already have an active attempt for this test");
//        }

        TestAttempt attempt = TestAttempt.builder()
                .user(user)
                .test(test)
                .status(AttemptStatus.IN_PROGRESS)
                .build();

        TestAttempt saved = attemptRepository.save(attempt);
        log.info("Attempt started: userId={}, testId={}, attemptId={}", user.getId(), testId, saved.getId());

        return new StartAttemptResponse(
                saved.getId(),
                saved.getStartedAt(),
                test.getTotalTimeLimitMinutes(),
                testService.toDetail(test, false)
        );
    }

    @Transactional(readOnly = true)
    public StartAttemptResponse resumeAttempt(Long attemptId, String userEmail) {
        User user = findUserByEmail(userEmail);
        TestAttempt attempt = findAttemptForUser(attemptId, user.getId());

        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new BusinessException("Attempt is no longer in progress");
        }
        assertWithinTimeLimit(attempt);
        // Access may have ended since the attempt started (package expired, test unpublished).
        if (!attempt.getTest().isPublished()) {
            throw new BusinessException("Test is not published");
        }
        testAccessService.assertCanAccess(user, attempt.getTest());

        return new StartAttemptResponse(
                attempt.getId(),
                attempt.getStartedAt(),
                attempt.getTest().getTotalTimeLimitMinutes(),
                testService.toDetail(attempt.getTest(), false)
        );
    }

    @Transactional
    public void saveAnswer(Long attemptId, SaveAnswerRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        TestAttempt attempt = findAttemptForUser(attemptId, user.getId());

        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new BusinessException("Attempt is not in progress");
        }
        assertWithinTimeLimit(attempt);

        Question question = questionRepository.findByIdAndTestId(request.questionId(), attempt.getTest().getId())
                .orElseThrow(() -> new NotFoundException("Question not found in this test: " + request.questionId()));

        AttemptAnswer answer = answerRepository
                .findByAttemptIdAndQuestionId(attemptId, request.questionId())
                .orElseGet(() -> AttemptAnswer.builder()
                        .attempt(attempt)
                        .question(question)
                        .build());

        if (request.selectedOptionId() != null) {
            QuestionOption option = questionOptionRepository
                    .findByIdAndQuestionId(request.selectedOptionId(), question.getId())
                    .orElseThrow(() -> new NotFoundException(
                            "Option not found for this question: " + request.selectedOptionId()));
            answer.setSelectedOption(option);
            answer.setAnswerText(null);
        } else {
            answer.setAnswerText(request.answerText());
            answer.setSelectedOption(null);
        }

        answerRepository.save(answer);
    }

    @Transactional
    public SubmitAttemptResponse submitAttempt(Long attemptId, String userEmail) {
        User user = findUserByEmail(userEmail);
        TestAttempt attempt = findAttemptForUser(attemptId, user.getId());

        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new BusinessException("Attempt is not in progress");
        }

        // Answers saved after the deadline were already refused, so a late submit grades what was saved in time.
        AttemptStatus finalStatus = attemptDeadline.hasPassed(attempt) ? AttemptStatus.TIMED_OUT : AttemptStatus.COMPLETED;
        return gradeAndComplete(attempt, finalStatus);
    }

    @Transactional
    public SubmitAttemptResponse timeoutAttempt(Long attemptId) {
        TestAttempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new NotFoundException("Attempt not found: " + attemptId));

        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            return AttemptMapper.toSubmitResponse(attempt);
        }

        return gradeAndComplete(attempt, AttemptStatus.TIMED_OUT);
    }

    @Transactional(readOnly = true)
    public AttemptResultResponse getResults(Long attemptId, String userEmail) {
        User user = findUserByEmail(userEmail);
        TestAttempt attempt = findAttemptForUser(attemptId, user.getId());

        if (attempt.getStatus() == AttemptStatus.IN_PROGRESS) {
            throw new BusinessException("Attempt is still in progress");
        }

        List<Question> questions = questionRepository.findAllByTestIdWithCorrectAnswers(attempt.getTest().getId());
        Map<Long, AttemptAnswer> answersByQuestionId = answerRepository.findByAttemptIdWithDetails(attemptId).stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a));

        List<AttemptAnswerResult> answerResults = questions.stream()
                .map(q -> AttemptMapper.toAnswerResult(q, answersByQuestionId.get(q.getId())))
                .toList();

        int timeSpent = attempt.getTimeSpentSeconds() != null ? attempt.getTimeSpentSeconds() : 0;

        return new AttemptResultResponse(
                attempt.getId(),
                attempt.getTest().getTitle(),
                attempt.getStatus(),
                attempt.getTotalScore(),
                attempt.getMaxScore(),
                attempt.getGrade(),
                timeSpent,
                attempt.getStartedAt(),
                attempt.getCompletedAt(),
                answerResults
        );
    }

    @Transactional(readOnly = true)
    public Page<AttemptHistoryResponse> getHistory(String userEmail, Pageable pageable) {
        User user = findUserByEmail(userEmail);
        return attemptRepository.findByUserIdOrderByStartedAtDesc(user.getId(), pageable)
                .map(AttemptMapper::toHistoryResponse);
    }

    // ── Private helpers ───────────────────────────────────────────────────

    private SubmitAttemptResponse gradeAndComplete(TestAttempt attempt, AttemptStatus finalStatus) {
        List<Question> questions = questionRepository.findAllByTestIdWithCorrectAnswers(attempt.getTest().getId());
        List<AttemptAnswer> answers = answerRepository.findByAttemptIdWithDetails(attempt.getId());

        int correctCount = gradeAnswers(answers, questions);
        answerRepository.saveAll(answers);

        int totalScore = toScaledScore(correctCount);
        int maxScore = toScaledScore(questions.size());
        recordCompletion(attempt, finalStatus, totalScore, maxScore);

        log.info("Attempt {} completed: score={}/{}, status={}", attempt.getId(), totalScore, maxScore, finalStatus);
        return AttemptMapper.toSubmitResponse(attempt);
    }

    /** Marks each answer correct or not and returns how many are correct. Answers to questions outside the test are skipped. */
    private int gradeAnswers(List<AttemptAnswer> answers, List<Question> questions) {
        Map<Long, Question> questionsById = questions.stream()
                .collect(Collectors.toMap(Question::getId, question -> question));
        int correctCount = 0;
        for (AttemptAnswer answer : answers) {
            Question question = questionsById.get(answer.getQuestion().getId());
            if (question != null) {
                boolean correct = gradingService.grade(answer, question);
                answer.setCorrect(correct);
                if (correct) correctCount++;
            }
        }
        return correctCount;
    }

    /** Each correct answer is worth 11.9 points; the total is rounded to the nearest 10. */
    private static int toScaledScore(int correctCount) {
        return (int) Math.round(correctCount * 11.9 / 10.0) * 10;
    }

    private void recordCompletion(TestAttempt attempt, AttemptStatus finalStatus, int totalScore, int maxScore) {
        LocalDateTime completedAt = LocalDateTime.now();
        attempt.setStatus(finalStatus);
        attempt.setCompletedAt(completedAt);
        attempt.setTotalScore(totalScore);
        attempt.setMaxScore(maxScore);
        attempt.setTimeSpentSeconds((int) ChronoUnit.SECONDS.between(attempt.getStartedAt(), completedAt));
        attempt.setGrade(calculateGrade(totalScore));
        attemptRepository.save(attempt);
    }

    private void assertWithinTimeLimit(TestAttempt attempt) {
        if (attemptDeadline.hasPassed(attempt)) {
            throw new BusinessException("The time limit for this attempt has passed");
        }
    }

    private String calculateGrade(Integer score) {
        if (score == null) return null;
        if (score >= 450) return "A";
        if (score >= 350) return "B";
        if (score >= 300) return "C+";
        if (score >= 200) return "C";
        if (score >= 100) return "D";
        return "E";
    }

    private TestAttempt findAttemptForUser(Long attemptId, Long userId) {
        return attemptRepository.findByIdAndUserId(attemptId, userId)
                .orElseThrow(() -> new NotFoundException("Attempt not found: " + attemptId));
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found: " + email));
    }
}
