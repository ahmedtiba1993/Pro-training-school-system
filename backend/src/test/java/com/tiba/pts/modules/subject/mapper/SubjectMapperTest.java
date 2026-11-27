package com.tiba.pts.modules.subject.mapper;

import com.tiba.pts.modules.subject.domain.entity.Subject;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.dto.request.SubjectUpdateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SubjectMapperTest {

  private SubjectMapper mapper;

  @BeforeEach
  void setUp() {
    mapper = new SubjectMapperImpl();
  }

  private Subject buildExistingSubject(String description) {
    return Subject.builder()
        .id(1L)
        .code("INFO_ALGO")
        .name("Algorithmique")
        .description(description)
        .theoryHours(2)
        .practicalHours(2)
        .totalHours(4)
        .defaultCoefficient(new BigDecimal("2.0"))
        .status(SubjectStatus.ACTIVE)
        .build();
  }

  private SubjectUpdateRequest buildUpdateRequest(String description) {
    return new SubjectUpdateRequest(
        "Algorithmique Avancée", description, 3, 1, new BigDecimal("2.5"));
  }

  @Test
  void updateEntityFromRequest_whenDescriptionIsNull_shouldPreserveExistingDescription() {
    Subject subject = buildExistingSubject("Description pédagogique existante");
    SubjectUpdateRequest request = buildUpdateRequest(null);

    mapper.updateEntityFromRequest(request, subject);

    assertEquals("Algorithmique Avancée", subject.getName());
    assertEquals(3, subject.getTheoryHours());
    assertEquals("Description pédagogique existante", subject.getDescription());
  }

  @Test
  void updateEntityFromRequest_whenDescriptionIsProvided_shouldUpdateDescription() {
    Subject subject = buildExistingSubject("Ancienne description");
    SubjectUpdateRequest request = buildUpdateRequest("Nouvelle description complète");

    mapper.updateEntityFromRequest(request, subject);

    assertEquals("Nouvelle description complète", subject.getDescription());
  }

  @Test
  void updateEntityFromRequest_whenDescriptionIsEmpty_shouldClearDescription() {
    Subject subject = buildExistingSubject("Ancienne description");
    SubjectUpdateRequest request = buildUpdateRequest("");

    mapper.updateEntityFromRequest(request, subject);

    assertEquals("", subject.getDescription());
  }
}
