package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.domain.event.AcademicYearStatusChangedEvent;
import com.tiba.pts.modules.academicyear.domain.event.BeforeAcademicYearDeleteEvent;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.AccreditedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.AccreditedPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.AccreditedPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.mapper.AccreditedPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.AccreditedPromotionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccreditedPromotionServiceTest {

  @Mock private AccreditedPromotionRepository accreditedPromotionRepository;
  @Mock private AccreditedPromotionMapper mapper;
  @Mock private TrainingRepository trainingRepository;
  @Mock private AcademicYearRepository academicYearRepository;
  @Mock private PromotionCodeGenerator promotionCodeGenerator;

  @InjectMocks private AccreditedPromotionService service;

  private Training training;
  private AcademicYear academicYear;
  private AccreditedPromotionRequest request;

  @BeforeEach
  void setUp() {
    training =
        Training.builder()
            .id(1L)
            .code("BTS-INFO-HOM")
            .trainingType(TrainingType.ACCREDITED)
            .status(TrainingStatus.ACTIVE)
            .build();

    academicYear =
        AcademicYear.builder()
            .id(10L)
            .label("2025-2026")
            .status(YearStatus.ENROLLMENT)
            .isLocked(false)
            .startDate(LocalDate.of(2025, 9, 1))
            .endDate(LocalDate.of(2026, 6, 30))
            .build();

    request =
        new AccreditedPromotionRequest(
            "Promotion Informatique Septembre",
            LocalDate.of(2025, 6, 1),
            LocalDate.of(2025, 8, 31),
            new BigDecimal("200.00"),
            new BigDecimal("1500.00"),
            30,
            1L,
            10L);
  }

  @Test
  @DisplayName("Should create accredited promotion and generate code")
  void createAccreditedPromotion_shouldSucceed() {
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));
    when(accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndStatusNot(
            1L, 10L, PromotionStatus.CANCELLED))
        .thenReturn(false);
    when(promotionCodeGenerator.generateAccreditedCode(training, academicYear))
        .thenReturn("BTS-INFO-HOM-2526");

    AccreditedPromotion promotionToSave = new AccreditedPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    AccreditedPromotion savedPromotion = new AccreditedPromotion();
    savedPromotion.setId(100L);
    when(accreditedPromotionRepository.save(any(AccreditedPromotion.class)))
        .thenReturn(savedPromotion);

    Long resultId = service.createAccreditedPromotion(request);

    assertThat(resultId).isEqualTo(100L);
    ArgumentCaptor<AccreditedPromotion> captor = ArgumentCaptor.forClass(AccreditedPromotion.class);
    verify(accreditedPromotionRepository).save(captor.capture());
    AccreditedPromotion captured = captor.getValue();
    assertThat(captured.getCode()).isEqualTo("BTS-INFO-HOM-2526");
    assertThat(captured.getStatus()).isEqualTo(PromotionStatus.ENROLLMENT);
    assertThat(captured.getEnrollmentCount()).isZero();
    assertThat(captured.getAcademicYear()).isSameAs(academicYear);
  }

  @Test
  @DisplayName("Should set initial status to PLANNED when AcademicYear is PLANNED")
  void createAccreditedPromotion_shouldSetPlannedStatusWhenAcademicYearIsPlanned() {
    academicYear.setStatus(YearStatus.PLANNED);
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));
    when(accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndStatusNot(
            1L, 10L, PromotionStatus.CANCELLED))
        .thenReturn(false);
    when(promotionCodeGenerator.generateAccreditedCode(training, academicYear))
        .thenReturn("BTS-INFO-HOM-2526");

    AccreditedPromotion promotionToSave = new AccreditedPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    AccreditedPromotion savedPromotion = new AccreditedPromotion();
    savedPromotion.setId(101L);
    when(accreditedPromotionRepository.save(any(AccreditedPromotion.class)))
        .thenReturn(savedPromotion);

    service.createAccreditedPromotion(request);

    ArgumentCaptor<AccreditedPromotion> captor = ArgumentCaptor.forClass(AccreditedPromotion.class);
    verify(accreditedPromotionRepository).save(captor.capture());
    assertThat(captor.getValue().getStatus()).isEqualTo(PromotionStatus.PLANNED);
  }

  @Test
  @DisplayName("Should fail create when AcademicYear is IN_PROGRESS")
  void create_shouldThrowWhenAcademicYearInProgress() {
    academicYear.setStatus(YearStatus.IN_PROGRESS);
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));

    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_ACADEMIC_YEAR_MUST_BE_ACTIVE");
  }

  @Test
  @DisplayName("Should fail create when AcademicYear is locked")
  void create_shouldThrowWhenAcademicYearLocked() {
    academicYear.setIsLocked(true);
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));

    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_ACADEMIC_YEAR_IS_LOCKED");
  }

  @Test
  @DisplayName("Should throw EntityAlreadyExistsException when non-cancelled promotion exists for training and year")
  void create_shouldThrowWhenNonCancelledPromotionAlreadyExistsForTrainingAndYear() {
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));
    when(accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndStatusNot(
            1L, 10L, PromotionStatus.CANCELLED))
        .thenReturn(true);

    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(EntityAlreadyExistsException.class)
        .hasMessage("SESSION_ACCREDITED_PROMOTION_ALREADY_EXISTS");
  }

  @Test
  @DisplayName("Should fail update when capacity < enrollmentCount")
  void update_shouldThrowWhenCapacityLessThanEnrollments() {
    AccreditedPromotion promotion = buildPromotion(PromotionStatus.ENROLLMENT, 10);
    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    AccreditedPromotionUpdateRequest updateRequest =
        new AccreditedPromotionUpdateRequest(
            "Updated Name",
            LocalDate.of(2025, 6, 1),
            LocalDate.of(2025, 8, 30),
            new BigDecimal("200.00"),
            new BigDecimal("1500.00"),
            9);

    assertThatThrownBy(() -> service.updateAccreditedPromotion(100L, updateRequest))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CAPACITY_LESS_THAN_ENROLLMENT_COUNT");
  }

  @Test
  @DisplayName("Should fail update when registrationDeadline is after promotion startDate")
  void update_shouldThrowWhenRegistrationDeadlineAfterStartDate() {
    AccreditedPromotion promotion = buildPromotion(PromotionStatus.PLANNED, 0);
    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    AccreditedPromotionUpdateRequest updateRequest =
        new AccreditedPromotionUpdateRequest(
            "Updated Name",
            LocalDate.of(2025, 6, 1),
            LocalDate.of(2025, 9, 5),
            new BigDecimal("200.00"),
            new BigDecimal("1500.00"),
            30);

    assertThatThrownBy(() -> service.updateAccreditedPromotion(100L, updateRequest))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE");
  }

  @Test
  @DisplayName("Should block AcademicYear IN_PROGRESS transition when active promotion has no subjects")
  void onAcademicYearStatusChanged_shouldBlockInProgressWhenActivePromotionHasNoSubjects() {
    when(accreditedPromotionRepository.existsActivePromotionWithoutSubjectsByAcademicYearId(10L))
        .thenReturn(true);

    assertThatThrownBy(
            () ->
                service.onAcademicYearStatusChanged(
                    new AcademicYearStatusChangedEvent(10L, YearStatus.IN_PROGRESS)))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_REQUIRES_SUBJECTS_BEFORE_START");

    verify(accreditedPromotionRepository, never()).updateStatusByAcademicYearId(any(), any());
  }

  @Test
  @DisplayName("Should synchronize promotions to IN_PROGRESS when all active promotions have subjects")
  void onAcademicYearStatusChanged_shouldUpdateStatusWhenInProgressAndAllPromotionsHaveSubjects() {
    when(accreditedPromotionRepository.existsActivePromotionWithoutSubjectsByAcademicYearId(10L))
        .thenReturn(false);

    service.onAcademicYearStatusChanged(
        new AcademicYearStatusChangedEvent(10L, YearStatus.IN_PROGRESS));

    verify(accreditedPromotionRepository)
        .updateStatusByAcademicYearId(PromotionStatus.IN_PROGRESS, 10L);
  }

  @Test
  @DisplayName("Should synchronize promotions without subject check for non-IN_PROGRESS statuses")
  void onAcademicYearStatusChanged_shouldUpdateStatusWithoutSubjectCheckForOtherStatuses() {
    service.onAcademicYearStatusChanged(
        new AcademicYearStatusChangedEvent(10L, YearStatus.CLOSING));

    verify(accreditedPromotionRepository, never())
        .existsActivePromotionWithoutSubjectsByAcademicYearId(any());
    verify(accreditedPromotionRepository)
        .updateStatusByAcademicYearId(PromotionStatus.CLOSING, 10L);
  }

  @Test
  @DisplayName("Should block AcademicYear deletion when accredited promotions exist")
  void onBeforeAcademicYearDelete_shouldThrowWhenAcademicYearHasPromotions() {
    when(accreditedPromotionRepository.existsByAcademicYearId(10L)).thenReturn(true);

    assertThatThrownBy(
            () -> service.onBeforeAcademicYearDelete(new BeforeAcademicYearDeleteEvent(10L)))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("ACADEMIC_YEAR_CANNOT_BE_DELETED_HAS_PROMOTIONS");
  }

  @Test
  @DisplayName("Should allow AcademicYear deletion when no accredited promotions exist")
  void onBeforeAcademicYearDelete_shouldPassWhenAcademicYearHasNoPromotions() {
    when(accreditedPromotionRepository.existsByAcademicYearId(10L)).thenReturn(false);

    service.onBeforeAcademicYearDelete(new BeforeAcademicYearDeleteEvent(10L));

    verify(accreditedPromotionRepository).existsByAcademicYearId(10L);
  }

  @Test
  @DisplayName("Should cap limit to 100 in getPromotionsByStatus and getOngoingPromotions")
  void listEndpoints_shouldCapLimitAt100() {
    when(accreditedPromotionRepository.findByStatus(eq(PromotionStatus.IN_PROGRESS), any(Pageable.class)))
        .thenReturn(List.of());
    when(accreditedPromotionRepository.findByStatusIn(anyList(), any(Pageable.class)))
        .thenReturn(List.of());

    service.getPromotionsByStatus(PromotionStatus.IN_PROGRESS, 500);
    service.getOngoingPromotions(null);

    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(accreditedPromotionRepository)
        .findByStatus(eq(PromotionStatus.IN_PROGRESS), captor.capture());
    assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    assertThat(captor.getValue().getSort().getOrderFor("academicYear.startDate")).isNotNull();
    assertThat(captor.getValue().getSort().getOrderFor("academicYear.startDate").isDescending())
        .isTrue();

    verify(accreditedPromotionRepository).findByStatusIn(anyList(), captor.capture());
    assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    assertThat(captor.getValue().getSort().getOrderFor("academicYear.startDate")).isNotNull();
    assertThat(captor.getValue().getSort().getOrderFor("academicYear.startDate").isDescending())
        .isTrue();
  }

  @Test
  void getById_shouldThrowWhenNotFound() {
    when(accreditedPromotionRepository.findById(999L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getById(999L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("SESSION_PROMOTION_NOT_FOUND");
  }

  @Test
  @DisplayName("Should fail update when status is CLOSING")
  void update_shouldThrowWhenStatusIsClosing() {
    AccreditedPromotion promotion = buildPromotion(PromotionStatus.CLOSING, 0);
    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    AccreditedPromotionUpdateRequest updateRequest =
        new AccreditedPromotionUpdateRequest(
            "Updated Name",
            LocalDate.of(2025, 6, 1),
            LocalDate.of(2025, 8, 31),
            new BigDecimal("200.00"),
            new BigDecimal("1500.00"),
            30);

    assertThatThrownBy(() -> service.updateAccreditedPromotion(100L, updateRequest))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS");
    verify(mapper, never()).updateEntity(any(), any());
  }

  @Test
  @DisplayName("Should fail update when modifying registration dates in IN_PROGRESS status")
  void update_shouldThrowWhenModifyingRegistrationDatesInProgress() {
    AccreditedPromotion promotion = buildPromotion(PromotionStatus.IN_PROGRESS, 0);
    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    AccreditedPromotionUpdateRequest updateRequest =
        new AccreditedPromotionUpdateRequest(
            "Updated Name",
            LocalDate.of(2025, 6, 5),
            LocalDate.of(2025, 8, 31),
            new BigDecimal("200.00"),
            new BigDecimal("1500.00"),
            30);

    assertThatThrownBy(() -> service.updateAccreditedPromotion(100L, updateRequest))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_REGISTRATION_DATES_IN_CURRENT_STATUS");
    verify(mapper, never()).updateEntity(any(), any());
  }

  @Test
  @DisplayName("Should allow updating name and capacity in IN_PROGRESS when registration dates unchanged")
  void update_shouldAllowUpdatingNameAndCapacityInProgressWhenRegistrationDatesUnchanged() {
    AccreditedPromotion promotion = buildPromotion(PromotionStatus.IN_PROGRESS, 5);
    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    AccreditedPromotionUpdateRequest updateRequest =
        new AccreditedPromotionUpdateRequest(
            "Updated Name",
            LocalDate.of(2025, 6, 1),
            LocalDate.of(2025, 8, 31),
            new BigDecimal("200.00"),
            new BigDecimal("1500.00"),
            40);

    service.updateAccreditedPromotion(100L, updateRequest);

    verify(mapper).updateEntity(updateRequest, promotion);
  }

  private AccreditedPromotion buildPromotion(PromotionStatus status, int enrollmentCount) {
    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(100L);
    promotion.setName("Promo");
    promotion.setTraining(training);
    promotion.setAcademicYear(academicYear);
    promotion.setRegistrationOpeningDate(LocalDate.of(2025, 6, 1));
    promotion.setRegistrationDeadline(LocalDate.of(2025, 8, 31));
    promotion.setStatus(status);
    promotion.setEnrollmentCount(enrollmentCount);
    promotion.setCapacity(30);
    promotion.setRegistrationFee(new BigDecimal("200.00"));
    promotion.setTuitionFee(new BigDecimal("1500.00"));
    return promotion;
  }
}
