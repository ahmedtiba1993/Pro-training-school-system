package com.tiba.pts.modules.trainingsession.repository;

import com.tiba.pts.core.domain.enums.DurationUnit;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import com.tiba.pts.modules.specialty.domain.entity.Specialty;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.AccessLevel;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.subject.domain.entity.Subject;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.domain.entity.AccreditedPromotion;
import com.tiba.pts.modules.trainingsession.domain.entity.PromotionSubject;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionSubjectResponse;
import com.tiba.pts.modules.trainingsession.repository.projection.PromotionStatsSummaryProjection;
import com.tiba.pts.modules.trainingsession.repository.projection.PromotionSubjectStatsProjection;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest(
    properties = {
      "spring.flyway.enabled=false",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.sql.init.mode=never",
      "spring.jpa.properties.hibernate.generate_statistics=true"
    })
class PromotionSubjectRepositoryTest {

  @Autowired private PromotionSubjectRepository promotionSubjectRepository;
  @Autowired private EntityManager entityManager;

  private AccreditedPromotion accreditedPromotion;
  private AcceleratedPromotion acceleratedPromotion;
  private Subject subject;
  private Period period1;
  private Period period2;

  @BeforeEach
  void setUp() {
    Level level =
        Level.builder()
            .code("BTS")
            .label("Brevet de Technicien Supérieur")
            .accessLevel(AccessLevel.BACCALAUREATE)
            .isActive(true)
            .build();
    entityManager.persist(level);

    Specialty specialty =
        Specialty.builder()
            .code("INFO")
            .label("Informatique")
            .isActive(true)
            .build();
    entityManager.persist(specialty);

    Training accreditedTraining =
        Training.builder()
            .code("BTS_INFO")
            .trainingType(TrainingType.ACCREDITED)
            .status(TrainingStatus.ACTIVE)
            .durationValue(2)
            .durationUnit(DurationUnit.YEARS)
            .level(level)
            .specialty(specialty)
            .build();
    entityManager.persist(accreditedTraining);

    Training acceleratedTraining =
        Training.builder()
            .code("ACC_INFO")
            .trainingType(TrainingType.ACCELERATED)
            .status(TrainingStatus.ACTIVE)
            .durationValue(6)
            .durationUnit(DurationUnit.MONTHS)
            .level(level)
            .specialty(specialty)
            .build();
    entityManager.persist(acceleratedTraining);

    subject =
        Subject.builder()
            .code("INFO_ENG")
            .name("Anglais Technique")
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .defaultCoefficient(new BigDecimal("1.50"))
            .status(SubjectStatus.ACTIVE)
            .training(accreditedTraining)
            .build();
    entityManager.persist(subject);

    AcademicYear academicYear =
        AcademicYear.builder()
            .label("2025-2026")
            .startDate(LocalDate.of(2025, 9, 1))
            .endDate(LocalDate.of(2026, 6, 30))
            .isDefault(true)
            .isLocked(false)
            .status(YearStatus.ENROLLMENT)
            .build();
    entityManager.persist(academicYear);

    period1 =
        Period.builder()
            .label("Semestre 1")
            .startDate(LocalDate.of(2025, 9, 1))
            .endDate(LocalDate.of(2026, 1, 31))
            .orderIndex(1)
            .isLocked(false)
            .academicYear(academicYear)
            .build();
    entityManager.persist(period1);

    period2 =
        Period.builder()
            .label("Semestre 2")
            .startDate(LocalDate.of(2026, 2, 1))
            .endDate(LocalDate.of(2026, 6, 30))
            .orderIndex(2)
            .isLocked(false)
            .academicYear(academicYear)
            .build();
    entityManager.persist(period2);

    accreditedPromotion = new AccreditedPromotion();
    accreditedPromotion.setName("Promo BTS INFO 2025");
    accreditedPromotion.setCode("PRM-BTS-2025");
    accreditedPromotion.setRegistrationOpeningDate(LocalDate.of(2025, 6, 1));
    accreditedPromotion.setRegistrationDeadline(LocalDate.of(2025, 8, 31));
    accreditedPromotion.setEnrollmentCount(0);
    accreditedPromotion.setStatus(PromotionStatus.ENROLLMENT);
    accreditedPromotion.setRegistrationFee(new BigDecimal("200.00"));
    accreditedPromotion.setTuitionFee(new BigDecimal("1500.00"));
    accreditedPromotion.setCapacity(30);
    accreditedPromotion.setTraining(accreditedTraining);
    accreditedPromotion.setAcademicYear(academicYear);
    entityManager.persist(accreditedPromotion);

    acceleratedPromotion = new AcceleratedPromotion();
    acceleratedPromotion.setName("Promo ACC INFO 2025");
    acceleratedPromotion.setCode("PRM-ACC-2025");
    acceleratedPromotion.setRegistrationOpeningDate(LocalDate.of(2025, 6, 1));
    acceleratedPromotion.setRegistrationDeadline(LocalDate.of(2025, 8, 31));
    acceleratedPromotion.setStartDate(LocalDate.of(2025, 9, 1));
    acceleratedPromotion.setEndDate(LocalDate.of(2026, 2, 28));
    acceleratedPromotion.setDurationValue(6);
    acceleratedPromotion.setDurationUnit(DurationUnit.MONTHS);
    acceleratedPromotion.setEnrollmentCount(0);
    acceleratedPromotion.setStatus(PromotionStatus.PLANNED);
    acceleratedPromotion.setRegistrationFee(new BigDecimal("100.00"));
    acceleratedPromotion.setTuitionFee(new BigDecimal("800.00"));
    acceleratedPromotion.setCapacity(20);
    acceleratedPromotion.setTraining(acceleratedTraining);
    entityManager.persist(acceleratedPromotion);

    entityManager.flush();
    entityManager.clear();
  }

