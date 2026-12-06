package com.tiba.pts.modules.profiles.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record StudentSiblingRequest(
    @NotBlank(message = "SIBLING_FULL_NAME_REQUIRED") String fullName,
    @NotNull(message = "SIBLING_AGE_REQUIRED")
        @Min(value = 0, message = "PROFILES_SIBLING_AGE_INVALID")
        @Max(value = 120, message = "PROFILES_SIBLING_AGE_INVALID")
        Integer age,
    String schoolOrWorkplace) {

  public StudentSiblingRequest {
    fullName = fullName != null ? fullName.trim() : null;
    if (schoolOrWorkplace != null) {
      String trimmed = schoolOrWorkplace.trim();
      schoolOrWorkplace = trimmed.isEmpty() ? null : trimmed;
    }
  }
}
