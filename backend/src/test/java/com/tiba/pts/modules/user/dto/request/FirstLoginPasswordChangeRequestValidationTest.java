package com.tiba.pts.modules.user.dto.request;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FirstLoginPasswordChangeRequestValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @Test
  @DisplayName("Should pass validation when password has >= 8 characters and matches confirmation")
  void shouldPassValidation_whenPasswordIsValidAndMatches() {
    FirstLoginPasswordChangeRequest request =
        new FirstLoginPasswordChangeRequest("P@ssword123", "P@ssword123");

    Set<ConstraintViolation<FirstLoginPasswordChangeRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should fail validation when password is too short (< 8 characters)")
  void shouldFailValidation_whenPasswordIsTooShort() {
    FirstLoginPasswordChangeRequest request =
        new FirstLoginPasswordChangeRequest("Pass123", "Pass123");

    Set<ConstraintViolation<FirstLoginPasswordChangeRequest>> violations = validator.validate(request);

    assertThat(violations).anyMatch(v -> v.getMessage().equals("USER_PASSWORD_INVALID_LENGTH"));
  }

  @Test
  @DisplayName("Should fail validation when new password is blank")
  void shouldFailValidation_whenNewPasswordIsBlank() {
    FirstLoginPasswordChangeRequest request =
        new FirstLoginPasswordChangeRequest("", "");

    Set<ConstraintViolation<FirstLoginPasswordChangeRequest>> violations = validator.validate(request);

    assertThat(violations).anyMatch(v -> v.getMessage().equals("USER_NEW_PASSWORD_REQUIRED"));
  }

  @Test
  @DisplayName("Should fail validation when confirm password is blank")
  void shouldFailValidation_whenConfirmPasswordIsBlank() {
    FirstLoginPasswordChangeRequest request =
        new FirstLoginPasswordChangeRequest("ValidPassword123", "");

    Set<ConstraintViolation<FirstLoginPasswordChangeRequest>> violations = validator.validate(request);

    assertThat(violations).anyMatch(v -> v.getMessage().equals("USER_CONFIRM_PASSWORD_REQUIRED"));
  }

  @Test
  @DisplayName("Should fail validation when passwords do not match")
  void shouldFailValidation_whenPasswordsDoNotMatch() {
    FirstLoginPasswordChangeRequest request =
        new FirstLoginPasswordChangeRequest("ValidPassword123", "DifferentPassword123");

    Set<ConstraintViolation<FirstLoginPasswordChangeRequest>> violations = validator.validate(request);

    assertThat(violations).anyMatch(v -> v.getMessage().equals("PASSWORDS_DO_NOT_MATCH"));
  }
}
