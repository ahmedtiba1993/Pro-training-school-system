package com.tiba.pts.modules.trainingsession.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.dto.response.ContinuousPromotionResponse;
import com.tiba.pts.modules.trainingsession.service.ContinuousPromotionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/promotions/continuous")
@RequiredArgsConstructor
@Validated
public class ContinuousPromotionController {

  private final ContinuousPromotionService service;

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> createContinuousPromotion(
      @Valid @RequestBody ContinuousPromotionRequest request) {
    Long response = service.create(request);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.success("SESSION_CONTINUOUS_PROMOTION_CREATED", response));
  }

  @GetMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<PageResponse<ContinuousPromotionResponse>>>
      getAllContinuousPromotions(
          @PageableDefault(size = 10, sort = "createdDate", direction = Sort.Direction.DESC)
              Pageable pageable) {
    PageResponse<ContinuousPromotionResponse> paginatedData = service.getAllPaged(pageable);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_CONTINUOUS_PROMOTIONS_RETRIEVED", paginatedData));
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<ContinuousPromotionResponse>> getContinuousPromotionById(
      @PathVariable Long id) {
    ContinuousPromotionResponse data = service.getById(id);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_CONTINUOUS_PROMOTION_RETRIEVED", data));
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> updateContinuousPromotion(
      @PathVariable Long id, @Valid @RequestBody ContinuousPromotionUpdateRequest request) {
    Long response = service.update(id, request);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_CONTINUOUS_PROMOTION_UPDATED", response));
  }

  @PatchMapping("/{id}/status")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> changeContinuousStatus(
      @PathVariable Long id,
      @RequestParam @NotNull(message = "SESSION_STATUS_REQUIRED") PromotionStatus status,
      @RequestParam(required = false)
          @Size(max = 500, message = "SESSION_CANCELLATION_REASON_TOO_LONG")
          String cancellationReason) {
    service.changeStatus(id, status, cancellationReason);
    return ResponseEntity.ok(ApiResponse.success("SESSION_PROMOTION_STATUS_UPDATED", null));
  }

  @GetMapping("/status/{status}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<ContinuousPromotionResponse>>>
      getContinuousPromotionsByStatus(
          @PathVariable PromotionStatus status,
          @RequestParam(required = false)
              @Min(value = 1, message = "SESSION_LIMIT_MIN")
              @Max(value = 100, message = "SESSION_LIMIT_MAX")
              Integer limit) {
    List<ContinuousPromotionResponse> data = service.getPromotionsByStatus(status, limit);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_CONTINUOUS_PROMOTIONS_RETRIEVED", data));
  }
}
