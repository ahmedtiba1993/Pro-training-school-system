package com.tiba.pts.modules.enrollment.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.Locale;

@Data
public abstract class PersonInfoRequest {
  @NotBlank(message = "FIRST_NAME_REQUIRED")
  private String firstName;

  @NotBlank(message = "LAST_NAME_REQUIRED")
  private String lastName;

  private String firstNameAr;
  private String lastNameAr;

  @Email(message = "PROFILES_PERSON_EMAIL_INVALID")
  private String email;

  @Pattern(regexp = "^\\+?[0-9]{8,15}$", message = "PROFILES_PERSON_PHONE_INVALID")
  private String phone;

  @Pattern(regexp = "^[A-Za-z0-9]{6,20}$", message = "PROFILES_PERSON_CIN_INVALID")
  private String cin;

  public void setFirstName(String firstName) {
    this.firstName = firstName != null ? firstName.trim() : null;
  }

  public void setLastName(String lastName) {
    this.lastName = lastName != null ? lastName.trim() : null;
  }

  public void setFirstNameAr(String firstNameAr) {
    this.firstNameAr = normalizeOptional(firstNameAr);
  }

  public void setLastNameAr(String lastNameAr) {
    this.lastNameAr = normalizeOptional(lastNameAr);
  }

  public void setEmail(String email) {
    String normalized = normalizeOptional(email);
    this.email = normalized != null ? normalized.toLowerCase(Locale.ROOT) : null;
  }

  public void setPhone(String phone) {
    this.phone = normalizeOptional(phone);
  }

  public void setCin(String cin) {
    String normalized = normalizeOptional(cin);
    this.cin = normalized != null ? normalized.toUpperCase(Locale.ROOT) : null;
  }

  private static String normalizeOptional(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