  @Test
  void shouldAllowSameSubjectAcrossMultiplePeriodsAndRejectDuplicateInSamePeriod() {
    PromotionSubject s1Assignment =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(entityManager.getReference(Subject.class, subject.getId()))
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("1.50"))
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .build();

    PromotionSubject s2Assignment =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(entityManager.getReference(Subject.class, subject.getId()))
            .academicPeriod(entityManager.getReference(Period.class, period2.getId()))
            .coefficient(new BigDecimal("2.00"))
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .build();

    entityManager.persist(s1Assignment);
    entityManager.persist(s2Assignment);
    entityManager.flush();

    assertThat(
            promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodId(
                accreditedPromotion.getId(), subject.getId(), period1.getId()))
        .isTrue();
    assertThat(
            promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodId(
                accreditedPromotion.getId(), subject.getId(), period2.getId()))
        .isTrue();

    PromotionSubject duplicateS1 =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(entityManager.getReference(Subject.class, subject.getId()))
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("1.00"))
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .build();

    assertThrows(
        PersistenceException.class,
        () -> {
          entityManager.persist(duplicateS1);
          entityManager.flush();
        });
  }

  @Test
  void existsByPromotionIdAndSubjectIdAndAcademicPeriodIsNull_shouldDetectShortTermAssignment() {
    PromotionSubject shortTermAssignment =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AcceleratedPromotion.class, acceleratedPromotion.getId()))
            .subject(entityManager.getReference(Subject.class, subject.getId()))
            .academicPeriod(null)
            .coefficient(new BigDecimal("2.00"))
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .build();

    entityManager.persist(shortTermAssignment);
    entityManager.flush();
    entityManager.clear();

    assertThat(
            promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodIsNull(
                acceleratedPromotion.getId(), subject.getId()))
        .isTrue();
    assertThat(
            promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodIsNull(
                accreditedPromotion.getId(), subject.getId()))
        .isFalse();
  }

  @Test
  void getStatsByPromotionId_shouldSumSnapshotTotalHoursEvenAfterCatalogSubjectUpdate() {
    PromotionSubject s1Assignment =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(entityManager.getReference(Subject.class, subject.getId()))
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("1.50"))
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .build();
    entityManager.persist(s1Assignment);
    entityManager.flush();

    Subject managedSubject = entityManager.find(Subject.class, subject.getId());
    managedSubject.setTheoryHours(50);
    managedSubject.setPracticalHours(40);
    managedSubject.setTotalHours(90);
    entityManager.flush();
    entityManager.clear();

    PromotionSubjectStatsProjection stats =
        promotionSubjectRepository.getStatsByPromotionId(accreditedPromotion.getId());

    assertThat(stats.getTotalSubjects()).isEqualTo(1L);
    assertThat(stats.getTotalCoefficient()).isEqualByComparingTo("1.50");
    assertThat(stats.getGlobalHourlyVolume()).isEqualTo(30L);
  }

  @Test
  void persist_whenHourSnapshotsAreNull_shouldFailNotNullConstraint() {
    PromotionSubject missingHours =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(entityManager.getReference(Subject.class, subject.getId()))
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("1.50"))
            .theoryHours(null)
            .practicalHours(10)
            .totalHours(30)
            .build();

    assertThrows(
        PersistenceException.class,
        () -> {
          entityManager.persist(missingHours);
          entityManager.flush();
        });
  }

  @Test
  void findResponsesByPromotionId_shouldReturnSortedDtosInSingleQuery() {
    Subject managedExisting = entityManager.find(Subject.class, subject.getId());
    Training training = managedExisting.getTraining();

    Subject algoSubject =
        Subject.builder()
            .code("INFO_ALGO")
            .name("algorithmique")
            .theoryHours(18)
            .practicalHours(12)
            .totalHours(30)
            .defaultCoefficient(new BigDecimal("2.00"))
            .status(SubjectStatus.ACTIVE)
            .training(training)
            .build();
    entityManager.persist(algoSubject);

    Subject databasesSubject =
        Subject.builder()
            .code("INFO_DB")
            .name("Bases de Données")
            .theoryHours(24)
            .practicalHours(16)
            .totalHours(40)
            .defaultCoefficient(new BigDecimal("3.00"))
            .status(SubjectStatus.ACTIVE)
            .training(training)
            .build();
    entityManager.persist(databasesSubject);

    PromotionSubject psEnglish =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(managedExisting)
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("1.50"))
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .build();
    PromotionSubject psAlgo =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(algoSubject)
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("2.00"))
            .theoryHours(18)
            .practicalHours(12)
            .totalHours(30)
            .build();
    PromotionSubject psDatabases =
        PromotionSubject.builder()
            .promotion(entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(databasesSubject)
            .academicPeriod(entityManager.getReference(Period.class, period2.getId()))
            .coefficient(new BigDecimal("3.00"))
            .theoryHours(24)
            .practicalHours(16)
            .totalHours(40)
            .build();

    entityManager.persist(psEnglish);
    entityManager.persist(psAlgo);
    entityManager.persist(psDatabases);
    entityManager.flush();
    entityManager.clear();

    Statistics statistics =
        entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    statistics.clear();

    List<PromotionSubjectResponse> responses =
        promotionSubjectRepository.findResponsesByPromotionId(accreditedPromotion.getId());

    assertThat(responses)
        .extracting(PromotionSubjectResponse::subjectName)
        .containsExactly("algorithmique", "Anglais Technique", "Bases de Données");
    assertThat(responses.get(0).theoryHours()).isEqualTo(18);
    assertThat(responses.get(0).practicalHours()).isEqualTo(12);
    assertThat(responses.get(0).totalHours()).isEqualTo(30);
    assertThat(responses.get(0).coefficient()).isEqualByComparingTo("2.00");
    assertThat(statistics.getPrepareStatementCount()).isEqualTo(1L);
  }

  @Test
  void findResponsesByPromotionIdAndAcademicPeriodId_shouldFilterSortAndRunInSingleQuery() {
    Subject managedExisting = entityManager.find(Subject.class, subject.getId());
    Training training = managedExisting.getTraining();

    Subject algoSubject =
        Subject.builder()
            .code("INFO_ALGO_P")
            .name("algorithmique")
            .theoryHours(18)
            .practicalHours(12)
            .totalHours(30)
            .defaultCoefficient(new BigDecimal("2.00"))
            .status(SubjectStatus.ACTIVE)
            .training(training)
            .build();
    entityManager.persist(algoSubject);

    Subject p2Subject =
        Subject.builder()
            .code("INFO_DB_P")
            .name("Bases de Données")
            .theoryHours(24)
            .practicalHours(16)
            .totalHours(40)
            .defaultCoefficient(new BigDecimal("3.00"))
            .status(SubjectStatus.ACTIVE)
            .training(training)
            .build();
    entityManager.persist(p2Subject);

    entityManager.persist(
        PromotionSubject.builder()
            .promotion(
                entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(managedExisting)
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("1.50"))
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .build());
    entityManager.persist(
        PromotionSubject.builder()
            .promotion(
                entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(algoSubject)
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("2.00"))
            .theoryHours(18)
            .practicalHours(12)
            .totalHours(30)
            .build());
    entityManager.persist(
        PromotionSubject.builder()
            .promotion(
                entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(p2Subject)
            .academicPeriod(entityManager.getReference(Period.class, period2.getId()))
            .coefficient(new BigDecimal("3.00"))
            .theoryHours(24)
            .practicalHours(16)
            .totalHours(40)
            .build());
    entityManager.flush();
    entityManager.clear();

    Statistics statistics =
        entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    statistics.clear();

    List<PromotionSubjectResponse> responses =
        promotionSubjectRepository.findResponsesByPromotionIdAndAcademicPeriodId(
            accreditedPromotion.getId(), period1.getId());

    assertThat(responses)
        .extracting(PromotionSubjectResponse::subjectName)
        .containsExactly("algorithmique", "Anglais Technique");
    assertThat(statistics.getPrepareStatementCount()).isEqualTo(1L);
  }

  @Test
  void findStatsSummaryByPromotionId_shouldReturnSingleQueryStatsForAccreditedAndShortTermPromotions() {
    Subject managedExisting = entityManager.find(Subject.class, subject.getId());
    Training training = managedExisting.getTraining();

    Subject secondSubject =
        Subject.builder()
            .code("INFO_WEB")
            .name("Développement Web")
            .theoryHours(15)
            .practicalHours(15)
            .totalHours(30)
            .defaultCoefficient(new BigDecimal("2.50"))
            .status(SubjectStatus.ACTIVE)
            .training(training)
            .build();
    entityManager.persist(secondSubject);

    entityManager.persist(
        PromotionSubject.builder()
            .promotion(
                entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(managedExisting)
            .academicPeriod(entityManager.getReference(Period.class, period1.getId()))
            .coefficient(new BigDecimal("1.50"))
            .theoryHours(20)
            .practicalHours(10)
            .totalHours(30)
            .build());
    entityManager.persist(
        PromotionSubject.builder()
            .promotion(
                entityManager.getReference(AccreditedPromotion.class, accreditedPromotion.getId()))
            .subject(secondSubject)
            .academicPeriod(entityManager.getReference(Period.class, period2.getId()))
            .coefficient(new BigDecimal("2.50"))
            .theoryHours(15)
            .practicalHours(15)
            .totalHours(30)
            .build());
    entityManager.flush();
    entityManager.clear();

    Statistics statistics =
        entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    statistics.clear();

    PromotionStatsSummaryProjection accreditedStats =
        promotionSubjectRepository
            .findStatsSummaryByPromotionId(accreditedPromotion.getId())
            .orElseThrow();

    assertThat(accreditedStats.getPromotionName()).isEqualTo("Promo BTS INFO 2025");
    assertThat(accreditedStats.getTrainingType()).isEqualTo(TrainingType.ACCREDITED);
    assertThat(accreditedStats.getPromotionStatus()).isEqualTo(PromotionStatus.ENROLLMENT);
    assertThat(accreditedStats.getAcademicYearLabel()).isEqualTo("2025-2026");
    assertThat(accreditedStats.getLevelCode()).isEqualTo("BTS");
    assertThat(accreditedStats.getSpecialtyCode()).isEqualTo("INFO");
    assertThat(accreditedStats.getTotalSubjects()).isEqualTo(2L);
    assertThat(accreditedStats.getTotalCoefficient()).isEqualByComparingTo("4.00");
    assertThat(accreditedStats.getGlobalHourlyVolume()).isEqualTo(60L);
    assertThat(statistics.getPrepareStatementCount()).isEqualTo(1L);

    statistics.clear();
    PromotionStatsSummaryProjection acceleratedStats =
        promotionSubjectRepository
            .findStatsSummaryByPromotionId(acceleratedPromotion.getId())
            .orElseThrow();

    assertThat(acceleratedStats.getPromotionName()).isEqualTo("Promo ACC INFO 2025");
    assertThat(acceleratedStats.getTrainingType()).isEqualTo(TrainingType.ACCELERATED);
    assertThat(acceleratedStats.getPromotionStatus()).isEqualTo(PromotionStatus.PLANNED);
    assertThat(acceleratedStats.getAcademicYearLabel()).isNull();
    assertThat(acceleratedStats.getTotalSubjects()).isEqualTo(0L);
    assertThat(acceleratedStats.getTotalCoefficient()).isEqualByComparingTo("0");
    assertThat(acceleratedStats.getGlobalHourlyVolume()).isEqualTo(0L);
    assertThat(statistics.getPrepareStatementCount()).isEqualTo(1L);

    assertThat(promotionSubjectRepository.findStatsSummaryByPromotionId(999999L)).isEmpty();
  }
}
