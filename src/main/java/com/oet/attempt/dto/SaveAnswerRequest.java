package com.oet.attempt.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SaveAnswerRequest(
        @NotNull(message = "Question ID is required")
        Long questionId,

        Long selectedOptionId,

        @Size(max = 200, message = "Answer must be at most 200 characters")
        String answerText
) {}
