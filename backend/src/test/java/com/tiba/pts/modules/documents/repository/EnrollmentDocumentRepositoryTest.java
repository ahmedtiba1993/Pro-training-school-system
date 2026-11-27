package com.tiba.pts.modules.documents.repository;

import com.tiba.pts.modules.documents.domain.entity.EnrollmentDocument;
import com.tiba.pts.modules.documents.domain.enums.DocumentCondition;
import com.tiba.pts.modules.documents.domain.enums.DocumentNature;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest(
    properties = {
      "spring.flyway.enabled=false",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.sql.init.mode=never"
    })
class EnrollmentDocumentRepositoryTest {

  @Autowired private EnrollmentDocumentRepository documentRepository;

  private EnrollmentDocument buildDocument(String code, String label, String labelAr) {
    EnrollmentDocument document = new EnrollmentDocument();
    document.setCode(code);
    document.setLabel(label);
    document.setLabelAr(labelAr);
    document.setQuantity(1);
    document.setNature(DocumentNature.ORIGINAL);
    document.setCondition(DocumentCondition.ALL_REGISTRATIONS);
    document.setMandatory(true);
    document.setIsActive(true);
    return document;
  }

  @Test
  void saveAndFlush_whenDuplicateLabel_shouldThrowDataIntegrityViolationException() {
    documentRepository.saveAndFlush(buildDocument("DOC_1", "Copie CIN", "وثيقة 1"));

    assertThrows(
        DataIntegrityViolationException.class,
        () -> documentRepository.saveAndFlush(buildDocument("DOC_2", "Copie CIN", "وثيقة 2")));
  }

  @Test
  void saveAndFlush_whenDuplicateLabelAr_shouldThrowDataIntegrityViolationException() {
    documentRepository.saveAndFlush(buildDocument("DOC_1", "Copie CIN", "نسخة البطاقة"));

    assertThrows(
        DataIntegrityViolationException.class,
        () -> documentRepository.saveAndFlush(buildDocument("DOC_2", "Autre Document", "نسخة البطاقة")));
  }

  @Test
  void saveAndFlush_whenDuplicateCode_shouldThrowDataIntegrityViolationException() {
    documentRepository.saveAndFlush(buildDocument("DOC_CIN", "Copie CIN", "وثيقة 1"));

    assertThrows(
        DataIntegrityViolationException.class,
        () -> documentRepository.saveAndFlush(buildDocument("DOC_CIN", "Autre Document", "وثيقة 2")));
  }
}
