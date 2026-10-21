package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.domain.enums.DurationUnit;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.AcceleratedPromotionRequest;
import com.tiba.pts.modules.trainingsession.mapper.AcceleratedPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.AcceleratedPromotionRepository;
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
class AcceleratedPromotionServiceTest {

  @Mock
  private AcceleratedPromotionRepository acceleratedPromotionRepository;

  @Mock
  private AcceleratedPromotionMapper mapper;

  @Mock
  private TrainingRepository trainingRepository;

  @Mock
  private PromotionRepository promotionRepository;

  @InjectMocks
  private AcceleratedPromotionService service;

  private Training training;
  private AcceleratedPromotionRequest request;

  @BeforeEach
  void setUp() {
    training = Training.builder()
        .id(2L)
        .code("CAP-ELEC-ACC")
        .trainingType(TrainingType.ACCELERATED)
        .status(TrainingStatus.ACTIVE)
        .durationValue(90)
        .durationUnit(DurationUnit.DAYS)
        .build();

    request = new AcceleratedPromotionRequest();
    request.setName("Session Électricité Automne");
    request.setTrainingId(2L);
    request.setStartDate(LocalDate.of(2026, 10, 1));
    request.setEndDate(LocalDate.of(2026, 12, 30));
    request.setRegistrationOpeningDate(LocalDate.of(2026, 8, 1));
    request.setRegistrationDeadline(LocalDate.of(2026, 9, 25));
    request.setRegistrationFee(new BigDecimal("100.00"));
    request.setTuitionFee(new BigDecimal("1500.00"));
    request.setCapacity(20);
  }

  @Test
  @DisplayName("Should generate S01 code when first promotion for training in given month")
  void create_shouldGenerateS01Code_whenFirstPromotionInMonth() {
    // Given
    when(trainingRepository.findById(2L)).thenReturn(Optional.of(training));
    when(promotionRepository.countByCodeStartingWithIgnoreCase("CAP-ELEC-ACC-2610-S")).thenReturn(0L);
    when(promotionRepository.existsByCodeIgnoreCase("CAP-ELEC-ACC-2610-S01")).thenReturn(false);

    AcceleratedPromotion promotionToSave = new AcceleratedPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    AcceleratedPromotion savedPromotion = new AcceleratedPromotion();
    savedPromotion.setId(50L);
    savedPromotion.setCode("CAP-ELEC-ACC-2610-S01");
    when(promotionRepository.save(any(AcceleratedPromotion.class))).thenReturn(savedPromotion);

    // When
    Long resultId = service.create(request);

    // Then
    assertThat(resultId).isEqualTo(50L);

    ArgumentCaptor<AcceleratedPromotion> captor = ArgumentCaptor.forClass(AcceleratedPromotion.class);
    verify(promotionRepository).save(captor.capture());
    AcceleratedPromotion captured = captor.getValue();

    assertThat(captured.getCode()).isEqualTo("CAP-ELEC-ACC-2610-S01");
    assertThat(captured.getTraining()).isEqualTo(training);
    assertThat(captured.getStatus()).isEqualTo(PromotionStatus.PLANNED);
    assertThat(captured.getEnrollmentCount()).isEqualTo(0);
    assertThat(captured.getDurationValue()).isEqualTo(90);
    assertThat(captured.getDurationUnit()).isEqualTo(DurationUnit.DAYS);
  }

  @Test
  @DisplayName("Should generate S02 code when second promotion for training in same month")
  void create_shouldGenerateS02Code_whenSecondPromotionInMonth() {
    // Given
    when(trainingRepository.findById(2L)).thenReturn(Optional.of(training));
    when(promotionRepository.countByCodeStartingWithIgnoreCase("CAP-ELEC-ACC-2610-S")).thenReturn(1L);
    when(promotionRepository.existsByCodeIgnoreCase("CAP-ELEC-ACC-2610-S02")).thenReturn(false);

    AcceleratedPromotion promotionToSave = new AcceleratedPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    AcceleratedPromotion savedPromotion = new AcceleratedPromotion();
    savedPromotion.setId(51L);
    when(promotionRepository.save(any(AcceleratedPromotion.class))).thenReturn(savedPromotion);

    // When
    Long resultId = service.create(request);

    // Then
    assertThat(resultId).isEqualTo(51L);

    ArgumentCaptor<AcceleratedPromotion> captor = ArgumentCaptor.forClass(AcceleratedPromotion.class);
    verify(promotionRepository).save(captor.capture());
    assertThat(captor.getValue().getCode()).isEqualTo("CAP-ELEC-ACC-2610-S02");
  }

  @Test
  @DisplayName("Should throw ResourceNotFoundException when training does not exist")
  void create_shouldThrowException_whenTrainingNotFound() {
    when(trainingRepository.findById(2L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("TRAINING_NOT_FOUND");
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when training is not active")
  void create_shouldThrowException_whenTrainingNotActive() {
    training.setStatus(TrainingStatus.DRAFT);
    when(trainingRepository.findById(2L)).thenReturn(Optional.of(training));

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("TRAINING_MUST_BE_ACTIVE");
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when training type is not ACCELERATED")
  void create_shouldThrowException_whenTrainingTypeMismatch() {
    training.setTrainingType(TrainingType.CONTINUOUS);
    when(trainingRepository.findById(2L)).thenReturn(Optional.of(training));

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("TRAINING_TYPE_MUST_BE_ACCELERATED");
  }

  @Test
  @DisplayName("Should be idempotent and do nothing when changing to identical status")
  void changeStatus_shouldBeIdempotent_whenStatusIsIdentical() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));

    service.changeStatus(50L, PromotionStatus.PLANNED);

    verify(promotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should update status when transition is valid")
  void changeStatus_shouldUpdateStatus_whenTransitionIsValid() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));

    service.changeStatus(50L, PromotionStatus.ENROLLMENT);

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.ENROLLMENT);
    verify(promotionRepository).save(promotion);
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when transition is invalid")
  void changeStatus_shouldThrowException_whenTransitionIsInvalid() {
    AcceleratedPromotion promotion = new AcceleratedPromotion();
    promotion.setId(50L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(acceleratedPromotionRepository.findById(50L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> service.changeStatus(50L, PromotionStatus.CLOSING))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("INVALID_STATUS_TRANSITION");

    verify(promotionRepository, never()).save(any());
  }
}
