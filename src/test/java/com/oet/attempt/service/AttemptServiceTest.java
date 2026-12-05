package com.oet.attempt.service;

import com.oet.attempt.dto.SaveAnswerRequest;
import com.oet.attempt.dto.SubmitAttemptResponse;
import com.oet.attempt.entity.AttemptAnswer;
import com.oet.attempt.entity.AttemptStatus;
import com.oet.attempt.entity.TestAttempt;
import com.oet.attempt.repository.AttemptAnswerRepository;
import com.oet.attempt.repository.TestAttemptRepository;
import com.oet.common.exception.BusinessException;
import com.oet.common.exception.NotFoundException;
import com.oet.common.exception.PackageAccessException;
import com.oet.test.entity.OetTest;
import com.oet.test.entity.Question;
import com.oet.test.repository.QuestionOptionRepository;
import com.oet.test.repository.QuestionRepository;
import com.oet.test.repository.TestRepository;
import com.oet.test.service.TestAccessService;
import com.oet.test.service.TestService;
import com.oet.user.entity.User;
import com.oet.user.entity.UserRole;
import com.oet.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttemptServiceTest {

    private static final String EMAIL = "applicant@example.com";
    private static final long ATTEMPT_ID = 100L;
    private static final long TEST_ID = 10L;

    @Mock
    private TestAttemptRepository attemptRepository;
    @Mock
    private AttemptAnswerRepository answerRepository;
    @Mock
    private TestRepository testRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private QuestionOptionRepository questionOptionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private GradingService gradingService;
    @Mock
    private TestService testService;
    @Mock
    private TestAccessService testAccessService;
    @Mock
    private AttemptDeadline attemptDeadline;

    @InjectMocks
    private AttemptService attemptService;

    private User user;
    private OetTest test;
    private TestAttempt attempt;

    @BeforeEach
    void setUp() {
        user = User.builder().id(1L).email(EMAIL).role(UserRole.APPLICANT).build();
        test = OetTest.builder().id(TEST_ID).totalTimeLimitMinutes(60).published(true).build();
        attempt = TestAttempt.builder()
                .id(ATTEMPT_ID).user(user).test(test)
                .startedAt(LocalDateTime.now().minusMinutes(10))
                .build();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(attemptRepository.findByIdAndUserId(ATTEMPT_ID, 1L)).thenReturn(Optional.of(attempt));
    }

    @Test
    void saveAnswer_afterDeadline_isRejected() {
        when(attemptDeadline.hasPassed(attempt)).thenReturn(true);

        assertThatThrownBy(() -> attemptService.saveAnswer(ATTEMPT_ID, new SaveAnswerRequest(5L, null, "x"), EMAIL))
                .isInstanceOf(BusinessException.class);
        verify(answerRepository, never()).save(any());
    }

    @Test
    void saveAnswer_questionFromAnotherTest_isRejected() {
        when(questionRepository.findByIdAndTestId(5L, TEST_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attemptService.saveAnswer(ATTEMPT_ID, new SaveAnswerRequest(5L, null, "x"), EMAIL))
                .isInstanceOf(NotFoundException.class);
        verify(answerRepository, never()).save(any());
    }

    @Test
    void saveAnswer_optionFromAnotherQuestion_isRejected() {
        Question question = Question.builder().id(5L).build();
        when(questionRepository.findByIdAndTestId(5L, TEST_ID)).thenReturn(Optional.of(question));
        when(answerRepository.findByAttemptIdAndQuestionId(ATTEMPT_ID, 5L)).thenReturn(Optional.empty());
        when(questionOptionRepository.findByIdAndQuestionId(99L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> attemptService.saveAnswer(ATTEMPT_ID, new SaveAnswerRequest(5L, 99L, null), EMAIL))
                .isInstanceOf(NotFoundException.class);
        verify(answerRepository, never()).save(any());
    }

    @Test
    void submitAttempt_afterDeadline_isGradedAsTimedOut() {
        when(attemptDeadline.hasPassed(attempt)).thenReturn(true);
        when(questionRepository.findAllByTestIdWithCorrectAnswers(TEST_ID)).thenReturn(List.of());
        when(answerRepository.findByAttemptIdWithDetails(ATTEMPT_ID)).thenReturn(List.of());

        SubmitAttemptResponse response = attemptService.submitAttempt(ATTEMPT_ID, EMAIL);

        assertThat(response.status()).isEqualTo(AttemptStatus.TIMED_OUT);
    }

    @Test
    void resumeAttempt_afterPackageExpired_isRejected() {
        doThrow(new PackageAccessException("An active package is required to access tests"))
                .when(testAccessService).assertCanAccess(user, test);

        assertThatThrownBy(() -> attemptService.resumeAttempt(ATTEMPT_ID, EMAIL))
                .isInstanceOf(PackageAccessException.class);
    }

    @Test
    void resumeAttempt_afterDeadline_isRejected() {
        when(attemptDeadline.hasPassed(attempt)).thenReturn(true);

        assertThatThrownBy(() -> attemptService.resumeAttempt(ATTEMPT_ID, EMAIL))
                .isInstanceOf(BusinessException.class);
        verify(testService, never()).toDetail(any(), anyBoolean());
    }

    @Test
    void submitAttempt_mixedAnswers_scoresOnlyCorrectAnswersToTheTest() {
        Question q1 = Question.builder().id(1L).build();
        Question q2 = Question.builder().id(2L).build();
        Question q3 = Question.builder().id(3L).build();
        Question q4 = Question.builder().id(4L).build();
        Question foreignQuestion = Question.builder().id(999L).build();
        AttemptAnswer right1 = AttemptAnswer.builder().question(q1).answerText("right").build();
        AttemptAnswer right2 = AttemptAnswer.builder().question(q2).answerText("right").build();
        AttemptAnswer wrong = AttemptAnswer.builder().question(q3).answerText("wrong").build();
        AttemptAnswer foreign = AttemptAnswer.builder().question(foreignQuestion).answerText("right").build();
        // q4 is left unanswered.
        when(questionRepository.findAllByTestIdWithCorrectAnswers(TEST_ID)).thenReturn(List.of(q1, q2, q3, q4));
        when(answerRepository.findByAttemptIdWithDetails(ATTEMPT_ID))
                .thenReturn(List.of(right1, right2, wrong, foreign));
        when(gradingService.grade(right1, q1)).thenReturn(true);
        when(gradingService.grade(right2, q2)).thenReturn(true);
        when(gradingService.grade(wrong, q3)).thenReturn(false);

        SubmitAttemptResponse response = attemptService.submitAttempt(ATTEMPT_ID, EMAIL);

        // 2 correct x 11.9 = 23.8 -> 20; 4 questions x 11.9 = 47.6 -> 50.
        assertThat(response.status()).isEqualTo(AttemptStatus.COMPLETED);
        assertThat(response.totalScore()).isEqualTo(20);
        assertThat(response.maxScore()).isEqualTo(50);
        assertThat(response.grade()).isEqualTo("E");
        assertThat(response.timeSpentSeconds()).isBetween(599, 601);
        assertThat(right1.getCorrect()).isTrue();
        assertThat(right2.getCorrect()).isTrue();
        assertThat(wrong.getCorrect()).isFalse();
        assertThat(foreign.getCorrect()).isNull();
        verify(gradingService, never()).grade(foreign, foreignQuestion);
        verify(answerRepository).saveAll(List.of(right1, right2, wrong, foreign));
        verify(attemptRepository).save(attempt);
    }

    @Test
    void submitAttempt_fullMarksOnFortyTwoQuestions_scoresFiveHundredWithGradeA() {
        List<Question> questions = LongStream.rangeClosed(1, 42)
                .mapToObj(id -> Question.builder().id(id).build())
                .toList();
        List<AttemptAnswer> answers = questions.stream()
                .map(question -> AttemptAnswer.builder().question(question).answerText("right").build())
                .toList();
        when(questionRepository.findAllByTestIdWithCorrectAnswers(TEST_ID)).thenReturn(questions);
        when(answerRepository.findByAttemptIdWithDetails(ATTEMPT_ID)).thenReturn(answers);
        when(gradingService.grade(any(), any())).thenReturn(true);

        SubmitAttemptResponse response = attemptService.submitAttempt(ATTEMPT_ID, EMAIL);

        // 42 x 11.9 = 499.8 -> 500.
        assertThat(response.totalScore()).isEqualTo(500);
        assertThat(response.maxScore()).isEqualTo(500);
        assertThat(response.grade()).isEqualTo("A");
    }
}
