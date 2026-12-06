package com.tiba.pts.modules.enrollment.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class StudentSiblingInfoRequest {
  @NotBlank(message = "SIBLING_FULL_NAME_REQUIRED")
  private String fullName;

  @NotNull(message = "SIBLING_AGE_REQUIRED")
  @Min(value = 0, message = "PROFILES_SIBLING_AGE_INVALID")
  @Max(value = 120, message = "PROFILES_SIBLING_AGE_INVALID")
  private Integer age;

  private String schoolOrWorkplace;
}
