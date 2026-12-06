package com.tiba.pts.modules.subject.repository;

import com.tiba.pts.core.domain.enums.DurationUnit;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import com.tiba.pts.modules.specialty.domain.entity.Specialty;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.AccessLevel;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.subject.domain.entity.Subject;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.dto.response.SubjectShortResponse;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(
    properties = {
      "spring.flyway.enabled=false",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.sql.init.mode=never",
      "spring.jpa.properties.hibernate.generate_statistics=true"
    })
class SubjectRepositoryTest {

  @Autowired private SubjectRepository subjectRepository;
  @Autowired private EntityManager entityManager;

  private Statistics statistics;
  private final List<Subject> seededSubjects = new ArrayList<>();
  private Level firstLevel;
  private Training secondTraining;

  @BeforeEach
  void setUp() {
    statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    seededSubjects.clear();

    for (int i = 1; i <= 5; i++) {
      Level level =
          Level.builder()
              .code("L" + i)
              .label("Niveau " + i)
              .accessLevel(AccessLevel.BACCALAUREATE)
              .isActive(true)
              .build();
      entityManager.persist(level);

      Specialty specialty =
          Specialty.builder()
              .code("SPEC_" + i)
              .label("Spécialité " + i)
              .isActive(true)
              .build();
      entityManager.persist(specialty);

      Training training =
          Training.builder()
              .code("TR_" + i)
              .trainingType(TrainingType.ACCREDITED)
              .status(TrainingStatus.ACTIVE)
              .durationValue(2)
              .durationUnit(DurationUnit.YEARS)
              .level(level)
              .specialty(specialty)
              .build();
      entityManager.persist(training);

      Subject subject =
          Subject.builder()
              .code(i == 2 ? "INFO_ALGO_2" : "SUBJ_" + i)
              .name(i == 2 ? "Algorithmique Avancée" : "Matière " + i)
              .theoryHours(2)
              .practicalHours(1)
              .totalHours(3)
              .defaultCoefficient(new BigDecimal("2.0"))
              .status(SubjectStatus.ACTIVE)
              .training(training)
              .build();
      entityManager.persist(subject);
      seededSubjects.add(subject);

      if (i == 1) {
        firstLevel = level;
      }
      if (i == 2) {
        secondTraining = training;
      }
    }

    entityManager.flush();
    entityManager.clear();
    statistics.clear();
  }

  @Test
  void findAllWithDetails_shouldLoadTrainingLevelAndSpecialtyInSingleQuery() {
    List<Subject> subjects = subjectRepository.findAllWithDetails();

    assertEquals(5, subjects.size());
    subjects.forEach(
        subject -> {
          assertNotNull(subject.getTraining().getLevel().getCode());
          assertNotNull(subject.getTraining().getSpecialty().getLabel());
        });

    assertEquals(1L, statistics.getPrepareStatementCount());
  }

  @Test
  void findAllPagedWithDetails_shouldExecuteConstantTwoQueriesRegardlessOfN() {
    Page<Subject> page =
        subjectRepository.findAllPagedWithDetails(
            null,
            null,
            null,
            PageRequest.of(0, 3, Sort.by(Sort.Direction.DESC, "createdDate", "id")));

    assertEquals(3, page.getContent().size());
    assertEquals(5L, page.getTotalElements());
    assertEquals(2, page.getTotalPages());

    page.getContent()
        .forEach(
            subject -> {
              assertNotNull(subject.getTraining().getLevel().getCode());
              assertNotNull(subject.getTraining().getSpecialty().getLabel());
            });

    assertEquals(2L, statistics.getPrepareStatementCount());
  }

  @Test
  void findByIdWithDetails_shouldLoadRelationsInSingleQuery() {
    Long targetId = seededSubjects.get(0).getId();

    Subject found = subjectRepository.findByIdWithDetails(targetId).orElseThrow();

    assertEquals("L1", found.getTraining().getLevel().getCode());
    assertEquals("Spécialité 1", found.getTraining().getSpecialty().getLabel());
    assertEquals(1L, statistics.getPrepareStatementCount());
  }

  @Test
  void findWithTrainingById_shouldLoadTrainingInSingleQuery() {
    Long targetId = seededSubjects.get(0).getId();

    Subject found = subjectRepository.findWithTrainingById(targetId).orElseThrow();

    assertEquals(TrainingStatus.ACTIVE, found.getTraining().getStatus());
    assertEquals(1L, statistics.getPrepareStatementCount());
  }

