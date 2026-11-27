package com.tiba.pts.modules.documents.dto.request;

import com.tiba.pts.modules.documents.domain.enums.DocumentCondition;
import com.tiba.pts.modules.documents.domain.enums.DocumentNature;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EnrollmentDocumentRequestValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @Test
  @DisplayName("Should pass validation for valid EnrollmentDocumentRequest")
  void createRequest_whenValid_shouldHaveNoViolations() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L, 2L),
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should fail validation when EnrollmentDocumentRequest levelIds contains only null")
  void createRequest_whenLevelIdsContainsOnlyNull_shouldFailWithLevelIdRequired() {
    Set<Long> levelIds = Collections.singleton(null);
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            levelIds,
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("DOCUMENTS_LEVEL_ID_REQUIRED"));
  }

  @Test
  @DisplayName("Should fail validation when EnrollmentDocumentRequest levelIds mixes valid ID and null")
  void createRequest_whenLevelIdsContainsValidIdAndNull_shouldFailWithLevelIdRequired() {
    Set<Long> levelIds = new HashSet<>(Arrays.asList(1L, null));
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            levelIds,
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("DOCUMENTS_LEVEL_ID_REQUIRED"));
  }

  @Test
  @DisplayName("Should fail validation when EnrollmentDocumentRequest levelIds is empty")
  void createRequest_whenLevelIdsIsEmpty_shouldFailWithLevelIdsRequired() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(),
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("DOCUMENTS_LEVEL_IDS_REQUIRED"));
  }

  @Test
  @DisplayName("Should pass validation when EnrollmentDocumentRequest quantity is 20")
  void createRequest_whenQuantityIs20_shouldHaveNoViolations() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            20,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should pass validation when code is normalized from lowercase and spaces")
  void createRequest_whenCodeIsNormalizedFromLowercaseAndSpaces_shouldHaveNoViolations() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Extrait de naissance",
            "مضمون ولادة",
            " extrait naissance ",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
    assertThat(request.code()).isEqualTo("EXTRAIT_NAISSANCE");
  }

  @Test
  @DisplayName("Should fail validation when EnrollmentDocumentRequest code contains only underscores")
  void createRequest_whenCodeHasOnlyUnderscores_shouldFailWithCodeInvalidFormat() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "___",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("DOCUMENTS_CODE_INVALID_FORMAT"));
  }

  @Test
  @DisplayName("Should fail validation when EnrollmentDocumentRequest code starts with underscore")
  void createRequest_whenCodeStartsWithUnderscore_shouldFailWithCodeInvalidFormat() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            " _abc",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("DOCUMENTS_CODE_INVALID_FORMAT"));
  }

  @Test
  @DisplayName("Should fail validation when EnrollmentDocumentRequest quantity exceeds 20")
  void createRequest_whenQuantityExceeds20_shouldFailWithQuantityMaxExceeded() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            21,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    Set<ConstraintViolation<EnrollmentDocumentRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("DOCUMENTS_QUANTITY_MAX_EXCEEDED"));
  }
}
