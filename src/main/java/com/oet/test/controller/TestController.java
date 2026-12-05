package com.oet.test.controller;

import com.oet.common.util.ApiResponse;
import com.oet.test.dto.TestDetailResponse;
import com.oet.test.dto.TestSummaryResponse;
import com.oet.test.enums.SubTestType;
import com.oet.test.service.TestService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tests")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('APPLICANT', 'ADMIN')")
public class TestController {

    private final TestService testService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<TestSummaryResponse>>> listPublishedTests(
            @RequestParam(required = false) SubTestType testType,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                testService.listPublishedTests(testType, pageable, userDetails.getUsername())));
    }

    @GetMapping("/{testId}/preview")
    public ResponseEntity<ApiResponse<TestDetailResponse>> previewTest(
            @PathVariable Long testId,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(
                testService.getTestForApplicant(testId, userDetails.getUsername())));
    }
}
