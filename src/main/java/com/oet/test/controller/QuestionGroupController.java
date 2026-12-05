package com.oet.test.controller;

import com.oet.common.util.ApiResponse;
import com.oet.test.dto.QuestionGroupRequest;
import com.oet.test.dto.QuestionGroupResponse;
import com.oet.test.service.TestService;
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
public class QuestionGroupController {

    private final TestService testService;

    @PostMapping("/parts/{partId}/question-groups")
    public ResponseEntity<ApiResponse<QuestionGroupResponse>> addQuestionGroup(
            @PathVariable Long partId,
            @Valid @RequestBody QuestionGroupRequest request) {
        return ResponseEntity.status(201).body(ApiResponse.created(testService.addQuestionGroup(partId, request)));
    }

    @GetMapping("/tests/{testId}/question-groups")
    public ResponseEntity<ApiResponse<List<QuestionGroupResponse>>> listQuestionGroups(@PathVariable Long testId) {
        return ResponseEntity.ok(ApiResponse.success(testService.getQuestionGroupsByTestId(testId)));
    }

    @GetMapping("/question-groups/{groupId}")
    public ResponseEntity<ApiResponse<QuestionGroupResponse>> getQuestionGroup(@PathVariable Long groupId) {
        return ResponseEntity.ok(ApiResponse.success(testService.getQuestionGroupById(groupId)));
    }

    @PutMapping("/question-groups/{groupId}")
    public ResponseEntity<ApiResponse<QuestionGroupResponse>> updateQuestionGroup(
            @PathVariable Long groupId,
            @Valid @RequestBody QuestionGroupRequest request) {
        return ResponseEntity.ok(ApiResponse.success(testService.updateQuestionGroup(groupId, request)));
    }

    @DeleteMapping("/question-groups/{groupId}")
    public ResponseEntity<Void> deleteQuestionGroup(@PathVariable Long groupId) {
        testService.deleteQuestionGroup(groupId);
        return ResponseEntity.noContent().build();
    }
}
