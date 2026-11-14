package com.tiba.pts.modules.academicyear.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.modules.academicyear.dto.request.ExamSessionRequest;
import com.tiba.pts.modules.academicyear.dto.response.ExamSessionResponse;
import com.tiba.pts.modules.academicyear.service.ExamSessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/exam-sessions")
@RequiredArgsConstructor
public class ExamSessionController {

  private final ExamSessionService examSessionService;

  /**
   * Creates a new exam session for a period.
   */
  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> createExamSession(
      @Valid @RequestBody ExamSessionRequest request) {
    Long sessionId = examSessionService.createExamSession(request);
    ApiResponse<Long> response =
        ApiResponse.success("EXAM_SESSION_CREATED_SUCCESSFULLY", sessionId);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  /**
   * Retrieves all exam sessions for a given period, sorted chronologically.
   */
  @GetMapping("/period/{periodId}")
  @PreAuthorize("isAuthenticated()")
  public ResponseEntity<ApiResponse<List<ExamSessionResponse>>> getExamSessionsByPeriodId(
      @PathVariable Long periodId) {
    List<ExamSessionResponse> data = examSessionService.getExamSessionsByPeriod(periodId);
    ApiResponse<List<ExamSessionResponse>> response =
        ApiResponse.success("EXAM_SESSIONS_FOR_PERIOD_RETRIEVED", data);
    return ResponseEntity.ok(response);
  }

  /**
   * Updates an existing exam session.
   */
  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<ExamSessionResponse>> updateExamSession(
      @PathVariable Long id, @Valid @RequestBody ExamSessionRequest request) {
    ExamSessionResponse updatedSession = examSessionService.updateExamSession(id, request);
    ApiResponse<ExamSessionResponse> response =
        ApiResponse.success("EXAM_SESSION_UPDATED_SUCCESSFULLY", updatedSession);
    return ResponseEntity.ok(response);
  }

  /**
   * Deletes an exam session by its ID.
   */
  @DeleteMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> deleteExamSession(@PathVariable Long id) {
    examSessionService.deleteExamSession(id);
    return ResponseEntity.ok(ApiResponse.success("ACADEMIC_EXAM_SESSION_DELETED_SUCCESSFULLY"));
  }

  /**
   * Toggles the lock status of an exam session.
   */
  @PatchMapping("/{id}/toggle-lock")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> toggleSessionLock(@PathVariable Long id) {
    examSessionService.toggleSessionLock(id);
    return ResponseEntity.ok(ApiResponse.success("EXAM_SESSION_LOCK_STATUS_TOGGLED"));
  }
}
