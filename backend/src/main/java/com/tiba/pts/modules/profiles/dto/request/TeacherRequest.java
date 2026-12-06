package com.tiba.pts.modules.profiles.dto.request;

import com.tiba.pts.modules.profiles.domain.enums.AcademicDegree;
import com.tiba.pts.modules.profiles.domain.enums.ContractType;
import com.tiba.pts.modules.profiles.domain.enums.Gender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

public record TeacherRequest(
    @NotBlank(message = "FIRST_NAME_REQUIRED") String firstName,
    @NotBlank(message = "LAST_NAME_REQUIRED") String lastName,
    String firstNameAr,
    String lastNameAr,
    @Email(message = "PROFILES_PERSON_EMAIL_INVALID") String email,
    @Pattern(regexp = "^\\+?[0-9]{8,15}$", message = "PROFILES_PERSON_PHONE_INVALID") String phone,
    @Pattern(regexp = "^[A-Za-z0-9]{6,20}$", message = "PROFILES_PERSON_CIN_INVALID") String cin,
    Gender gender,
    @NotNull(message = "CONTRACT_TYPE_REQUIRED") ContractType contractType,
    @NotNull(message = "HIRE_DATE_REQUIRED") LocalDate hireDate,
    @NotNull(message = "ACADEMIC_DEGREE_REQUIRED") AcademicDegree degree,
    @NotNull(message = "SPECIALTIES_REQUIRED") Set<Long> specialtyIds) {

  public TeacherRequest {
    firstName = firstName != null ? firstName.trim() : null;
    lastName = lastName != null ? lastName.trim() : null;
    firstNameAr = normalizeOptional(firstNameAr);
    lastNameAr = normalizeOptional(lastNameAr);
    String normalizedEmail = normalizeOptional(email);
    email = normalizedEmail != null ? normalizedEmail.toLowerCase(Locale.ROOT) : null;
    phone = normalizeOptional(phone);
    String normalizedCin = normalizeOptional(cin);
    cin = normalizedCin != null ? normalizedCin.toUpperCase(Locale.ROOT) : null;
  }

  private static String normalizeOptional(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
