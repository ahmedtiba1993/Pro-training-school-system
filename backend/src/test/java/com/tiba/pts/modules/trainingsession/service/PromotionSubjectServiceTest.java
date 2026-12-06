package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.domain.event.BeforePeriodDeleteEvent;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.classmanagement.domain.entity.ClassGroup;
import com.tiba.pts.modules.examscheduling.domain.entity.ExamTimetable;
import com.tiba.pts.modules.examscheduling.repository.ExamTimetableRepository;
import com.tiba.pts.modules.grading.repository.AssessmentRepository;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.subject.domain.entity.Subject;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.repository.SubjectRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.domain.entity.AccreditedPromotion;
import com.tiba.pts.modules.trainingsession.domain.entity.PromotionSubject;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.PromotionSubjectRequest;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionStatsResponse;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionSubjectResponse;
import com.tiba.pts.modules.trainingsession.mapper.PromotionSubjectMapper;
import com.tiba.pts.modules.trainingsession.mapper.TrainingLabelMapper;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionSubjectRepository;
import com.tiba.pts.modules.trainingsession.repository.projection.PromotionStatsSummaryProjection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PromotionSubjectServiceTest {

  @Mock private PromotionSubjectRepository promotionSubjectRepository;
  @Mock private PromotionRepository promotionRepository;
  @Mock private SubjectRepository subjectRepository;
  @Mock private PeriodRepository periodRepository;
  @Mock private ExamTimetableRepository examTimetableRepository;
  @Mock private AssessmentRepository assessmentRepository;
  @Mock private PromotionSubjectMapper promotionSubjectMapper;
  @Mock private TrainingLabelMapper trainingLabelMapper;

  @InjectMocks private PromotionSubjectService promotionSubjectService;

  @Test
  void create_shouldRejectSubjectFromDifferentTrainingEvenIfSameSpecialty() {
    Training promoTraining = Training.builder().id(10L).build();
    Training subjectTraining = Training.builder().id(20L).build();

    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setTraining(promoTraining);

    Subject subject = Subject.builder().id(2L).status(SubjectStatus.ACTIVE).training(subjectTraining).build();

    PromotionSubjectRequest request =
        new PromotionSubjectRequest(1L, 2L, 5L, new BigDecimal("2.00"), 10, 10);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));
    when(subjectRepository.findById(2L)).thenReturn(Optional.of(subject));

    assertThatThrownBy(() -> promotionSubjectService.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_SUBJECT_TRAINING_MISMATCH");
  }

  @Test
  void create_shouldRejectDuplicateAssignment() {
    Training training = Training.builder().id(10L).build();
    AcademicYear year =
        AcademicYear.builder()
            .id(100L)
            .status(YearStatus.ENROLLMENT)
            .isLocked(false)
            .build();
    Period period = Period.builder().id(5L).academicYear(year).isLocked(false).build();

    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setTraining(training);
    promotion.setAcademicYear(year);

    Subject subject = Subject.builder().id(2L).status(SubjectStatus.ACTIVE).training(training).build();
    PromotionSubjectRequest request =
        new PromotionSubjectRequest(1L, 2L, 5L, new BigDecimal("1.50"), 15, 10);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));
    when(subjectRepository.findById(2L)).thenReturn(Optional.of(subject));
    when(periodRepository.findById(5L)).thenReturn(Optional.of(period));
    when(promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodId(1L, 2L, 5L))
        .thenReturn(true);

    assertThatThrownBy(() -> promotionSubjectService.create(request))
        .isInstanceOf(EntityAlreadyExistsException.class)
        .hasMessage("SESSION_SUBJECT_ALREADY_ASSIGNED");
  }

  @Test
  void create_shouldPersistRequestHoursAndAllowSameSubjectOnAnotherPeriod() {
    Training training = Training.builder().id(10L).build();
    AcademicYear year =
        AcademicYear.builder()
            .id(100L)
            .status(YearStatus.ENROLLMENT)
            .isLocked(false)
            .build();
    Period period2 = Period.builder().id(6L).academicYear(year).isLocked(false).build();

    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setTraining(training);
    promotion.setAcademicYear(year);

    Subject subject =
        Subject.builder()
            .id(2L)
            .status(SubjectStatus.ACTIVE)
            .training(training)
            .theoryHours(24)
            .practicalHours(16)
            .totalHours(40)
            .build();

    PromotionSubjectRequest request =
        new PromotionSubjectRequest(1L, 2L, 6L, new BigDecimal("2.50"), 24, 16);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));
    when(subjectRepository.findById(2L)).thenReturn(Optional.of(subject));
    when(periodRepository.findById(6L)).thenReturn(Optional.of(period2));
    when(promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodId(1L, 2L, 6L))
        .thenReturn(false);
    when(promotionSubjectRepository.save(any(PromotionSubject.class)))
        .thenAnswer(
            invocation -> {
              PromotionSubject saved = invocation.getArgument(0);
              saved.setId(99L);
              return saved;
            });

    Long createdId = promotionSubjectService.create(request);

    assertThat(createdId).isEqualTo(99L);
    ArgumentCaptor<PromotionSubject> captor = ArgumentCaptor.forClass(PromotionSubject.class);
    verify(promotionSubjectRepository).save(captor.capture());

    PromotionSubject persisted = captor.getValue();
    assertThat(persisted.getAcademicPeriod()).isEqualTo(period2);
    assertThat(persisted.getCoefficient()).isEqualByComparingTo("2.50");
    assertThat(persisted.getTheoryHours()).isEqualTo(24);
    assertThat(persisted.getPracticalHours()).isEqualTo(16);
    assertThat(persisted.getTotalHours()).isEqualTo(40);
  }

  @Test
  void create_shouldRejectDuplicateAssignmentForShortTermPromotionWithoutPeriod() {
    Training training = Training.builder().id(10L).build();

    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setTraining(training);

    Subject subject =
        Subject.builder()
            .id(2L)
            .status(SubjectStatus.ACTIVE)
            .training(training)
            .theoryHours(10)
            .practicalHours(20)
            .totalHours(30)
            .build();

    PromotionSubjectRequest request =
        new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("1.50"), 10, 20);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));
    when(subjectRepository.findById(2L)).thenReturn(Optional.of(subject));
    when(promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodIsNull(1L, 2L))
        .thenReturn(true);

    assertThatThrownBy(() -> promotionSubjectService.create(request))
        .isInstanceOf(EntityAlreadyExistsException.class)
        .hasMessage("SESSION_SUBJECT_ALREADY_ASSIGNED");

    verify(promotionSubjectRepository, never()).save(any());
  }

  @Test
  void create_shouldRejectWhenPromotionStatusIsNullOrNotPlannedOrEnrollment() {
    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(null);

    PromotionSubjectRequest request =
        new PromotionSubjectRequest(1L, 2L, 5L, new BigDecimal("2.00"), 10, 10);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> promotionSubjectService.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_STATUS_FORBIDS_SUBJECT_ADDITION");

    promotion.setStatus(PromotionStatus.IN_PROGRESS);
    assertThatThrownBy(() -> promotionSubjectService.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_STATUS_FORBIDS_SUBJECT_ADDITION");
  }

  @Test
  void create_shouldRejectAccreditedPromotionWhenAcademicYearStatusNotPlannedOrEnrollment() {
    Training training = Training.builder().id(10L).build();
    AcademicYear year =
        AcademicYear.builder()
            .id(100L)
            .status(YearStatus.IN_PROGRESS)
            .isLocked(false)
            .build();

    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setTraining(training);
    promotion.setAcademicYear(year);

    Subject subject = Subject.builder().id(2L).status(SubjectStatus.ACTIVE).training(training).build();
    PromotionSubjectRequest request =
        new PromotionSubjectRequest(1L, 2L, 5L, new BigDecimal("2.00"), 10, 10);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));
    when(subjectRepository.findById(2L)).thenReturn(Optional.of(subject));

    assertThatThrownBy(() -> promotionSubjectService.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_ACADEMIC_YEAR_MUST_BE_ACTIVE");
  }

  @Test
  void create_shouldRejectAccreditedPromotionWhenAcademicYearIsLocked() {
    Training training = Training.builder().id(10L).build();
    AcademicYear year =
        AcademicYear.builder()
            .id(100L)
            .status(YearStatus.ENROLLMENT)
            .isLocked(true)
            .build();

    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setTraining(training);
    promotion.setAcademicYear(year);

    Subject subject = Subject.builder().id(2L).status(SubjectStatus.ACTIVE).training(training).build();
    PromotionSubjectRequest request =
        new PromotionSubjectRequest(1L, 2L, 5L, new BigDecimal("2.00"), 10, 10);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));
    when(subjectRepository.findById(2L)).thenReturn(Optional.of(subject));

    assertThatThrownBy(() -> promotionSubjectService.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_ACADEMIC_YEAR_IS_LOCKED");
  }

  @Test
  void create_shouldRejectAccreditedPromotionWhenPeriodIsLocked() {
    Training training = Training.builder().id(10L).build();
    AcademicYear year =
        AcademicYear.builder()
            .id(100L)
            .status(YearStatus.PLANNED)
            .isLocked(false)
            .build();
    Period lockedPeriod = Period.builder().id(5L).academicYear(year).isLocked(true).build();

    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setTraining(training);
    promotion.setAcademicYear(year);

    Subject subject = Subject.builder().id(2L).status(SubjectStatus.ACTIVE).training(training).build();
    PromotionSubjectRequest request =
        new PromotionSubjectRequest(1L, 2L, 5L, new BigDecimal("2.00"), 10, 10);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));
    when(subjectRepository.findById(2L)).thenReturn(Optional.of(subject));
    when(periodRepository.findById(5L)).thenReturn(Optional.of(lockedPeriod));

    assertThatThrownBy(() -> promotionSubjectService.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_ACADEMIC_PERIOD_IS_LOCKED");
  }

  @Test
  void create_shouldPersistHoursAndCalculatedTotalFromRequest() {
    Training training = Training.builder().id(10L).build();
    AcademicYear year =
        AcademicYear.builder()
            .id(100L)
            .status(YearStatus.PLANNED)
            .isLocked(false)
            .build();
    Period period = Period.builder().id(5L).academicYear(year).isLocked(false).build();

    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setTraining(training);
    promotion.setAcademicYear(year);

    Subject subject =
        Subject.builder()
            .id(2L)
            .status(SubjectStatus.ACTIVE)
            .training(training)
            .theoryHours(30)
            .practicalHours(20)
            .totalHours(50)
            .build();

    PromotionSubjectRequest customHoursRequest =
        new PromotionSubjectRequest(1L, 2L, 5L, new BigDecimal("2.00"), 12, 8);

    when(promotionRepository.findById(1L)).thenReturn(Optional.of(promotion));
    when(subjectRepository.findById(2L)).thenReturn(Optional.of(subject));
    when(periodRepository.findById(5L)).thenReturn(Optional.of(period));
    when(promotionSubjectRepository.existsByPromotionIdAndSubjectIdAndAcademicPeriodId(1L, 2L, 5L))
        .thenReturn(false);
    when(promotionSubjectRepository.save(any(PromotionSubject.class)))
        .thenAnswer(
            invocation -> {
              PromotionSubject saved = invocation.getArgument(0);
              saved.setId(77L);
              return saved;
            });

    Long createdId = promotionSubjectService.create(customHoursRequest);
    assertThat(createdId).isEqualTo(77L);

    ArgumentCaptor<PromotionSubject> captor = ArgumentCaptor.forClass(PromotionSubject.class);
    verify(promotionSubjectRepository).save(captor.capture());
    assertThat(captor.getValue().getTheoryHours()).isEqualTo(12);
    assertThat(captor.getValue().getPracticalHours()).isEqualTo(8);
    assertThat(captor.getValue().getTotalHours()).isEqualTo(20);
  }

  @Test
  void getPromotionStats_shouldUseAggregatedProjectionAndTrainingLabelMapper() {
    PromotionStatsSummaryProjection projection =
        new PromotionStatsSummaryProjection() {
          @Override
          public String getPromotionName() {
            return "Promo BTS";
          }

          @Override
          public TrainingType getTrainingType() {
            return TrainingType.ACCREDITED;
          }

          @Override
          public PromotionStatus getPromotionStatus() {
            return PromotionStatus.ENROLLMENT;
          }

          @Override
          public String getAcademicYearLabel() {
            return "2025-2026";
          }

          @Override
          public String getLevelCode() {
            return "BTS";
          }

          @Override
          public String getSpecialtyCode() {
            return "INFO";
          }

          @Override
          public Long getTotalSubjects() {
            return 4L;
          }

          @Override
          public BigDecimal getTotalCoefficient() {
            return new BigDecimal("7.50");
          }

          @Override
          public Long getGlobalHourlyVolume() {
            return 120L;
          }
        };

    when(promotionSubjectRepository.findStatsSummaryByPromotionId(1L))
        .thenReturn(Optional.of(projection));
    when(trainingLabelMapper.mapTrainingLabel("BTS", "INFO")).thenReturn("BTS INFO");

    PromotionStatsResponse stats = promotionSubjectService.getPromotionStats(1L);

    assertThat(stats.promotionName()).isEqualTo("Promo BTS");
    assertThat(stats.promotionType()).isEqualTo("ACCREDITED");
    assertThat(stats.promotionStatus()).isEqualTo(PromotionStatus.ENROLLMENT);
    assertThat(stats.academicYearLabel()).isEqualTo("2025-2026");
    assertThat(stats.totalSubjects()).isEqualTo(4L);
    assertThat(stats.totalCoefficient()).isEqualByComparingTo("7.50");
    assertThat(stats.globalHourlyVolume()).isEqualTo(120L);
    assertThat(stats.trainingLabel()).isEqualTo("BTS INFO");
    verifyNoInteractions(promotionRepository);
  }

  @Test
  void getPromotionStats_shouldThrowWhenPromotionNotFound() {
    when(promotionSubjectRepository.findStatsSummaryByPromotionId(99L))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> promotionSubjectService.getPromotionStats(99L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("SESSION_PROMOTION_NOT_FOUND");
  }

  @Test
  void delete_shouldBlockWhenAssessmentsExist() {
    AcademicYear year =
        AcademicYear.builder().id(100L).status(YearStatus.PLANNED).isLocked(false).build();
    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setAcademicYear(year);

    PromotionSubject ps = PromotionSubject.builder().id(55L).promotion(promotion).build();

    when(promotionSubjectRepository.findById(55L)).thenReturn(Optional.of(ps));
    when(assessmentRepository.existsByPromotionSubjectId(55L)).thenReturn(true);

    assertThatThrownBy(() -> promotionSubjectService.delete(55L))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_SUBJECT_HAS_ASSESSMENTS");

    verify(promotionSubjectRepository, never()).delete(any());
  }

  @Test
  void delete_shouldAllowDeletionInEnrollmentWhenUnlockedAndWithoutAssessments() {
    AcademicYear year =
        AcademicYear.builder().id(100L).status(YearStatus.ENROLLMENT).isLocked(false).build();
    Period period = Period.builder().id(5L).academicYear(year).isLocked(false).build();
    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(1L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setAcademicYear(year);

    PromotionSubject ps =
        PromotionSubject.builder().id(55L).promotion(promotion).academicPeriod(period).build();

    when(promotionSubjectRepository.findById(55L)).thenReturn(Optional.of(ps));
    when(assessmentRepository.existsByPromotionSubjectId(55L)).thenReturn(false);

    promotionSubjectService.delete(55L);

    verify(promotionSubjectRepository).delete(ps);
  }

  @Test
  void delete_shouldBlockWhenAcademicYearOrPeriodIsLocked() {
    AcademicYear lockedYear =
        AcademicYear.builder().id(100L).status(YearStatus.ENROLLMENT).isLocked(true).build();
    AccreditedPromotion promoWithLockedYear = new AccreditedPromotion();
    promoWithLockedYear.setId(1L);
    promoWithLockedYear.setStatus(PromotionStatus.ENROLLMENT);
    promoWithLockedYear.setAcademicYear(lockedYear);

    PromotionSubject psYearLocked =
        PromotionSubject.builder().id(55L).promotion(promoWithLockedYear).build();
    when(promotionSubjectRepository.findById(55L)).thenReturn(Optional.of(psYearLocked));

    assertThatThrownBy(() -> promotionSubjectService.delete(55L))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_ACADEMIC_YEAR_IS_LOCKED");

    AcademicYear unlockedYear =
        AcademicYear.builder().id(100L).status(YearStatus.ENROLLMENT).isLocked(false).build();
    Period lockedPeriod =
        Period.builder().id(6L).academicYear(unlockedYear).isLocked(true).build();
    AccreditedPromotion promoWithUnlockedYear = new AccreditedPromotion();
    promoWithUnlockedYear.setId(2L);
    promoWithUnlockedYear.setStatus(PromotionStatus.ENROLLMENT);
    promoWithUnlockedYear.setAcademicYear(unlockedYear);

    PromotionSubject psPeriodLocked =
        PromotionSubject.builder()
            .id(56L)
            .promotion(promoWithUnlockedYear)
            .academicPeriod(lockedPeriod)
            .build();
    when(promotionSubjectRepository.findById(56L)).thenReturn(Optional.of(psPeriodLocked));

    assertThatThrownBy(() -> promotionSubjectService.delete(56L))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_ACADEMIC_PERIOD_IS_LOCKED");

    verify(promotionSubjectRepository, never()).delete(any());
  }

  @Test
  void getSubjectsByExamTimetable_shouldReturnPeriodSubjectsForAccreditedPromotion() {
    Period period = new Period();
    period.setId(10L);

    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(20L);

    ClassGroup classGroup = new ClassGroup();
    classGroup.setPromotion(promotion);

    ExamTimetable examTimetable = new ExamTimetable();
    examTimetable.setId(1L);
    examTimetable.setPeriod(period);
    examTimetable.setClassGroup(classGroup);

    PromotionSubject ps = new PromotionSubject();
    PromotionSubjectResponse psResponse =
        new PromotionSubjectResponse(1L, "Algo", 20, 20, 40, new BigDecimal("2.00"));

    when(examTimetableRepository.findById(1L)).thenReturn(Optional.of(examTimetable));
    when(promotionSubjectRepository.findByPromotionIdAndAcademicPeriodId(20L, 10L))
        .thenReturn(List.of(ps));
    when(promotionSubjectMapper.toResponseList(List.of(ps))).thenReturn(List.of(psResponse));

    List<PromotionSubjectResponse> actual = promotionSubjectService.getSubjectsByExamTimetable(1L);

    assertThat(actual).containsExactly(psResponse);
  }

  @Test
  void getSubjectsByExamTimetable_shouldSucceedWithoutPeriodForAcceleratedPromotion() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(20L);

    ClassGroup classGroup = new ClassGroup();
    classGroup.setPromotion(promotion);

    ExamTimetable examTimetable = new ExamTimetable();
    examTimetable.setId(1L);
    examTimetable.setPeriod(null);
    examTimetable.setClassGroup(classGroup);

    PromotionSubject ps = new PromotionSubject();
    PromotionSubjectResponse psResponse =
        new PromotionSubjectResponse(1L, "Java", 15, 30, 45, new BigDecimal("3.00"));

    when(examTimetableRepository.findById(1L)).thenReturn(Optional.of(examTimetable));
    when(promotionSubjectRepository.findByPromotionId(20L)).thenReturn(List.of(ps));
    when(promotionSubjectMapper.toResponseList(List.of(ps))).thenReturn(List.of(psResponse));

    List<PromotionSubjectResponse> actual = promotionSubjectService.getSubjectsByExamTimetable(1L);

    assertThat(actual).containsExactly(psResponse);
  }

  @Test
  void onBeforePeriodDelete_shouldBlockWhenSubjectsExist() {
    when(promotionSubjectRepository.existsByAcademicPeriodId(9L)).thenReturn(true);

    assertThatThrownBy(() -> promotionSubjectService.onBeforePeriodDelete(new BeforePeriodDeleteEvent(9L)))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PERIOD_CANNOT_DELETE_HAS_SUBJECTS");
  }

  @Test
  void getSubjectsByPromotion_shouldThrowWhenNotFound() {
    when(promotionSubjectRepository.findResponsesByPromotionId(99L)).thenReturn(List.of());
    when(promotionRepository.existsById(99L)).thenReturn(false);

    assertThatThrownBy(() -> promotionSubjectService.getSubjectsByPromotion(99L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("SESSION_PROMOTION_NOT_FOUND");
  }

  @Test
  void getSubjectsByPromotion_shouldReturnProjectedListWithoutCallingExistsByIdWhenNonEmpty() {
    PromotionSubjectResponse response =
        new PromotionSubjectResponse(1L, "Algorithmique", 20, 10, 30, new BigDecimal("2.00"));
    when(promotionSubjectRepository.findResponsesByPromotionId(1L)).thenReturn(List.of(response));

    List<PromotionSubjectResponse> actual = promotionSubjectService.getSubjectsByPromotion(1L);

    assertThat(actual).containsExactly(response);
    verify(promotionRepository, never()).existsById(any());
    verifyNoInteractions(promotionSubjectMapper);
  }

  @Test
  void getSubjectsByPromotion_shouldReturnEmptyListWhenPromotionExistsWithoutSubjects() {
    when(promotionSubjectRepository.findResponsesByPromotionId(1L)).thenReturn(List.of());
    when(promotionRepository.existsById(1L)).thenReturn(true);

    List<PromotionSubjectResponse> actual = promotionSubjectService.getSubjectsByPromotion(1L);

    assertThat(actual).isEmpty();
    verify(promotionRepository).existsById(1L);
  }

  @Test
  void getSubjectsByPromotionAndPeriod_shouldReturnProjectedListWithoutCallingExistsByIdWhenNonEmpty() {
    PromotionSubjectResponse response =
        new PromotionSubjectResponse(1L, "Algorithmique", 20, 10, 30, new BigDecimal("2.00"));
    when(promotionSubjectRepository.findResponsesByPromotionIdAndAcademicPeriodId(1L, 5L))
        .thenReturn(List.of(response));

    List<PromotionSubjectResponse> actual =
        promotionSubjectService.getSubjectsByPromotionAndPeriod(1L, 5L);

    assertThat(actual).containsExactly(response);
    verify(promotionRepository, never()).existsById(any());
    verify(periodRepository, never()).existsById(any());
    verifyNoInteractions(promotionSubjectMapper);
  }

  @Test
  void getSubjectsByPromotionAndPeriod_shouldReturnEmptyListWhenPromotionAndPeriodExistWithoutSubjects() {
    when(promotionSubjectRepository.findResponsesByPromotionIdAndAcademicPeriodId(1L, 5L))
        .thenReturn(List.of());
    when(promotionRepository.existsById(1L)).thenReturn(true);
    when(periodRepository.existsById(5L)).thenReturn(true);

    List<PromotionSubjectResponse> actual =
        promotionSubjectService.getSubjectsByPromotionAndPeriod(1L, 5L);

    assertThat(actual).isEmpty();
    verify(promotionRepository).existsById(1L);
    verify(periodRepository).existsById(5L);
  }

  @Test
  void getSubjectsByPromotionAndPeriod_shouldThrowWhenPromotionNotFound() {
    when(promotionSubjectRepository.findResponsesByPromotionIdAndAcademicPeriodId(99L, 5L))
        .thenReturn(List.of());
    when(promotionRepository.existsById(99L)).thenReturn(false);

    assertThatThrownBy(() -> promotionSubjectService.getSubjectsByPromotionAndPeriod(99L, 5L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("SESSION_PROMOTION_NOT_FOUND");
    verify(periodRepository, never()).existsById(any());
  }

  @Test
  void getSubjectsByPromotionAndPeriod_shouldThrowWhenPeriodNotFound() {
    when(promotionSubjectRepository.findResponsesByPromotionIdAndAcademicPeriodId(1L, 99L))
        .thenReturn(List.of());
    when(promotionRepository.existsById(1L)).thenReturn(true);
    when(periodRepository.existsById(99L)).thenReturn(false);

    assertThatThrownBy(() -> promotionSubjectService.getSubjectsByPromotionAndPeriod(1L, 99L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("SESSION_ACADEMIC_PERIOD_NOT_FOUND");
  }
}
