package com.tiba.pts.modules.profiles.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.modules.profiles.dto.response.ExistenceCheckResponse;
import com.tiba.pts.modules.profiles.dto.response.ParentResponse;
import com.tiba.pts.modules.profiles.service.ParentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/profiles/parents")
@RequiredArgsConstructor
public class ParentController {

  private final ParentService parentService;

  @GetMapping("/search")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<ParentResponse>>> searchParents(
      @RequestParam(required = false, name = "keyword") String keyword,
      @RequestParam(defaultValue = "20", name = "limit") int limit) {

    List<ParentResponse> parents = parentService.searchParents(keyword, limit);
    return ResponseEntity.ok(ApiResponse.success("PARENTS_RETRIEVED_SUCCESSFULLY", parents));
  }

  @GetMapping("/check-existence")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<ExistenceCheckResponse>> checkParentExistence(
      @RequestParam(required = false) String email,
      @RequestParam(required = false) String phone,
      @RequestParam(required = false) String cin) {

    ExistenceCheckResponse existenceData = parentService.checkExistence(email, phone, cin);
    String message = existenceData.hasAnyConflict() ? "CONFLICTS_FOUND" : "NO_CONFLICTS_FOUND";
    return ResponseEntity.ok(ApiResponse.success(message, existenceData));
  }
}
