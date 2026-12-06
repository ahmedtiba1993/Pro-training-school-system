package com.tiba.pts.modules.profiles.dto.request;

import com.tiba.pts.modules.profiles.domain.enums.Gender;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.Locale;

public record ParentRequest(
    @NotBlank(message = "FIRST_NAME_REQUIRED") String firstName,
    @NotBlank(message = "LAST_NAME_REQUIRED") String lastName,
    String firstNameAr,
    String lastNameAr,
    @Email(message = "PROFILES_PERSON_EMAIL_INVALID") String email,
    @Pattern(regexp = "^\\+?[0-9]{8,15}$", message = "PROFILES_PERSON_PHONE_INVALID") String phone,
    @Pattern(regexp = "^[A-Za-z0-9]{6,20}$", message = "PROFILES_PERSON_CIN_INVALID") String cin,
    Gender gender,
    String profession) {

  public ParentRequest {
    firstName = firstName != null ? firstName.trim() : null;
    lastName = lastName != null ? lastName.trim() : null;
    firstNameAr = normalizeOptional(firstNameAr);
    lastNameAr = normalizeOptional(lastNameAr);
    String normalizedEmail = normalizeOptional(email);
    email = normalizedEmail != null ? normalizedEmail.toLowerCase(Locale.ROOT) : null;
    phone = normalizeOptional(phone);
    String normalizedCin = normalizeOptional(cin);
    cin = normalizedCin != null ? normalizedCin.toUpperCase(Locale.ROOT) : null;
    profession = normalizeOptional(profession);
  }

  private static String normalizeOptional(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
