package com.tiba.pts.modules.subject.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Locale;

@Data
public class SubjectRequest {

  @NotBlank(message = "SUBJECT_CODE_REQUIRED")
  @Size(max = 50, message = "SUBJECT_CODE_TOO_LONG")
  @Pattern(regexp = "^[A-Z0-9_-]{2,50}$", message = "SUBJECT_CODE_INVALID_FORMAT")
  private String code;

  @NotBlank(message = "SUBJECT_NAME_REQUIRED")
  @Size(max = 255, message = "SUBJECT_NAME_TOO_LONG")
  private String name;

  @Size(max = 5000, message = "SUBJECT_DESCRIPTION_TOO_LONG")
  private String description;

  @NotNull(message = "SUBJECT_THEORY_HOURS_REQUIRED")
  @Min(value = 0, message = "SUBJECT_THEORY_HOURS_INVALID")
  @Max(value = 1000, message = "SUBJECT_THEORY_HOURS_EXCEEDS_MAX")
  private Integer theoryHours;

  @NotNull(message = "SUBJECT_PRACTICAL_HOURS_REQUIRED")
  @Min(value = 0, message = "SUBJECT_PRACTICAL_HOURS_INVALID")
  @Max(value = 1000, message = "SUBJECT_PRACTICAL_HOURS_EXCEEDS_MAX")
  private Integer practicalHours;

  @NotNull(message = "SUBJECT_DEFAULT_COEFFICIENT_REQUIRED")
  @DecimalMin(value = "0.5", message = "SUBJECT_DEFAULT_COEFFICIENT_TOO_LOW")
  @DecimalMax(value = "20.0", message = "SUBJECT_DEFAULT_COEFFICIENT_EXCEEDS_MAX")
  @Digits(integer = 3, fraction = 2, message = "SUBJECT_DEFAULT_COEFFICIENT_INVALID_PRECISION")
  private BigDecimal defaultCoefficient;

  @NotNull(message = "SUBJECT_TRAINING_ID_REQUIRED")
  private Long trainingId;

  @JsonIgnore
  @AssertTrue(message = "SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO")
  public boolean isTotalHoursValid() {
    if (theoryHours == null || practicalHours == null || theoryHours < 0 || practicalHours < 0) {
      return true;
    }
    return theoryHours + practicalHours > 0;
  }

  // --- Overloading setters for formatting ---

  public void setCode(String code) {
    this.code = (code != null) ? code.trim().toUpperCase(Locale.ROOT) : null;
  }

  public void setName(String name) {
    this.name = (name != null) ? name.trim() : null;
  }
}
