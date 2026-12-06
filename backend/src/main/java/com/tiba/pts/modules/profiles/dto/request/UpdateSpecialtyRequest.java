package com.tiba.pts.modules.profiles.dto.request;

import jakarta.validation.constraints.NotBlank;

public record UpdateSpecialtyRequest(
    @NotBlank(message = "SPECIALTY_LABEL_REQUIRED") String label, String description) {

  public UpdateSpecialtyRequest {
    label = label != null ? label.trim() : null;
    if (description != null) {
      String trimmed = description.trim();
      description = trimmed.isEmpty() ? null : trimmed;
    }
  }
}
