package com.oet.test.controller;

import com.oet.common.util.ApiResponse;
import com.oet.test.dto.QuestionCreateRequest;
import com.oet.test.dto.QuestionResponse;
import com.oet.test.service.QuestionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class QuestionController {

    private final QuestionService questionService;

    @PostMapping("/question-groups/{groupId}/questions")
    public ResponseEntity<ApiResponse<QuestionResponse>> addQuestion(
            @PathVariable Long groupId,
            @Valid @RequestBody QuestionCreateRequest request) {
        return ResponseEntity.status(201).body(ApiResponse.created(questionService.createQuestion(groupId, request)));
    }

    @GetMapping("/question-groups/{groupId}/questions")
    public ResponseEntity<ApiResponse<List<QuestionResponse>>> listQuestions(@PathVariable Long groupId) {
        return ResponseEntity.ok(ApiResponse.success(questionService.getQuestionsByGroupId(groupId)));
    }

    @GetMapping("/questions/{questionId}")
    public ResponseEntity<ApiResponse<QuestionResponse>> getQuestion(@PathVariable Long questionId) {
        return ResponseEntity.ok(ApiResponse.success(questionService.getQuestionById(questionId)));
    }

    @PutMapping("/questions/{questionId}")
    public ResponseEntity<ApiResponse<QuestionResponse>> updateQuestion(
            @PathVariable Long questionId,
            @Valid @RequestBody QuestionCreateRequest request) {
        return ResponseEntity.ok(ApiResponse.success(questionService.updateQuestion(questionId, request)));
    }

    @DeleteMapping("/questions/{questionId}")
    public ResponseEntity<Void> deleteQuestion(@PathVariable Long questionId) {
        questionService.deleteQuestion(questionId);
        return ResponseEntity.noContent().build();
    }
}
