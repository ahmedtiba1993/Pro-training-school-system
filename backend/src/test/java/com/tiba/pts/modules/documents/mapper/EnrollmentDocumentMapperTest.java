package com.tiba.pts.modules.documents.mapper;

import com.tiba.pts.modules.documents.domain.entity.EnrollmentDocument;
import com.tiba.pts.modules.documents.domain.enums.DocumentCondition;
import com.tiba.pts.modules.documents.domain.enums.DocumentNature;
import com.tiba.pts.modules.documents.dto.response.EnrollmentDocumentResponse;
import com.tiba.pts.modules.documents.dto.response.EnrollmentDocumentSimpleResponse;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnrollmentDocumentMapperTest {

  private EnrollmentDocumentMapper mapper;

  @BeforeEach
  void setUp() {
    mapper = new EnrollmentDocumentMapperImpl();
  }

  @Test
  void toResponse_shouldMapEntityAndLevelsToImmutableRecords() {
    Level level = new Level();
    level.setId(3L);
    level.setCode("BTP");
    level.setLabel("Brevet de Technicien Professionnel");

    EnrollmentDocument entity = new EnrollmentDocument();
    entity.setId(10L);
    entity.setCode("ACT_NAIS");
    entity.setLabel("Acte de naissance");
    entity.setLabelAr("شهادة الميلاد");
    entity.setQuantity(2);
    entity.setNature(DocumentNature.ORIGINAL);
    entity.setCondition(DocumentCondition.ALL_REGISTRATIONS);
    entity.setMandatory(true);
    entity.setIsActive(true);
    entity.setLevels(Set.of(level));

    EnrollmentDocumentResponse response = mapper.toResponse(entity);

    assertNotNull(response);
    assertEquals(10L, response.id());
    assertEquals("ACT_NAIS", response.code());
    assertEquals("Acte de naissance", response.label());
    assertEquals("شهادة الميلاد", response.labelAr());
    assertEquals(2, response.quantity());
    assertEquals(DocumentNature.ORIGINAL, response.nature());
    assertEquals(DocumentCondition.ALL_REGISTRATIONS, response.condition());
    assertTrue(response.mandatory());
    assertTrue(response.isActive());
    assertNotNull(response.levels());
    assertEquals(1, response.levels().size());
    assertEquals(
        new EnrollmentDocumentResponse.LevelSummaryResponse(
            3L, "BTP", "Brevet de Technicien Professionnel"),
        response.levels().getFirst());
  }

  @Test
  void toSimpleResponse_shouldMapIdAndLabelToRecord() {
    EnrollmentDocument entity = new EnrollmentDocument();
    entity.setId(15L);
    entity.setLabel("Copie CIN");

    EnrollmentDocumentSimpleResponse response = mapper.toSimpleResponse(entity);

    assertEquals(new EnrollmentDocumentSimpleResponse(15L, "Copie CIN"), response);
  }
}
