package com.tiba.pts.modules.subject.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.dto.request.SubjectRequest;
import com.tiba.pts.modules.subject.dto.request.SubjectUpdateRequest;
import com.tiba.pts.modules.subject.dto.response.SubjectResponse;
import com.tiba.pts.modules.subject.dto.response.SubjectShortResponse;
import com.tiba.pts.modules.subject.service.SubjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/subjects")
@RequiredArgsConstructor
@Validated
public class SubjectController {

  private final SubjectService subjectService;

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> createSubject(
      @Valid @RequestBody SubjectRequest request) {
    ApiResponse<Long> response =
        ApiResponse.success("SUBJECT_CREATED_SUCCESSFULLY", subjectService.createSubject(request));
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @GetMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<PageResponse<SubjectResponse>>> getAllSubjects(
      @RequestParam(required = false) String search,
      @RequestParam(required = false) Long levelId,
      @RequestParam(required = false) Long trainingId,
      @PageableDefault(size = 10, sort = "createdDate", direction = Sort.Direction.DESC)
          Pageable pageable) {
    PageResponse<SubjectResponse> data =
        subjectService.getAllSubjectsPaged(search, levelId, trainingId, pageable);
    return ResponseEntity.ok(ApiResponse.success("SUBJECT_PAGED_RETRIEVED", data));
  }

  @GetMapping("/all")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<SubjectResponse>>> getAllSubjectsLookup() {
    List<SubjectResponse> data = subjectService.getAllSubjects();
    return ResponseEntity.ok(ApiResponse.success("SUBJECT_LIST_RETRIEVED", data));
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<SubjectResponse>> getSubjectById(@PathVariable Long id) {
    SubjectResponse data = subjectService.getSubjectById(id);
    ApiResponse<SubjectResponse> response = ApiResponse.success("SUBJECT_FOUND", data);
    return ResponseEntity.ok(response);
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> updateSubject(
      @PathVariable Long id, @Valid @RequestBody SubjectUpdateRequest request) {
    Long updatedId = subjectService.updateSubject(id, request);
    ApiResponse<Long> response = ApiResponse.success("SUBJECT_UPDATED_SUCCESSFULLY", updatedId);
    return ResponseEntity.ok(response);
  }

  @PatchMapping("/{id}/status")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> changeSubjectStatus(
      @PathVariable Long id, @RequestParam SubjectStatus newStatus) {
    subjectService.changeStatus(id, newStatus);
    return ResponseEntity.ok(ApiResponse.success("SUBJECT_STATUS_CHANGED"));
  }

  @DeleteMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> deleteSubject(@PathVariable Long id) {
    subjectService.deleteSubject(id);
    return ResponseEntity.ok(ApiResponse.success("SUBJECT_DELETED_SUCCESSFULLY"));
  }

  @PostMapping(value = "/{id}/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> uploadSubjectPdf(
      @PathVariable Long id, @RequestParam("file") MultipartFile file) {

    Long updatedId = subjectService.uploadPdf(id, file);

    return ResponseEntity.ok(ApiResponse.success("SUBJECT_PDF_UPLOADED_SUCCESSFULLY", updatedId));
  }

  @GetMapping("/{id}/pdf")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Resource> getSubjectPdf(@PathVariable Long id) {
    Resource resource = subjectService.getSubjectPdf(id);
    String filename =
        (resource.getFilename() != null && !resource.getFilename().isBlank())
            ? resource.getFilename()
            : "syllabus.pdf";
    ContentDisposition contentDisposition =
        ContentDisposition.inline().filename(filename, StandardCharsets.UTF_8).build();
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
        .body(resource);
  }

  @GetMapping("/promotion/{promotionId}/catalog-subjects")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<List<SubjectShortResponse>>> getCatalogSubjectsByPromotionId(
      @PathVariable Long promotionId) {

    List<SubjectShortResponse> data = subjectService.getCatalogSubjectsByPromotion(promotionId);

    ApiResponse<List<SubjectShortResponse>> response =
        ApiResponse.success("SUBJECT_CATALOG_RETRIEVED", data);

    return ResponseEntity.ok(response);
  }
}
