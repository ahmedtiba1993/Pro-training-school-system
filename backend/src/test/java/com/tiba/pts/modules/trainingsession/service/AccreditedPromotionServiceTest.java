package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccreditedPromotionServiceTest {

  @Mock
  private AccreditedPromotionRepository accreditedPromotionRepository;

  @Mock
  private AccreditedPromotionMapper mapper;

  @Mock
  private TrainingRepository trainingRepository;

  @Mock
  private AcademicYearRepository academicYearRepository;

  @Mock
  private PromotionRepository promotionRepository;

  @InjectMocks
  private AccreditedPromotionService service;

  private Training training;
  private AcademicYear academicYear;
  private AccreditedPromotionRequest request;

  @BeforeEach
  void setUp() {
    training = Training.builder()
        .id(1L)
        .code("BTS-INFO-HOM")
        .trainingType(TrainingType.ACCREDITED)
        .status(TrainingStatus.ACTIVE)
        .build();

    academicYear = AcademicYear.builder()
        .id(10L)
        .label("2025-2026")
        .status(YearStatus.IN_PROGRESS)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .build();

    request = new AccreditedPromotionRequest();
    request.setName("Promotion Informatique Septembre");
    request.setTrainingId(1L);
    request.setAcademicYearId(10L);
    request.setRegistrationOpeningDate(LocalDate.of(2025, 6, 1));
    request.setRegistrationDeadline(LocalDate.of(2025, 8, 31));
    request.setRegistrationFee(new BigDecimal("200.00"));
    request.setTuitionFee(new BigDecimal("1500.00"));
    request.setCapacity(30);
  }

  @Test
  @DisplayName("Should generate P01 code when first promotion for training and academic year")
  void createAccreditedPromotion_shouldGenerateP01Code_whenFirstPromotion() {
    // Given
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));
    when(accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndNameIgnoreCase(1L, 10L, request.getName()))
        .thenReturn(false);
    when(accreditedPromotionRepository.countByTrainingAndAcademicYear(1L, 10L)).thenReturn(0L);
    when(promotionRepository.existsByCodeIgnoreCase("BTS-INFO-HOM-2526-P01")).thenReturn(false);

    AccreditedPromotion promotionToSave = new AccreditedPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    AccreditedPromotion savedPromotion = new AccreditedPromotion();
    savedPromotion.setId(100L);
    savedPromotion.setCode("BTS-INFO-HOM-2526-P01");
    when(accreditedPromotionRepository.save(any(AccreditedPromotion.class))).thenReturn(savedPromotion);

    // When
    Long resultId = service.createAccreditedPromotion(request);

    // Then
    assertThat(resultId).isEqualTo(100L);

    ArgumentCaptor<AccreditedPromotion> captor = ArgumentCaptor.forClass(AccreditedPromotion.class);
    verify(accreditedPromotionRepository).save(captor.capture());
    AccreditedPromotion captured = captor.getValue();

    assertThat(captured.getCode()).isEqualTo("BTS-INFO-HOM-2526-P01");
    assertThat(captured.getTraining()).isEqualTo(training);
    assertThat(captured.getAcademicYear()).isEqualTo(academicYear);
    assertThat(captured.getStartDate()).isEqualTo(academicYear.getStartDate());
    assertThat(captured.getEndDate()).isEqualTo(academicYear.getEndDate());
    assertThat(captured.getStatus()).isEqualTo(PromotionStatus.IN_PROGRESS);
  }

  @Test
  @DisplayName("Should generate P02 code when second promotion (rentrée décalée) for same training and year")
  void createAccreditedPromotion_shouldGenerateP02Code_whenSecondPromotion() {
    // Given
    request.setName("Promotion Informatique Rentrée Décalée Novembre");
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));
    when(accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndNameIgnoreCase(1L, 10L, request.getName()))
        .thenReturn(false);
    when(accreditedPromotionRepository.countByTrainingAndAcademicYear(1L, 10L)).thenReturn(1L);
    when(promotionRepository.existsByCodeIgnoreCase("BTS-INFO-HOM-2526-P02")).thenReturn(false);

    AccreditedPromotion promotionToSave = new AccreditedPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    AccreditedPromotion savedPromotion = new AccreditedPromotion();
    savedPromotion.setId(101L);
    when(accreditedPromotionRepository.save(any(AccreditedPromotion.class))).thenReturn(savedPromotion);

    // When
    Long resultId = service.createAccreditedPromotion(request);

    // Then
    assertThat(resultId).isEqualTo(101L);

    ArgumentCaptor<AccreditedPromotion> captor = ArgumentCaptor.forClass(AccreditedPromotion.class);
    verify(accreditedPromotionRepository).save(captor.capture());
    assertThat(captor.getValue().getCode()).isEqualTo("BTS-INFO-HOM-2526-P02");
  }

  @Test
  @DisplayName("Should resolve collision by incrementing sequence when code already exists in DB")
  void createAccreditedPromotion_shouldResolveCollision_whenCodeAlreadyExists() {
    // Given
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));
    when(accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndNameIgnoreCase(1L, 10L, request.getName()))
        .thenReturn(false);
    when(accreditedPromotionRepository.countByTrainingAndAcademicYear(1L, 10L)).thenReturn(0L);

    // P01 exists, P02 does not
    when(promotionRepository.existsByCodeIgnoreCase("BTS-INFO-HOM-2526-P01")).thenReturn(true);
    when(promotionRepository.existsByCodeIgnoreCase("BTS-INFO-HOM-2526-P02")).thenReturn(false);

    AccreditedPromotion promotionToSave = new AccreditedPromotion();
    when(mapper.toEntity(request)).thenReturn(promotionToSave);

    AccreditedPromotion savedPromotion = new AccreditedPromotion();
    savedPromotion.setId(102L);
    when(accreditedPromotionRepository.save(any(AccreditedPromotion.class))).thenReturn(savedPromotion);

    // When
    Long resultId = service.createAccreditedPromotion(request);

    // Then
    assertThat(resultId).isEqualTo(102L);

    ArgumentCaptor<AccreditedPromotion> captor = ArgumentCaptor.forClass(AccreditedPromotion.class);
    verify(accreditedPromotionRepository).save(captor.capture());
    assertThat(captor.getValue().getCode()).isEqualTo("BTS-INFO-HOM-2526-P02");
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when AcademicYear label is not in YYYY-YYYY format")
  void createAccreditedPromotion_shouldThrowException_whenAcademicYearLabelInvalid() {
    // Given
    academicYear.setLabel("2025/2026");
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));

    // When & Then
    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("ACADEMIC_YEAR_INVALID_LABEL_FORMAT");

    verify(accreditedPromotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw EntityAlreadyExistsException when promotion with same name already exists for same year")
  void createAccreditedPromotion_shouldThrowException_whenNameAlreadyExistsForSameYear() {
    // Given
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));
    when(accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndNameIgnoreCase(1L, 10L, request.getName()))
        .thenReturn(true);

    // When & Then
    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(EntityAlreadyExistsException.class)
        .hasMessage("ACCREDITED_PROMOTION_NAME_ALREADY_EXISTS_FOR_THIS_YEAR");

    verify(accreditedPromotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when AcademicYear is not active")
  void createAccreditedPromotion_shouldThrowException_whenAcademicYearNotActive() {
    // Given
    academicYear.setStatus(YearStatus.COMPLETED);
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));

    // When & Then
    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("ACADEMIC_YEAR_MUST_BE_ACTIVE");

    verify(accreditedPromotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when registrationDeadline is after academicYear startDate")
  void createAccreditedPromotion_shouldThrowException_whenRegistrationDeadlineAfterStartDate() {
    // Given: registrationDeadline = 2025-09-15, but academicYear.startDate = 2025-09-01
    request.setRegistrationDeadline(LocalDate.of(2025, 9, 15));
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));

    // When & Then
    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE");

    verify(accreditedPromotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when Training is not of ACCREDITED type")
  void createAccreditedPromotion_shouldThrowException_whenTrainingNotAccredited() {
    // Given
    training.setTrainingType(TrainingType.CONTINUOUS);
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));

    // When & Then
    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("TRAINING_MUST_BE_ACCREDITED_TYPE");

    verify(accreditedPromotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when Training is not active")
  void createAccreditedPromotion_shouldThrowException_whenTrainingNotActive() {
    // Given
    training.setStatus(TrainingStatus.ARCHIVED);
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(academicYearRepository.findById(10L)).thenReturn(Optional.of(academicYear));

    // When & Then
    assertThatThrownBy(() -> service.createAccreditedPromotion(request))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("TRAINING_MUST_BE_ACTIVE");

    verify(accreditedPromotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException on update when registrationDeadline is after promotion startDate")
  void updateAccreditedPromotion_shouldThrowException_whenRegistrationDeadlineAfterStartDate() {
    // Given
    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(100L);
    promotion.setStartDate(LocalDate.of(2025, 9, 1));
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(0);
    promotion.setRegistrationFee(new BigDecimal("200.00"));
    promotion.setTuitionFee(new BigDecimal("1500.00"));

    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    AccreditedPromotionUpdateRequest updateRequest = new AccreditedPromotionUpdateRequest(
        "Updated Name",
        LocalDate.of(2025, 6, 1),
        LocalDate.of(2025, 9, 5), // after start date (2025-09-01)
        new BigDecimal("200.00"),
        new BigDecimal("1500.00"),
        30
    );

    // When & Then
    assertThatThrownBy(() -> service.updateAccreditedPromotion(100L, updateRequest))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE");

    verify(mapper, never()).updateEntity(any(), any());
  }

  @Test
  @DisplayName("Should be idempotent and do nothing when changing to identical status")
  void changeStatus_shouldBeIdempotent_whenStatusIsIdentical() {
    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(100L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    service.changeStatus(100L, PromotionStatus.PLANNED);

    verify(accreditedPromotionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should update status when transition is valid")
  void changeStatus_shouldUpdateStatus_whenTransitionIsValid() {
    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(100L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    service.changeStatus(100L, PromotionStatus.ENROLLMENT);

    assertThat(promotion.getStatus()).isEqualTo(PromotionStatus.ENROLLMENT);
    verify(accreditedPromotionRepository).save(promotion);
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when transition is invalid")
  void changeStatus_shouldThrowException_whenTransitionIsInvalid() {
    AccreditedPromotion promotion = new AccreditedPromotion();
    promotion.setId(100L);
    promotion.setStatus(PromotionStatus.PLANNED);
    when(accreditedPromotionRepository.findById(100L)).thenReturn(Optional.of(promotion));

    assertThatThrownBy(() -> service.changeStatus(100L, PromotionStatus.CLOSING))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("INVALID_STATUS_TRANSITION");

    verify(accreditedPromotionRepository, never()).save(any());
  }
}
