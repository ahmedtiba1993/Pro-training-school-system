package com.tiba.pts.modules.trainingsession.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.modules.trainingsession.dto.request.PromotionSubjectRequest;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionStatsResponse;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionSubjectResponse;
import com.tiba.pts.modules.trainingsession.service.PromotionSubjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/promotion-subjects")
@RequiredArgsConstructor
@Validated
public class PromotionSubjectController {

  private final PromotionSubjectService promotionSubjectService;

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> createPromotionSubject(
      @Valid @RequestBody PromotionSubjectRequest request) {
    Long data = promotionSubjectService.create(request);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.success("SESSION_PROMOTION_SUBJECT_CREATED", data));
  }

  @GetMapping("/promotion/{promotionId}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<PromotionSubjectResponse>>> getSubjectsByPromotionId(
      @PathVariable Long promotionId) {
    List<PromotionSubjectResponse> data =
        promotionSubjectService.getSubjectsByPromotion(promotionId);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_PROMOTION_SUBJECTS_RETRIEVED", data));
  }

  @GetMapping("/promotion/{promotionId}/stats")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<PromotionStatsResponse>> getPromotionStats(
      @PathVariable Long promotionId) {
    PromotionStatsResponse data = promotionSubjectService.getPromotionStats(promotionId);
    return ResponseEntity.ok(ApiResponse.success("SESSION_PROMOTION_STATS_RETRIEVED", data));
  }

  @GetMapping("/promotion/{promotionId}/period/{periodId}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<PromotionSubjectResponse>>>
      getSubjectsByPromotionAndPeriod(@PathVariable Long promotionId, @PathVariable Long periodId) {
    List<PromotionSubjectResponse> data =
        promotionSubjectService.getSubjectsByPromotionAndPeriod(promotionId, periodId);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_PROMOTION_SUBJECTS_RETRIEVED", data));
  }

  @GetMapping("/exam-timetable/{timetableId}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<PromotionSubjectResponse>>> getSubjectsByExamTimetable(
      @PathVariable Long timetableId) {
    List<PromotionSubjectResponse> data =
        promotionSubjectService.getSubjectsByExamTimetable(timetableId);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_PROMOTION_SUBJECTS_RETRIEVED", data));
  }

  @DeleteMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> deletePromotionSubject(@PathVariable Long id) {
    promotionSubjectService.delete(id);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_PROMOTION_SUBJECT_DELETED", null));
  }
}
