package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.domain.enums.DurationUnit;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.classmanagement.domain.enums.ClassStatus;
import com.tiba.pts.modules.classmanagement.repository.ClassGroupRepository;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.AcceleratedPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.AcceleratedPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.mapper.AcceleratedPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.AcceleratedPromotionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AcceleratedPromotionServiceTest {

  @Mock private AcceleratedPromotionRepository acceleratedPromotionRepository;
  @Mock private AcceleratedPromotionMapper mapper;
  @Mock private TrainingRepository trainingRepository;
  @Mock private ClassGroupRepository classGroupRepository;
  @Mock private PromotionCodeGenerator promotionCodeGenerator;

  @InjectMocks private AcceleratedPromotionService service;

  private Training training;
  private AcceleratedPromotionRequest request;

  @BeforeEach
  void setUp() {
    training =
        Training.builder()
            .id(2L)
            .code("CAP-ELEC-ACC")
            .trainingType(TrainingType.ACCELERATED)
            .status(TrainingStatus.ACTIVE)
            .durationValue(90)
            .durationUnit(DurationUnit.DAYS)
            .build();

    request =
        new AcceleratedPromotionRequest(
            "Session Électricité Automne",
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2026, 9, 25),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 12, 30),
            new BigDecimal("100.00"),
            new BigDecimal("1500.00"),
            20,
            120,
            2L);
  }

  @Test
  @DisplayName("Should create accelerated promotion with generated code")
  void create_shouldSucceed() {
    when(acceleratedPromotionRepository.existsByNameIgnoreCase(request.name())).thenReturn(false);
    when(trainingRepository.findById(2L)).thenReturn(Optional.of(training));
    when(promotionCodeGenerator.generateSessionCode(training, request.startDate()))
        .thenReturn("CAP-ELEC-ACC-2610-S01");

    AcceleratedPromotion toSave = new AcceleratedPromotion();
    toSave.setTotalDuration(request.totalDuration());
    when(mapper.toEntity(request)).thenReturn(toSave);

    AcceleratedPromotion saved = new AcceleratedPromotion();
    saved.setId(50L);
    when(acceleratedPromotionRepository.save(any(AcceleratedPromotion.class))).thenReturn(saved);

    Long resultId = service.create(request);

    assertThat(resultId).isEqualTo(50L);
    ArgumentCaptor<AcceleratedPromotion> captor =
        ArgumentCaptor.forClass(AcceleratedPromotion.class);
    verify(acceleratedPromotionRepository).save(captor.capture());
    assertThat(captor.getValue().getCode()).isEqualTo("CAP-ELEC-ACC-2610-S01");
    assertThat(captor.getValue().getStatus()).isEqualTo(PromotionStatus.PLANNED);
    assertThat(captor.getValue().getDurationValue()).isEqualTo(training.getDurationValue());
    assertThat(captor.getValue().getDurationUnit()).isEqualTo(training.getDurationUnit());
    assertThat(captor.getValue().getTotalDuration()).isEqualTo(120);
  }

  @Test
  void create_shouldThrowWhenDuplicateName() {
    when(acceleratedPromotionRepository.existsByNameIgnoreCase(request.name())).thenReturn(true);

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(EntityAlreadyExistsException.class)
        .hasMessage("SESSION_PROMOTION_NAME_ALREADY_EXISTS");
  }

  @Test
  void create_shouldThrowWhenTrainingNotFound() {
    when(acceleratedPromotionRepository.existsByNameIgnoreCase(request.name())).thenReturn(false);
    when(trainingRepository.findById(2L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("SESSION_TRAINING_NOT_FOUND");
  }

  @Test
  void update_shouldRejectWhenStatusIsClosing() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setStatus(PromotionStatus.CLOSING);

    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));

    AcceleratedPromotionUpdateRequest updateRequest =
        new AcceleratedPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2026, 9, 25),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 12, 30),
            new BigDecimal("100.00"),
            new BigDecimal("1500.00"),
            20,
            120);

    assertThatThrownBy(() -> service.update(50L, updateRequest))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS");
  }

  @Test
  void update_shouldEnforceInProgressLocksAndAntiEviction() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setName("Old Name");
    promotion.setStatus(PromotionStatus.IN_PROGRESS);
    promotion.setEnrollmentCount(5);
    promotion.setCapacity(20);
    promotion.setRegistrationOpeningDate(LocalDate.of(2026, 8, 1));
    promotion.setRegistrationDeadline(LocalDate.of(2026, 9, 25));
    promotion.setStartDate(LocalDate.of(2026, 10, 1));
    promotion.setTotalDuration(120);
    promotion.setRegistrationFee(new BigDecimal("100.00"));
    promotion.setTuitionFee(new BigDecimal("1500.00"));

    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));

    AcceleratedPromotionUpdateRequest capacityTooSmall =
        new AcceleratedPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2026, 9, 25),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 12, 30),
            new BigDecimal("100.00"),
            new BigDecimal("1500.00"),
            4,
            120);

    assertThatThrownBy(() -> service.update(50L, capacityTooSmall))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CAPACITY_LESS_THAN_ENROLLMENT_COUNT");

    AcceleratedPromotionUpdateRequest changedOpeningDate =
        new AcceleratedPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 2),
            LocalDate.of(2026, 9, 25),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 12, 30),
            new BigDecimal("100.00"),
            new BigDecimal("1500.00"),
            10,
            120);

    assertThatThrownBy(() -> service.update(50L, changedOpeningDate))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_REGISTRATION_DATES_IN_CURRENT_STATUS");

    AcceleratedPromotionUpdateRequest changedDeadline =
        new AcceleratedPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2026, 9, 26),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 12, 30),
            new BigDecimal("100.00"),
            new BigDecimal("1500.00"),
            10,
            120);

    assertThatThrownBy(() -> service.update(50L, changedDeadline))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_REGISTRATION_DATES_IN_CURRENT_STATUS");

    AcceleratedPromotionUpdateRequest changedStartDate =
        new AcceleratedPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2026, 9, 25),
            LocalDate.of(2026, 10, 5),
            LocalDate.of(2026, 12, 30),
            new BigDecimal("100.00"),
            new BigDecimal("1500.00"),
            10,
            120);

    assertThatThrownBy(() -> service.update(50L, changedStartDate))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_START_DATE_IN_CURRENT_STATUS");

    AcceleratedPromotionUpdateRequest changedTotalDuration =
        new AcceleratedPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2026, 9, 25),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 12, 30),
            new BigDecimal("100.00"),
            new BigDecimal("1500.00"),
            10,
            150);

    assertThatThrownBy(() -> service.update(50L, changedTotalDuration))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_TOTAL_DURATION_IN_CURRENT_STATUS");
  }

  @Test
  void update_shouldLockRegistrationOpeningDateWhenEnrollmentsExist() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setName("Old Name");
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(3);
    promotion.setCapacity(20);
    promotion.setRegistrationOpeningDate(LocalDate.of(2026, 8, 1));
    promotion.setRegistrationDeadline(LocalDate.of(2026, 9, 25));
    promotion.setStartDate(LocalDate.of(2026, 10, 1));
    promotion.setTotalDuration(120);
    promotion.setRegistrationFee(new BigDecimal("100.00"));
    promotion.setTuitionFee(new BigDecimal("1500.00"));

    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));

    AcceleratedPromotionUpdateRequest changedOpeningDate =
        new AcceleratedPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 5),
            LocalDate.of(2026, 9, 25),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 12, 30),
            new BigDecimal("100.00"),
            new BigDecimal("1500.00"),
            20,
            120);

    assertThatThrownBy(() -> service.update(50L, changedOpeningDate))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_REGISTRATION_OPENING_DATE_WITH_ENROLLMENTS");
  }

  @Test
  void changeStatus_shouldBlockCancelWhenActiveClassesExist() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(0);

    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));
    when(classGroupRepository.existsByPromotionIdAndStatusNot(50L, ClassStatus.ARCHIVED))
        .thenReturn(true);

    assertThatThrownBy(() -> service.changeStatus(50L, PromotionStatus.CANCELLED, "Annulation"))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_CANNOT_CANCEL_WITH_ACTIVE_CLASSES");

    verify(acceleratedPromotionRepository, never()).save(any());
  }

  @Test
  void changeStatus_shouldRequireEnrollmentsBeforeStart() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(0);

    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> service.changeStatus(50L, PromotionStatus.IN_PROGRESS, null))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START");

    promotion.setEnrollmentCount(null);
    assertThatThrownBy(() -> service.changeStatus(50L, PromotionStatus.IN_PROGRESS, null))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START");

    verify(acceleratedPromotionRepository, never()).save(any());

    promotion.setEnrollmentCount(1);
    service.changeStatus(50L, PromotionStatus.IN_PROGRESS, null);

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.IN_PROGRESS);
    verify(acceleratedPromotionRepository).save(promotion);
  }

  @Test
  void changeStatus_shouldAllowCancelFromAnyNonTerminalStatusWithTrimmedReason() {
    for (PromotionStatus origin :
        new PromotionStatus[] {
          PromotionStatus.PLANNED,
          PromotionStatus.ENROLLMENT,
          PromotionStatus.IN_PROGRESS,
          PromotionStatus.CLOSING
        }) {
      AcceleratedPromotion promotion = new AcceleratedPromotion();
      promotion.setId(50L);
      promotion.setStatus(origin);
      promotion.setEnrollmentCount(3);

      when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));
      when(classGroupRepository.existsByPromotionIdAndStatusNot(50L, ClassStatus.ARCHIVED))
          .thenReturn(false);

      service.changeStatus(50L, PromotionStatus.CANCELLED, "  Session reportée  ");

      assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.CANCELLED);
      assertThat(promotion.getCancellationReason()).isEqualTo("Session reportée");
    }

    verify(acceleratedPromotionRepository, times(4)).save(any(AcceleratedPromotion.class));
  }

  @Test
  void changeStatus_shouldRequireCancellationReasonOnCancel() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(0);

    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));
    when(classGroupRepository.existsByPromotionIdAndStatusNot(50L, ClassStatus.ARCHIVED))
        .thenReturn(false);

    assertThatThrownBy(() -> service.changeStatus(50L, PromotionStatus.CANCELLED, null))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANCELLATION_REASON_REQUIRED");

    assertThatThrownBy(() -> service.changeStatus(50L, PromotionStatus.CANCELLED, "   "))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANCELLATION_REASON_REQUIRED");

    verify(acceleratedPromotionRepository, never()).save(any());
  }

  @Test
  void changeStatus_shouldRejectCancelFromCompleted() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setStatus(PromotionStatus.COMPLETED);
    promotion.setEnrollmentCount(5);

    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> service.changeStatus(50L, PromotionStatus.CANCELLED, "Annulation"))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_INVALID_STATUS_TRANSITION");

    verifyNoInteractions(classGroupRepository);
    verify(acceleratedPromotionRepository, never()).save(any());
  }

  @Test
  void changeStatus_shouldRejectTransitionsFromCancelled() {
    AcceleratedPromotion cancelled = new AcceleratedPromotion();
    cancelled.setId(51L);
    cancelled.setStatus(PromotionStatus.CANCELLED);
    when(acceleratedPromotionRepository.findById(51L)).thenReturn(Optional.of(cancelled));

    assertThatThrownBy(() -> service.changeStatus(51L, PromotionStatus.PLANNED, null))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_INVALID_STATUS_TRANSITION");

    verify(acceleratedPromotionRepository, never()).save(any());
  }

  @Test
  void getPromotionsByStatus_shouldCapLimitAt100() {
    when(acceleratedPromotionRepository.findByStatus(eq(PromotionStatus.IN_PROGRESS), any(Pageable.class)))
        .thenReturn(Page.empty());

    service.getPromotionsByStatus(PromotionStatus.IN_PROGRESS, null);

    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(acceleratedPromotionRepository)
        .findByStatus(eq(PromotionStatus.IN_PROGRESS), captor.capture());
    assertThat(captor.getValue().getPageSize()).isEqualTo(100);
  }
}
