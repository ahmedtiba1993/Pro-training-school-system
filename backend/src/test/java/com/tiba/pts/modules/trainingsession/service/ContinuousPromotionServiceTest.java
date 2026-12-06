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
import com.tiba.pts.modules.trainingsession.domain.entity.ContinuousPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.mapper.ContinuousPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.ContinuousPromotionRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionSubjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContinuousPromotionServiceTest {

  @Mock private ContinuousPromotionRepository continuousPromotionRepository;
  @Mock private ContinuousPromotionMapper mapper;
  @Mock private TrainingRepository trainingRepository;
  @Mock private ClassGroupRepository classGroupRepository;
  @Mock private PromotionSubjectRepository promotionSubjectRepository;
  @Mock private PromotionCodeGenerator promotionCodeGenerator;

  @InjectMocks private ContinuousPromotionService service;

  private Training training;
  private ContinuousPromotionRequest request;

  @BeforeEach
  void setUp() {
    training =
        Training.builder()
            .id(3L)
            .code("1S-DEV-CON")
            .trainingType(TrainingType.CONTINUOUS)
            .status(TrainingStatus.ACTIVE)
            .durationValue(6)
            .durationUnit(DurationUnit.MONTHS)
            .build();

    request =
        new ContinuousPromotionRequest(
            "Session Dév Soir",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            25,
            null,
            3L);
  }

  @Test
  @DisplayName("Should create continuous promotion with generated code")
  void create_shouldSucceed() {
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.name())).thenReturn(false);
    when(trainingRepository.findById(3L)).thenReturn(Optional.of(training));
    when(promotionCodeGenerator.generateSessionCode(training, request.startDate()))
        .thenReturn("1S-DEV-CON-2610-S01");

    ContinuousPromotion toSave = new ContinuousPromotion();
    when(mapper.toEntity(request)).thenReturn(toSave);

    ContinuousPromotion saved = new ContinuousPromotion();
    saved.setId(60L);
    when(continuousPromotionRepository.save(any(ContinuousPromotion.class))).thenReturn(saved);

    Long resultId = service.create(request);

    assertThat(resultId).isEqualTo(60L);
    ArgumentCaptor<ContinuousPromotion> captor = ArgumentCaptor.forClass(ContinuousPromotion.class);
    verify(continuousPromotionRepository).save(captor.capture());
    assertThat(captor.getValue().getCode()).isEqualTo("1S-DEV-CON-2610-S01");
    assertThat(captor.getValue().getDurationUnit()).isEqualTo(DurationUnit.MONTHS);
    assertThat(captor.getValue().getMinCapacity()).isEqualTo(1);
  }

  @Test
  void create_shouldThrowWhenNameExists() {
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.name())).thenReturn(true);

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(EntityAlreadyExistsException.class)
        .hasMessage("SESSION_PROMOTION_NAME_ALREADY_EXISTS");
  }

  @Test
  void create_shouldThrowWhenTrainingNotFound() {
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.name())).thenReturn(false);
    when(trainingRepository.findById(3L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("SESSION_TRAINING_NOT_FOUND");
  }

  @Test
  void update_shouldEnforceAntiEvictionAndNameUniqueness() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setName("Old Name");
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(10);
    promotion.setCapacity(25);
    promotion.setRegistrationOpeningDate(LocalDate.of(2026, 8, 15));
    promotion.setStartDate(LocalDate.of(2026, 10, 1));
    promotion.setRegistrationFee(new BigDecimal("120.00"));
    promotion.setTuitionFee(new BigDecimal("1800.00"));

    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));
    when(continuousPromotionRepository.existsByNameIgnoreCaseAndIdNot("Taken Name", 60L))
        .thenReturn(true);

    ContinuousPromotionUpdateRequest duplicateName =
        new ContinuousPromotionUpdateRequest(
            "Taken Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            25,
            null);

    assertThatThrownBy(() -> service.update(60L, duplicateName))
        .isInstanceOf(EntityAlreadyExistsException.class)
        .hasMessage("SESSION_PROMOTION_NAME_ALREADY_EXISTS");

    ContinuousPromotionUpdateRequest smallCapacity =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            5,
            null);

    assertThatThrownBy(() -> service.update(60L, smallCapacity))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CAPACITY_LESS_THAN_ENROLLMENT_COUNT");
  }

  @Test
  void update_shouldRejectFeeChangeWithEnrollments() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setName("Old Name");
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(3);
    promotion.setCapacity(25);
    promotion.setMinCapacity(1);
    promotion.setRegistrationOpeningDate(LocalDate.of(2026, 8, 15));
    promotion.setStartDate(LocalDate.of(2026, 10, 1));
    promotion.setRegistrationFee(new BigDecimal("120.00"));
    promotion.setTuitionFee(new BigDecimal("1800.00"));

    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    ContinuousPromotionUpdateRequest changedRegistrationFee =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("150.00"),
            new BigDecimal("1800.00"),
            25,
            1);

    assertThatThrownBy(() -> service.update(60L, changedRegistrationFee))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_FEES_WITH_ENROLLMENTS");

    ContinuousPromotionUpdateRequest changedTuitionFee =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("2000.00"),
            25,
            1);

    assertThatThrownBy(() -> service.update(60L, changedTuitionFee))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_FEES_WITH_ENROLLMENTS");

    verify(continuousPromotionRepository, never()).save(any());
  }

  @Test
  void update_shouldThrowWhenExistingMinCapacityExceedsNewCapacity() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setName("Old Name");
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(0);
    promotion.setCapacity(25);
    promotion.setMinCapacity(12);
    promotion.setStartDate(LocalDate.of(2026, 10, 1));
    promotion.setRegistrationFee(new BigDecimal("120.00"));
    promotion.setTuitionFee(new BigDecimal("1800.00"));

    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    ContinuousPromotionUpdateRequest reducedCapacity =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            10,
            null);

    assertThatThrownBy(() -> service.update(60L, reducedCapacity))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_MIN_CAPACITY_EXCEEDS_CAPACITY");

    verify(continuousPromotionRepository, never()).save(any());
  }

  @Test
  void update_shouldRejectClosingStatus() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setName("Old Name");
    promotion.setStatus(PromotionStatus.CLOSING);

    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    ContinuousPromotionUpdateRequest updateRequest =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            25,
            null);

    assertThatThrownBy(() -> service.update(60L, updateRequest))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS");

    verify(continuousPromotionRepository, never()).save(any());
  }

  @Test
  void update_shouldRejectRegistrationDatesChangeWhenInProgress() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setName("Old Name");
    promotion.setStatus(PromotionStatus.IN_PROGRESS);
    promotion.setEnrollmentCount(0);
    promotion.setCapacity(25);
    promotion.setMinCapacity(5);
    promotion.setRegistrationOpeningDate(LocalDate.of(2026, 8, 15));
    promotion.setRegistrationDeadline(LocalDate.of(2026, 9, 28));
    promotion.setStartDate(LocalDate.of(2026, 10, 1));
    promotion.setRegistrationFee(new BigDecimal("120.00"));
    promotion.setTuitionFee(new BigDecimal("1800.00"));

    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    ContinuousPromotionUpdateRequest changedOpening =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 20),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            25,
            5);

    assertThatThrownBy(() -> service.update(60L, changedOpening))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_REGISTRATION_DATES_IN_CURRENT_STATUS");

    ContinuousPromotionUpdateRequest changedDeadline =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 25),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            25,
            5);

    assertThatThrownBy(() -> service.update(60L, changedDeadline))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_REGISTRATION_DATES_IN_CURRENT_STATUS");

    verify(continuousPromotionRepository, never()).save(any());
  }

  @Test
  void update_shouldRejectMinCapacityChangeWhenInProgressButAllowUnchangedOrOmitted() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setName("Old Name");
    promotion.setStatus(PromotionStatus.IN_PROGRESS);
    promotion.setEnrollmentCount(0);
    promotion.setCapacity(25);
    promotion.setMinCapacity(5);
    promotion.setRegistrationOpeningDate(LocalDate.of(2026, 8, 15));
    promotion.setRegistrationDeadline(LocalDate.of(2026, 9, 28));
    promotion.setStartDate(LocalDate.of(2026, 10, 1));
    promotion.setRegistrationFee(new BigDecimal("120.00"));
    promotion.setTuitionFee(new BigDecimal("1800.00"));

    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    ContinuousPromotionUpdateRequest changedMinCapacity =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            25,
            8);

    assertThatThrownBy(() -> service.update(60L, changedMinCapacity))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANNOT_MODIFY_MIN_CAPACITY_IN_CURRENT_STATUS");

    verify(continuousPromotionRepository, never()).save(any());

    when(continuousPromotionRepository.save(promotion)).thenReturn(promotion);

    ContinuousPromotionUpdateRequest omittedMinCapacity =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            30,
            null);

    assertThat(service.update(60L, omittedMinCapacity)).isEqualTo(60L);

    ContinuousPromotionUpdateRequest unchangedMinCapacity =
        new ContinuousPromotionUpdateRequest(
            "Old Name",
            LocalDate.of(2026, 8, 15),
            LocalDate.of(2026, 9, 28),
            LocalDate.of(2026, 10, 1),
            LocalDate.of(2027, 3, 31),
            new BigDecimal("120.00"),
            new BigDecimal("1800.00"),
            30,
            5);

    assertThat(service.update(60L, unchangedMinCapacity)).isEqualTo(60L);
    verify(continuousPromotionRepository, times(2)).save(promotion);
  }

  @Test
  void changeStatus_shouldAllowCancelInEnrollmentWithEnrollmentsWhenNoActiveClasses() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(3);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));
    when(classGroupRepository.existsByPromotionIdAndStatusNot(60L, ClassStatus.ARCHIVED))
        .thenReturn(false);

    service.changeStatus(60L, PromotionStatus.CANCELLED, "Effectif insuffisant");

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.CANCELLED);
    assertThat(promotion.getCancellationReason()).isEqualTo("Effectif insuffisant");
    verify(continuousPromotionRepository).save(promotion);
  }

  @Test
  void changeStatus_shouldBlockCancelInEnrollmentWithActiveClasses() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));
    when(classGroupRepository.existsByPromotionIdAndStatusNot(60L, ClassStatus.ARCHIVED))
        .thenReturn(true);

    assertThatThrownBy(() -> service.changeStatus(60L, PromotionStatus.CANCELLED, "Annulation"))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_CANNOT_CANCEL_WITH_ACTIVE_CLASSES");

    verify(continuousPromotionRepository, never()).save(any());
  }

  @Test
  void changeStatus_shouldRequireEnrollmentsBeforeStart() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(0);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> service.changeStatus(60L, PromotionStatus.IN_PROGRESS, null))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START");

    promotion.setEnrollmentCount(null);
    assertThatThrownBy(() -> service.changeStatus(60L, PromotionStatus.IN_PROGRESS, null))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START");

    verify(promotionSubjectRepository, never()).existsByPromotionId(any());
    verify(continuousPromotionRepository, never()).save(any());

    promotion.setEnrollmentCount(1);
    when(promotionSubjectRepository.existsByPromotionId(60L)).thenReturn(true);

    service.changeStatus(60L, PromotionStatus.IN_PROGRESS, null);

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.IN_PROGRESS);
    verify(continuousPromotionRepository).save(promotion);
  }

  @Test
  void changeStatus_shouldRequireSubjectsBeforeStart() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(1);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));
    when(promotionSubjectRepository.existsByPromotionId(60L)).thenReturn(false);

    assertThatThrownBy(() -> service.changeStatus(60L, PromotionStatus.IN_PROGRESS, null))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_PROMOTION_REQUIRES_SUBJECTS_BEFORE_START");

    verify(continuousPromotionRepository, never()).save(any());

    when(promotionSubjectRepository.existsByPromotionId(60L)).thenReturn(true);

    service.changeStatus(60L, PromotionStatus.IN_PROGRESS, null);

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.IN_PROGRESS);
    verify(continuousPromotionRepository).save(promotion);
  }

  @Test
  void changeStatus_shouldPersistTrimmedCancellationReasonOnCancel() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.ENROLLMENT);
    promotion.setEnrollmentCount(0);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));
    when(classGroupRepository.existsByPromotionIdAndStatusNot(60L, ClassStatus.ARCHIVED))
        .thenReturn(false);

    service.changeStatus(60L, PromotionStatus.CANCELLED, "  Manque d'inscrits  ");

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.CANCELLED);
    assertThat(promotion.getCancellationReason()).isEqualTo("Manque d'inscrits");
    verify(continuousPromotionRepository).save(promotion);
  }

  @Test
  void changeStatus_shouldRequireCancellationReasonOnCancel() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(0);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> service.changeStatus(60L, PromotionStatus.CANCELLED, null))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANCELLATION_REASON_REQUIRED");

    assertThatThrownBy(() -> service.changeStatus(60L, PromotionStatus.CANCELLED, "   "))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_CANCELLATION_REASON_REQUIRED");

    verify(continuousPromotionRepository, never()).save(any());
  }

  @Test
  void changeStatus_shouldCancelFromPlannedWithoutEnrollmentOrClassChecks() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(2);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    service.changeStatus(60L, PromotionStatus.CANCELLED, "  Programme reporté  ");

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.CANCELLED);
    assertThat(promotion.getCancellationReason()).isEqualTo("Programme reporté");
    verifyNoInteractions(classGroupRepository);
    verify(continuousPromotionRepository).save(promotion);
  }

  @Test
  void changeStatus_shouldRejectCancelFromInProgress() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.IN_PROGRESS);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> service.changeStatus(60L, PromotionStatus.CANCELLED, "Annulation"))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_INVALID_STATUS_TRANSITION");

    verifyNoInteractions(classGroupRepository);
    verify(continuousPromotionRepository, never()).save(any());
  }
}
