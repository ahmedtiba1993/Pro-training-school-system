package com.tiba.pts.modules.profiles.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.util.Locale;

public record RefTeacherSpecialtyRequest(
    @NotBlank(message = "SPECIALTY_CODE_REQUIRED") String code,
    @NotBlank(message = "SPECIALTY_LABEL_REQUIRED") String label,
    String description) {

  public RefTeacherSpecialtyRequest {
    code = code != null ? code.trim().toUpperCase(Locale.ROOT) : null;
    label = label != null ? label.trim() : null;
    if (description != null) {
      String trimmed = description.trim();
      description = trimmed.isEmpty() ? null : trimmed;
    }
  }
}
