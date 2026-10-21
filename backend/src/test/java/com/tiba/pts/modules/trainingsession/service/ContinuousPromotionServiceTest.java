package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.domain.enums.DurationUnit;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.ContinuousPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionRequest;
import com.tiba.pts.modules.trainingsession.mapper.ContinuousPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.ContinuousPromotionRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContinuousPromotionServiceTest {

  @Mock
  private ContinuousPromotionRepository continuousPromotionRepository;

  @Mock
  private ContinuousPromotionMapper mapper;

  @Mock
  private TrainingRepository trainingRepository;

  @Mock
  private PromotionRepository promotionRepository;

  @InjectMocks
  private ContinuousPromotionService service;

  private Training training;
  private ContinuousPromotionRequest request;

  @BeforeEach
  void setUp() {
    training = Training.builder()
        .id(3L)
        .code("1S-DEV-CON")
        .trainingType(TrainingType.CONTINUOUS)
        .status(TrainingStatus.ACTIVE)
        .durationValue(6)
        .durationUnit(DurationUnit.MONTHS)
        .build();

    request = new ContinuousPromotionRequest();
    request.setName("Session Dév Soir");
    request.setTrainingId(3L);
    request.setStartDate(LocalDate.of(2026, 10, 1));
    request.setEndDate(LocalDate.of(2027, 3, 31));
    request.setRegistrationOpeningDate(LocalDate.of(2026, 8, 15));
    request.setRegistrationDeadline(LocalDate.of(2026, 9, 28));
    request.setRegistrationFee(new BigDecimal("120.00"));
    request.setTuitionFee(new BigDecimal("1800.00"));
    request.setCapacity(25);
  }

  @Test
  @DisplayName("Should generate S01 code when first promotion for training in given month")
  void create_shouldGenerateS01Code_whenFirstPromotionInMonth() {
    // Given
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.getName())).thenReturn(false);
    when(trainingRepository.findById(3L)).thenReturn(Optional.of(training));
    when(promotionRepository.countByCodeStartingWithIgnoreCase("1S-DEV-CON-2610-S")).thenReturn(0L);
    when(promotionRepository.existsByCodeIgnoreCase("1S-DEV-CON-2610-S01")).thenReturn(false);

    ContinuousPromotion promotionToSave = new ContinuousPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    ContinuousPromotion savedPromotion = new ContinuousPromotion();
    savedPromotion.setId(60L);
    savedPromotion.setCode("1S-DEV-CON-2610-S01");
    when(continuousPromotionRepository.save(any(ContinuousPromotion.class))).thenReturn(savedPromotion);

    // When
    Long resultId = service.create(request);

    // Then
    assertThat(resultId).isEqualTo(60L);

    ArgumentCaptor<ContinuousPromotion> captor = ArgumentCaptor.forClass(ContinuousPromotion.class);
    verify(continuousPromotionRepository).save(captor.capture());
    ContinuousPromotion captured = captor.getValue();

    assertThat(captured.getCode()).isEqualTo("1S-DEV-CON-2610-S01");
    assertThat(captured.getTraining()).isEqualTo(training);
    assertThat(captured.getStatus()).isEqualTo(PromotionStatus.PLANNED);
    assertThat(captured.getEnrollmentCount()).isEqualTo(0);
    assertThat(captured.getDurationValue()).isEqualTo(6);
    assertThat(captured.getDurationUnit()).isEqualTo(DurationUnit.MONTHS);
  }

  @Test
  @DisplayName("Should generate S02 code when second promotion for training in same month")
  void create_shouldGenerateS02Code_whenSecondPromotionInMonth() {
    // Given
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.getName())).thenReturn(false);
    when(trainingRepository.findById(3L)).thenReturn(Optional.of(training));
    when(promotionRepository.countByCodeStartingWithIgnoreCase("1S-DEV-CON-2610-S")).thenReturn(1L);
    when(promotionRepository.existsByCodeIgnoreCase("1S-DEV-CON-2610-S02")).thenReturn(false);

    ContinuousPromotion promotionToSave = new ContinuousPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    ContinuousPromotion savedPromotion = new ContinuousPromotion();
    savedPromotion.setId(61L);
    when(continuousPromotionRepository.save(any(ContinuousPromotion.class))).thenReturn(savedPromotion);

    // When
    Long resultId = service.create(request);

    // Then
    assertThat(resultId).isEqualTo(61L);

    ArgumentCaptor<ContinuousPromotion> captor = ArgumentCaptor.forClass(ContinuousPromotion.class);
    verify(continuousPromotionRepository).save(captor.capture());
    assertThat(captor.getValue().getCode()).isEqualTo("1S-DEV-CON-2610-S02");
  }

  @Test
  @DisplayName("Should throw EntityAlreadyExistsException when promotion name already exists")
  void create_shouldThrowException_whenNameExists() {
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.getName())).thenReturn(true);

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(EntityAlreadyExistsException.class)
        .hasMessage("PROMOTION_NAME_ALREADY_EXISTS");
  }

  @Test
  @DisplayName("Should throw ResourceNotFoundException when training does not exist")
  void create_shouldThrowException_whenTrainingNotFound() {
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.getName())).thenReturn(false);
    when(trainingRepository.findById(3L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("TRAINING_NOT_FOUND");
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when training is not active")
  void create_shouldThrowException_whenTrainingNotActive() {
    training.setStatus(TrainingStatus.DRAFT);
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.getName())).thenReturn(false);
    when(trainingRepository.findById(3L)).thenReturn(Optional.of(training));

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("TRAINING_MUST_BE_ACTIVE");
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when training type is not CONTINUOUS")
  void create_shouldThrowException_whenTrainingTypeMismatch() {
    training.setTrainingType(TrainingType.ACCELERATED);
    when(continuousPromotionRepository.existsByNameIgnoreCase(request.getName())).thenReturn(false);
    when(trainingRepository.findById(3L)).thenReturn(Optional.of(training));

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("TRAINING_TYPE_MUST_BE_CONTINUOUS");
  }

  @Test
  @DisplayName("Should be idempotent and do nothing when changing to identical status")
  void changeStatus_shouldBeIdempotent_whenStatusIsIdentical() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    service.changeStatus(60L, PromotionStatus.PLANNED);

    verify(continuousPromotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should update status when transition is valid")
  void changeStatus_shouldUpdateStatus_whenTransitionIsValid() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    service.changeStatus(60L, PromotionStatus.ENROLLMENT);

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.ENROLLMENT);
    verify(continuousPromotionRepository).save(promotion);
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when transition is invalid")
  void changeStatus_shouldThrowException_whenTransitionIsInvalid() {
    ContinuousPromotion promotion = new ContinuousPromotion();
    promotion.setId(60L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(continuousPromotionRepository.findById(60L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> service.changeStatus(60L, PromotionStatus.CLOSING))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("INVALID_STATUS_TRANSITION");

    verify(continuousPromotionRepository, never()).save(any());
  }
}
