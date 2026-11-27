package com.tiba.pts.modules.documents.dto.request;

import com.tiba.pts.modules.documents.domain.enums.DocumentCondition;
import com.tiba.pts.modules.documents.domain.enums.DocumentNature;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record EnrollmentDocumentRequest(
    @NotBlank(message = "DOCUMENTS_LABEL_REQUIRED")
    @Size(max = 255, message = "DOCUMENTS_LABEL_SIZE_EXCEEDED")
    String label,

    @NotBlank(message = "DOCUMENTS_LABEL_AR_REQUIRED")
    @Size(max = 255, message = "DOCUMENTS_LABEL_AR_SIZE_EXCEEDED")
    String labelAr,

    @NotBlank(message = "DOCUMENTS_CODE_REQUIRED")
    @Size(max = 50, message = "DOCUMENTS_CODE_SIZE_EXCEEDED")
    @Pattern(regexp = "^[A-Z0-9][A-Z0-9_]*$", message = "DOCUMENTS_CODE_INVALID_FORMAT")
    String code,

    @NotNull(message = "DOCUMENTS_QUANTITY_REQUIRED")
    @Positive(message = "DOCUMENTS_QUANTITY_MUST_BE_POSITIVE")
    @Max(value = 20, message = "DOCUMENTS_QUANTITY_MAX_EXCEEDED")
    Integer quantity,

    @NotNull(message = "DOCUMENTS_NATURE_REQUIRED")
    DocumentNature nature,

    @NotNull(message = "DOCUMENTS_CONDITION_REQUIRED")
    DocumentCondition condition,

    @NotEmpty(message = "DOCUMENTS_LEVEL_IDS_REQUIRED")
    Set<@NotNull(message = "DOCUMENTS_LEVEL_ID_REQUIRED") Long> levelIds,

    @NotNull(message = "DOCUMENTS_MANDATORY_REQUIRED")
    Boolean mandatory
) {
  public EnrollmentDocumentRequest {
    if (label != null) {
      label = label.trim();
    }
    if (labelAr != null) {
      labelAr = labelAr.trim();
    }
    if (code != null) {
      code = code.trim().toUpperCase().replaceAll("\\s+", "_");
    }
  }
}
