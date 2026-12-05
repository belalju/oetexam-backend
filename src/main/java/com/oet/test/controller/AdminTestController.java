package com.oet.test.controller;

import com.oet.common.util.ApiResponse;
import com.oet.test.dto.TestCreateRequest;
import com.oet.test.dto.TestDetailResponse;
import com.oet.test.dto.TestSummaryResponse;
import com.oet.test.service.TestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminTestController {

    private final TestService testService;

    @PostMapping("/tests")
    public ResponseEntity<ApiResponse<TestSummaryResponse>> createTest(
            @Valid @RequestBody TestCreateRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.status(201)
                .body(ApiResponse.created(testService.createTest(request, userDetails.getUsername())));
    }

    @GetMapping("/tests")
    public ResponseEntity<ApiResponse<Page<TestSummaryResponse>>> listTests(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(testService.adminListTests(pageable)));
    }

    @GetMapping("/tests/{testId}/summary")
    public ResponseEntity<ApiResponse<TestSummaryResponse>> getTestInformation(@PathVariable Long testId) {
        return ResponseEntity.ok(ApiResponse.success(testService.getTestInformation(testId)));
    }

    @GetMapping("/tests/{testId}")
    public ResponseEntity<ApiResponse<TestDetailResponse>> getTestDetail(@PathVariable Long testId) {
        return ResponseEntity.ok(ApiResponse.success(testService.adminGetTestDetail(testId)));
    }

    @PutMapping("/tests/{testId}")
    public ResponseEntity<ApiResponse<TestSummaryResponse>> updateTest(
            @PathVariable Long testId,
            @Valid @RequestBody TestCreateRequest request) {
        return ResponseEntity.ok(ApiResponse.success(testService.updateTest(testId, request)));
    }

    @DeleteMapping("/tests/{testId}")
    public ResponseEntity<Void> deleteTest(@PathVariable Long testId) {
        testService.deleteTest(testId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/tests/{testId}/publish")
    public ResponseEntity<ApiResponse<TestSummaryResponse>> publishTest(@PathVariable Long testId) {
        return ResponseEntity.ok(ApiResponse.success(testService.publishTest(testId)));
    }

    @PutMapping("/tests/{testId}/unpublish")
    public ResponseEntity<ApiResponse<TestSummaryResponse>> unpublishTest(@PathVariable Long testId) {
        return ResponseEntity.ok(ApiResponse.success(testService.unpublishTest(testId)));
    }
}
