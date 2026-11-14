package com.tiba.pts.modules.documents.dto.response;

import com.tiba.pts.modules.documents.domain.enums.DocumentCondition;
import com.tiba.pts.modules.documents.domain.enums.DocumentNature;
import lombok.Builder;

import java.util.List;

@Builder
public record EnrollmentDocumentResponse(
    Long id,
    String code,
    String label,
    String labelAr,
    Integer quantity,
    DocumentNature nature,
    DocumentCondition condition,
    List<LevelSummaryResponse> levels,
    Boolean mandatory,
    Boolean isActive) {

  @Builder
  public record LevelSummaryResponse(Long id, String code, String label) {}
}
