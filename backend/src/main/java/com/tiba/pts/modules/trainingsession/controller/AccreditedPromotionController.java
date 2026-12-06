package com.tiba.pts.modules.trainingsession.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.AccreditedPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.AccreditedPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.dto.response.AccreditedPromotionResponse;
import com.tiba.pts.modules.trainingsession.dto.response.OngoingPromotionResponse;
import com.tiba.pts.modules.trainingsession.service.AccreditedPromotionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
@RequestMapping("/api/v1/promotions/accredited")
@RequiredArgsConstructor
@Validated
public class AccreditedPromotionController {

  private final AccreditedPromotionService service;

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> createAccreditedPromotion(
      @Valid @RequestBody AccreditedPromotionRequest request) {
    ApiResponse<Long> response =
        ApiResponse.success(
            "SESSION_ACCREDITED_PROMOTION_CREATED", service.createAccreditedPromotion(request));
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @GetMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<PageResponse<AccreditedPromotionResponse>>>
      getAllAccreditedPromotions(
          @PageableDefault(size = 10, sort = "createdDate", direction = Sort.Direction.DESC)
              Pageable pageable) {
    PageResponse<AccreditedPromotionResponse> paginatedData = service.getAllPaged(pageable);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_ACCREDITED_PROMOTIONS_RETRIEVED", paginatedData));
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<AccreditedPromotionResponse>> getAccreditedPromotionById(
      @PathVariable Long id) {
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_ACCREDITED_PROMOTION_RETRIEVED", service.getById(id)));
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> updateAccreditedPromotion(
      @PathVariable Long id, @Valid @RequestBody AccreditedPromotionUpdateRequest request) {
    service.updateAccreditedPromotion(id, request);
    return ResponseEntity.ok(ApiResponse.success("SESSION_ACCREDITED_PROMOTION_UPDATED", id));
  }

  @GetMapping("/status/{status}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<AccreditedPromotionResponse>>>
      getAccreditedPromotionsByStatus(
          @PathVariable PromotionStatus status,
          @RequestParam(required = false)
              @Min(value = 1, message = "SESSION_LIMIT_MIN")
              @Max(value = 100, message = "SESSION_LIMIT_MAX")
              Integer limit) {
    List<AccreditedPromotionResponse> data = service.getPromotionsByStatus(status, limit);
    return ResponseEntity.ok(
        ApiResponse.success("SESSION_ACCREDITED_PROMOTIONS_RETRIEVED", data));
  }

  @GetMapping("/ongoing")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<OngoingPromotionResponse>>> getOngoingPromotions(
      @RequestParam(required = false)
          @Min(value = 1, message = "SESSION_LIMIT_MIN")
          @Max(value = 100, message = "SESSION_LIMIT_MAX")
          Integer limit) {
    List<OngoingPromotionResponse> data = service.getOngoingPromotions(limit);
    return ResponseEntity.ok(ApiResponse.success("SESSION_ONGOING_PROMOTIONS_RETRIEVED", data));
  }
}
