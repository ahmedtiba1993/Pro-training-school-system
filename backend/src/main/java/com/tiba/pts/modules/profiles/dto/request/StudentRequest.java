package com.tiba.pts.modules.profiles.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.tiba.pts.modules.profiles.domain.enums.Gender;
import com.tiba.pts.modules.profiles.domain.enums.ParentsSituation;
import com.tiba.pts.modules.profiles.domain.enums.StudentResidence;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

public record StudentRequest(
    @NotBlank(message = "FIRST_NAME_REQUIRED") String firstName,
    @NotBlank(message = "LAST_NAME_REQUIRED") String lastName,
    String firstNameAr,
    String lastNameAr,
    @Email(message = "PROFILES_PERSON_EMAIL_INVALID") String email,
    @Pattern(regexp = "^\\+?[0-9]{8,15}$", message = "PROFILES_PERSON_PHONE_INVALID") String phone,
    @Pattern(regexp = "^[A-Za-z0-9]{6,20}$", message = "PROFILES_PERSON_CIN_INVALID") String cin,
    Gender gender,
    @NotNull(message = "BIRTH_DATE_REQUIRED")
        @Past(message = "PROFILES_STUDENT_BIRTH_DATE_MUST_BE_PAST")
        LocalDate birthDate,
    String birthPlace,
    String governorate,
    String delegation,
    String residenceAddress,
    String correspondenceAddress,
    @NotNull(message = "PROFILES_STUDENT_RESIDENCE_REQUIRED") StudentResidence residence,
    ParentsSituation parentsSituation,
    boolean hasChronicDisease,
    String diseaseDescription,
    @Valid List<StudentSiblingRequest> studentSiblings,
    @Valid List<StudentParentRequest> parents) {

  public StudentRequest {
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

  @JsonIgnore
  @AssertTrue(message = "EXACTLY_ONE_LEGAL_GUARDIAN_REQUIRED")
  public boolean isLegalGuardianValid() {
    if (parents == null || parents.isEmpty()) {
      return true;
    }
    long guardianCount = parents.stream().filter(StudentParentRequest::isLegalGuardian).count();
    return guardianCount == 1;
  }

  private static String normalizeOptional(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
