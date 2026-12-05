package com.oet.test.controller;

import com.oet.common.util.ApiResponse;
import com.oet.test.dto.TestPartRequest;
import com.oet.test.dto.TestPartResponse;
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
public class TestPartController {

    private final TestService testService;

    @PostMapping("/tests/{testId}/parts")
    public ResponseEntity<ApiResponse<TestPartResponse>> addPart(
            @PathVariable Long testId,
            @Valid @RequestBody TestPartRequest request) {
        return ResponseEntity.status(201).body(ApiResponse.created(testService.addPart(testId, request)));
    }

    @GetMapping("/tests/{testId}/parts")
    public ResponseEntity<ApiResponse<List<TestPartResponse>>> listParts(@PathVariable Long testId) {
        return ResponseEntity.ok(ApiResponse.success(testService.getTestPartList(testId)));
    }

    @GetMapping("/parts/{partId}")
    public ResponseEntity<ApiResponse<TestPartResponse>> getPart(@PathVariable Long partId) {
        return ResponseEntity.ok(ApiResponse.success(testService.getPartById(partId)));
    }

    @PutMapping("/parts/{partId}")
    public ResponseEntity<ApiResponse<TestPartResponse>> updatePart(
            @PathVariable Long partId,
            @Valid @RequestBody TestPartRequest request) {
        return ResponseEntity.ok(ApiResponse.success(testService.updatePart(partId, request)));
    }

    @DeleteMapping("/parts/{partId}")
    public ResponseEntity<Void> deletePart(@PathVariable Long partId) {
        testService.deletePart(partId);
        return ResponseEntity.noContent().build();
    }
}
