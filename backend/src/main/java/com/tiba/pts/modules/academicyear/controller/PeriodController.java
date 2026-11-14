package com.tiba.pts.modules.academicyear.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.modules.academicyear.dto.request.PeriodRequest;
import com.tiba.pts.modules.academicyear.dto.response.DefaultPeriodResponse;
import com.tiba.pts.modules.academicyear.dto.response.PeriodResponse;
import com.tiba.pts.modules.academicyear.service.PeriodService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/periods")
@RequiredArgsConstructor
public class PeriodController {

  private final PeriodService periodService;

  /**
   * Creates a new academic period.
   */
  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> createPeriod(@Valid @RequestBody PeriodRequest request) {
    Long periodId = periodService.createPeriod(request);
    ApiResponse<Long> response = ApiResponse.success("PERIOD_CREATED_SUCCESSFULLY", periodId);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  /**
   * Retrieves all periods for a given academic year, sorted chronologically.
   */
  @GetMapping("/academic-year/{academicYearId}")
  @PreAuthorize("isAuthenticated()")
  public ResponseEntity<ApiResponse<List<PeriodResponse>>> getPeriodsByAcademicYearId(
      @PathVariable Long academicYearId) {
    List<PeriodResponse> data = periodService.getPeriodsByAcademicYear(academicYearId);
    ApiResponse<List<PeriodResponse>> response =
        ApiResponse.success("PERIODS_FOR_YEAR_RETRIEVED", data);
    return ResponseEntity.ok(response);
  }

  /**
   * Updates an existing academic period.
   */
  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<PeriodResponse>> updatePeriod(
      @PathVariable Long id, @Valid @RequestBody PeriodRequest request) {
    PeriodResponse updatedPeriod = periodService.updatePeriod(id, request);
    ApiResponse<PeriodResponse> response =
        ApiResponse.success("PERIOD_UPDATED_SUCCESSFULLY", updatedPeriod);
    return ResponseEntity.ok(response);
  }

  /**
   * Deletes an academic period by its ID.
   */
  @DeleteMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> deletePeriod(@PathVariable Long id) {
    periodService.deletePeriod(id);
    return ResponseEntity.ok(ApiResponse.success("ACADEMIC_PERIOD_DELETED_SUCCESSFULLY"));
  }

  /**
   * Toggles the lock status of an academic period.
   */
  @PatchMapping("/{id}/toggle-lock")
  @PreAuthorize("hasAnyRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> togglePeriodLock(@PathVariable Long id) {
    periodService.togglePeriodLock(id);
    return ResponseEntity.ok(ApiResponse.success("PERIOD_LOCK_STATUS_TOGGLED"));
  }

  /**
   * Retrieves all periods for the academic year associated with an accredited promotion.
   */
  @GetMapping("/promotion/{promotionId}")
  @PreAuthorize("isAuthenticated()")
  public ResponseEntity<ApiResponse<List<PeriodResponse>>> getPeriodsByPromotionId(
      @PathVariable Long promotionId) {
    List<PeriodResponse> data = periodService.getPeriodsByPromotion(promotionId);
    ApiResponse<List<PeriodResponse>> response =
        ApiResponse.success("PERIODS_FOR_PROMOTION_RETRIEVED", data);
    return ResponseEntity.ok(response);
  }

  /**
   * Retrieves lightweight period summaries for the default academic year.
   */
  @GetMapping("/default-academic-year")
  @PreAuthorize("isAuthenticated()")
  public ResponseEntity<ApiResponse<List<DefaultPeriodResponse>>>
      getPeriodsOfDefaultAcademicYear() {
    List<DefaultPeriodResponse> data = periodService.getPeriodsOfDefaultAcademicYear();
    ApiResponse<List<DefaultPeriodResponse>> response =
        ApiResponse.success("DEFAULT_YEAR_PERIODS_RETRIEVED", data);
    return ResponseEntity.ok(response);
  }
}