  @Test
  void findAllPagedWithDetails_whenFilteredBySearchLevelAndTraining_shouldReturnMatchingSubjects() {
    Page<Subject> bySearch =
        subjectRepository.findAllPagedWithDetails(
            "  Algo  ", null, null, PageRequest.of(0, 10, Sort.by("id").ascending()));
    assertEquals(1L, bySearch.getTotalElements());
    assertEquals("INFO_ALGO_2", bySearch.getContent().get(0).getCode());

    Page<Subject> byBlankSearch =
        subjectRepository.findAllPagedWithDetails(
            "   ", null, null, PageRequest.of(0, 10));
    assertEquals(5L, byBlankSearch.getTotalElements());

    Page<Subject> byLevel =
        subjectRepository.findAllPagedWithDetails(
            null, firstLevel.getId(), null, PageRequest.of(0, 10));
    assertEquals(1L, byLevel.getTotalElements());
    assertEquals("SUBJ_1", byLevel.getContent().get(0).getCode());

    Page<Subject> byTraining =
        subjectRepository.findAllPagedWithDetails(
            null, null, secondTraining.getId(), PageRequest.of(0, 10));
    assertEquals(1L, byTraining.getTotalElements());
    assertEquals("INFO_ALGO_2", byTraining.getContent().get(0).getCode());
  }

  @Test
  void persist_shouldUseSubjectSeq() {
    Long maxSeededId = seededSubjects.get(seededSubjects.size() - 1).getId();

    Subject nextSubject =
        Subject.builder()
            .code("SUBJ_SEQ_NEXT")
            .name("Séquence dédiée")
            .theoryHours(3)
            .practicalHours(2)
            .totalHours(5)
            .defaultCoefficient(new BigDecimal("1.5"))
            .status(SubjectStatus.DRAFT)
            .training(secondTraining)
            .build();

    entityManager.persist(nextSubject);
    entityManager.flush();

    assertEquals(maxSeededId + 1L, nextSubject.getId());
    assertEquals(5, nextSubject.getTotalHours());
  }

  @Test
  void persist_whenDefaultCoefficientIsNull_shouldFailDatabaseNotNullConstraint() {
    Subject nullCoefSubject =
        Subject.builder()
            .code("SUBJ_NULL_COEF")
            .name("Sans Coef")
            .theoryHours(2)
            .practicalHours(0)
            .totalHours(2)
            .defaultCoefficient(null)
            .status(SubjectStatus.DRAFT)
            .training(secondTraining)
            .build();

    assertThrows(
        PersistenceException.class,
        () -> {
          entityManager.persist(nullCoefSubject);
          entityManager.flush();
        });
  }

  @Test
  void findShortByTrainingIdAndStatus_shouldReturnOnlyActiveSubjectsSortedByNameInSingleQuery() {
    Subject english =
        Subject.builder()
            .code("INFO_ENG")
            .name("anglais technique")
            .theoryHours(2)
            .practicalHours(0)
            .totalHours(2)
            .defaultCoefficient(new BigDecimal("1.0"))
            .status(SubjectStatus.ACTIVE)
            .training(secondTraining)
            .build();
    Subject databases =
        Subject.builder()
            .code("INFO_DB")
            .name("Bases de Données")
            .theoryHours(2)
            .practicalHours(2)
            .totalHours(4)
            .defaultCoefficient(new BigDecimal("2.5"))
            .status(SubjectStatus.ACTIVE)
            .training(secondTraining)
            .build();
    Subject draftSubject =
        Subject.builder()
            .code("INFO_DRAFT")
            .name("Brouillon Caché")
            .theoryHours(1)
            .practicalHours(0)
            .totalHours(1)
            .defaultCoefficient(new BigDecimal("1.0"))
            .status(SubjectStatus.DRAFT)
            .training(secondTraining)
            .build();
    Subject archivedSubject =
        Subject.builder()
            .code("INFO_ARCH")
            .name("Archivée Cachée")
            .theoryHours(1)
            .practicalHours(0)
            .totalHours(1)
            .defaultCoefficient(new BigDecimal("1.0"))
            .status(SubjectStatus.ARCHIVED)
            .training(secondTraining)
            .build();

    entityManager.persist(databases);
    entityManager.persist(english);
    entityManager.persist(draftSubject);
    entityManager.persist(archivedSubject);
    entityManager.flush();
    entityManager.clear();
    statistics.clear();

    List<SubjectShortResponse> result =
        subjectRepository.findShortByTrainingIdAndStatus(
            secondTraining.getId(), SubjectStatus.ACTIVE);

    assertEquals(3, result.size());
    assertEquals(
        List.of("Algorithmique Avancée", "anglais technique", "Bases de Données"),
        result.stream().map(SubjectShortResponse::name).toList());
    assertEquals(0, new BigDecimal("2.0").compareTo(result.get(0).defaultCoefficient()));
    assertEquals(2, result.get(0).theoryHours());
    assertEquals(1, result.get(0).practicalHours());
    assertEquals(0, new BigDecimal("1.0").compareTo(result.get(1).defaultCoefficient()));
    assertEquals(0, new BigDecimal("2.5").compareTo(result.get(2).defaultCoefficient()));
    assertEquals(1L, statistics.getPrepareStatementCount());
  }
}
