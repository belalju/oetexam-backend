package com.oet.attempt.mapper;

import com.oet.attempt.dto.AttemptAnswerResult;
import com.oet.attempt.dto.AttemptHistoryResponse;
import com.oet.attempt.dto.SubmitAttemptResponse;
import com.oet.attempt.entity.AttemptAnswer;
import com.oet.attempt.entity.TestAttempt;
import com.oet.test.entity.CorrectAnswer;
import com.oet.test.entity.Question;

/**
 * Maps attempt entities to the response DTOs sent to applicants.
 */
public final class AttemptMapper {

    private AttemptMapper() {
    }

    public static SubmitAttemptResponse toSubmitResponse(TestAttempt attempt) {
        return new SubmitAttemptResponse(
                attempt.getId(), attempt.getStatus(), attempt.getTotalScore(),
                attempt.getMaxScore(), attempt.getGrade(),
                attempt.getTimeSpentSeconds(), attempt.getCompletedAt()
        );
    }

    /** Applicant's answer next to the correct one; answer is null when the question was skipped. */
    public static AttemptAnswerResult toAnswerResult(Question q, AttemptAnswer answer) {
        CorrectAnswer ca = q.getCorrectAnswer();

        Long selectedOptionId = answer != null && answer.getSelectedOption() != null ? answer.getSelectedOption().getId() : null;
        Character selectedOptionLabel = answer != null && answer.getSelectedOption() != null ? answer.getSelectedOption().getOptionLabel() : null;
        Long correctOptionId = ca != null && ca.getCorrectOption() != null ? ca.getCorrectOption().getId() : null;
        Character optionLabel = ca != null && ca.getCorrectOption() != null ? ca.getCorrectOption().getOptionLabel() : null;
        String optionText = ca != null && ca.getCorrectOption() != null ? ca.getCorrectOption().getOptionText() : null;
        String correctText = ca != null ? ca.getCorrectText() : null;
        String answerText = answer != null ? answer.getAnswerText() : null;
        boolean correct = answer != null && Boolean.TRUE.equals(answer.getCorrect());

        return new AttemptAnswerResult(
                q.getId(),
                q.getQuestionGroup().getTestPart().getPartLabel(),
                q.getQuestionNumber(),
                q.getQuestionText(),
                q.getPrefixText(),
                q.getSuffixText(),
                selectedOptionId,
                selectedOptionLabel,
                answerText,
                correctOptionId,
                optionLabel,
                optionText,
                correctText,
                correct
        );
    }

    public static AttemptHistoryResponse toHistoryResponse(TestAttempt attempt) {
        return new AttemptHistoryResponse(
                attempt.getId(),
                attempt.getTest().getId(),
                attempt.getTest().getTitle(),
                attempt.getTest().getSubTestType(),
                attempt.getStatus(),
                attempt.getTotalScore(),
                attempt.getMaxScore(),
                attempt.getGrade(),
                attempt.getStartedAt(),
                attempt.getCompletedAt()
        );
    }
}
