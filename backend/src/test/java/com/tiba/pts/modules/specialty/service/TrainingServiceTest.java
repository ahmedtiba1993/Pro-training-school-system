package com.tiba.pts.modules.specialty.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import com.tiba.pts.modules.specialty.domain.entity.Specialty;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.core.domain.enums.DurationUnit;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.dto.request.TrainingRequest;
import com.tiba.pts.modules.specialty.dto.response.TrainingTypeCountResponse;
import com.tiba.pts.modules.specialty.mapper.TrainingMapper;
import com.tiba.pts.modules.specialty.repository.LevelRepository;
import com.tiba.pts.modules.specialty.repository.SpecialtyRepository;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.specialty.repository.projection.TrainingTypeCountProjection;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrainingServiceTest {

  @Mock
  private TrainingRepository trainingRepository;

  @Mock
  private TrainingMapper trainingMapper;

  @Mock
  private LevelRepository levelRepository;

  @Mock
  private SpecialtyRepository specialtyRepository;

  @Mock
  private PromotionRepository promotionRepository;

  @InjectMocks
  private TrainingService trainingService;

  @Test
  @DisplayName("generateTechnicalCode: Format CONTINUOUS type code correctly")
  void generateTechnicalCode_continuous_formatSuccess() {
    String code = trainingService.generateTechnicalCode("btp", "elec", TrainingType.CONTINUOUS);
    assertEquals("BTP-ELEC-CON", code);
  }

  @Test
  @DisplayName("generateTechnicalCode: Format ACCREDITED type code correctly")
  void generateTechnicalCode_accredited_formatSuccess() {
    String code = trainingService.generateTechnicalCode("bts", "info", TrainingType.ACCREDITED);
    assertEquals("BTS-INFO-HOM", code);
  }

  @Test
  @DisplayName("generateTechnicalCode: Format ACCELERATED type code correctly")
  void generateTechnicalCode_accelerated_formatSuccess() {
    String code = trainingService.generateTechnicalCode("cap", "soud", TrainingType.ACCELERATED);
    assertEquals("CAP-SOUD-ACC", code);
  }

  @Test
  @DisplayName("generateTechnicalCode: Should trim and uppercase codes with spaces and mixed case")
  void generateTechnicalCode_withSpacesAndMixedCase_shouldTrimAndUpperCase() {
    String code = trainingService.generateTechnicalCode("  btp  ", " dev-web ", TrainingType.CONTINUOUS);
    assertEquals("BTP-DEV-WEB-CON", code);
  }

  @Test
  @DisplayName("generateTechnicalCode: Null parameters should throw BusinessValidationException")
  void generateTechnicalCode_nullParameters_throwsException() {
    assertThrows(
        BusinessValidationException.class,
        () -> trainingService.generateTechnicalCode(null, "info", TrainingType.ACCREDITED));
    assertThrows(
        BusinessValidationException.class,
        () -> trainingService.generateTechnicalCode("bts", null, TrainingType.ACCREDITED));
    assertThrows(
        BusinessValidationException.class,
        () -> trainingService.generateTechnicalCode("bts", "info", null));
  }

  @Test
  @DisplayName("createTraining: Should generate and set formatted technical code on entity")
  void createTraining_shouldGenerateAndSetTechnicalCode() {
    // Given
    TrainingRequest request =
        new TrainingRequest(
            "Description formation",
            TrainingType.ACCREDITED,
            2,
            DurationUnit.YEARS,
            1L,
            2L);

    Level level = Level.builder().id(1L).code("bts").isActive(true).build();
    Specialty specialty = Specialty.builder().id(2L).code("info").build();
    Training training = Training.builder().build();

    when(levelRepository.findById(1L)).thenReturn(Optional.of(level));
    when(specialtyRepository.findById(2L)).thenReturn(Optional.of(specialty));
    when(trainingRepository.existsByLevelIdAndSpecialtyIdAndTrainingType(
            1L, 2L, TrainingType.ACCREDITED))
        .thenReturn(false);
    when(trainingMapper.toEntity(request)).thenReturn(training);
    when(trainingRepository.save(any(Training.class)))
        .thenAnswer(
            invocation -> {
              Training saved = invocation.getArgument(0);
              saved.setId(100L);
              return saved;
            });

    // When
    Long resultId = trainingService.createTraining(request);

    // Then
    assertEquals(100L, resultId);
    ArgumentCaptor<Training> captor = ArgumentCaptor.forClass(Training.class);
    verify(trainingRepository).save(captor.capture());

    Training savedTraining = captor.getValue();
    assertEquals("BTS-INFO-HOM", savedTraining.getCode());
    assertEquals(TrainingStatus.DRAFT, savedTraining.getStatus());
    assertEquals(level, savedTraining.getLevel());
    assertEquals(specialty, savedTraining.getSpecialty());
  }

  @Test
  @DisplayName("createTraining: Inactive specialty should throw BusinessValidationException")
  void createTraining_inactiveSpecialty_throwsBusinessValidationException() {
    // Given
    TrainingRequest request =
        new TrainingRequest(
            "Description formation",
            TrainingType.ACCREDITED,
            2,
            DurationUnit.YEARS,
            1L,
            2L);

    Level activeLevel = Level.builder().id(1L).code("bts").isActive(true).build();
    Specialty inactiveSpecialty =
        Specialty.builder().id(2L).code("info").isActive(false).build();

    when(levelRepository.findById(1L)).thenReturn(Optional.of(activeLevel));
    when(specialtyRepository.findById(2L)).thenReturn(Optional.of(inactiveSpecialty));

    // When & Then
    BusinessValidationException exception =
        assertThrows(
            BusinessValidationException.class,
            () -> trainingService.createTraining(request));

    assertEquals("SPECIALTY_NOT_ACTIVE", exception.getMessage());
    verify(trainingRepository, never()).save(any(Training.class));
  }

  @Test
  @DisplayName("updateTraining: Inactive specialty on DRAFT training should throw BusinessValidationException")
  void updateTraining_draftStatus_inactiveSpecialty_throwsBusinessValidationException() {
    // Given
    Long trainingId = 10L;
    TrainingRequest request =
        new TrainingRequest(
            "Nouvelle description",
            TrainingType.ACCREDITED,
            2,
            DurationUnit.YEARS,
            1L,
            2L);

    Training existingTraining =
        Training.builder()
            .id(trainingId)
            .status(TrainingStatus.DRAFT)
            .trainingType(TrainingType.ACCREDITED)
            .build();

    Level activeLevel = Level.builder().id(1L).code("bts").isActive(true).build();
    Specialty inactiveSpecialty =
        Specialty.builder().id(2L).code("info").isActive(false).build();

    when(trainingRepository.findById(trainingId)).thenReturn(Optional.of(existingTraining));
    when(promotionRepository.existsByTrainingId(trainingId)).thenReturn(false);
    when(levelRepository.findById(1L)).thenReturn(Optional.of(activeLevel));
    when(specialtyRepository.findById(2L)).thenReturn(Optional.of(inactiveSpecialty));

    // When & Then
    BusinessValidationException exception =
        assertThrows(
            BusinessValidationException.class,
            () -> trainingService.updateTraining(trainingId, request));

    assertEquals("SPECIALTY_NOT_ACTIVE", exception.getMessage());
    verify(trainingRepository, never()).save(any(Training.class));
  }

  @Test
  @DisplayName("activateTraining: Archived training cannot be activated")
  void activateTraining_archivedTraining_throwsException() {
    // Given
    Training archivedTraining = Training.builder().id(1L).status(TrainingStatus.ARCHIVED).build();
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(archivedTraining));

    // When & Then
    BusinessValidationException exception =
        assertThrows(
            BusinessValidationException.class,
            () -> trainingService.activateTraining(1L));

    assertEquals("SPECIALTY_TRAINING_ARCHIVED_CANNOT_BE_ACTIVATED", exception.getMessage());
    verify(trainingRepository, never()).save(any(Training.class));
  }

  @Test
  @DisplayName("activateTraining: Inactive level should throw BusinessValidationException")
  void activateTraining_inactiveLevel_throwsException() {
    // Given
    Level inactiveLevel = Level.builder().id(10L).isActive(false).build();
    Specialty activeSpecialty = Specialty.builder().id(20L).isActive(true).build();
    Training training =
        Training.builder()
            .id(1L)
            .status(TrainingStatus.DRAFT)
            .level(inactiveLevel)
            .specialty(activeSpecialty)
            .build();

    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));

    // When & Then
    BusinessValidationException exception =
        assertThrows(
            BusinessValidationException.class,
            () -> trainingService.activateTraining(1L));

    assertEquals("SPECIALTY_LEVEL_NOT_ACTIVE", exception.getMessage());
    verify(trainingRepository, never()).save(any(Training.class));
  }

  @Test
  @DisplayName("activateTraining: Inactive specialty should throw BusinessValidationException")
  void activateTraining_inactiveSpecialty_throwsException() {
    // Given
    Level activeLevel = Level.builder().id(10L).isActive(true).build();
    Specialty inactiveSpecialty = Specialty.builder().id(20L).isActive(false).build();
    Training training =
        Training.builder()
            .id(1L)
            .status(TrainingStatus.DRAFT)
            .level(activeLevel)
            .specialty(inactiveSpecialty)
            .build();

    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));

    // When & Then
    BusinessValidationException exception =
        assertThrows(
            BusinessValidationException.class,
            () -> trainingService.activateTraining(1L));

    assertEquals("SPECIALTY_NOT_ACTIVE", exception.getMessage());
    verify(trainingRepository, never()).save(any(Training.class));
  }

  @Test
  @DisplayName("activateTraining: Already ACTIVE returns id without saving")
  void activateTraining_alreadyActive_returnsId() {
    // Given
    Training activeTraining = Training.builder().id(1L).status(TrainingStatus.ACTIVE).build();
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(activeTraining));

    // When
    Long id = trainingService.activateTraining(1L);

    // Then
    assertEquals(1L, id);
    verify(trainingRepository, never()).save(any(Training.class));
  }

  @Test
  @DisplayName("activateTraining: Success from DRAFT with active level and specialty")
  void activateTraining_success() {
    // Given
    Level activeLevel = Level.builder().id(10L).isActive(true).build();
    Specialty activeSpecialty = Specialty.builder().id(20L).isActive(true).build();
    Training training =
        Training.builder()
            .id(1L)
            .status(TrainingStatus.DRAFT)
            .level(activeLevel)
            .specialty(activeSpecialty)
            .build();

    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(trainingRepository.save(any(Training.class))).thenAnswer(inv -> inv.getArgument(0));

    // When
    Long id = trainingService.activateTraining(1L);

    // Then
    assertEquals(1L, id);
    assertEquals(TrainingStatus.ACTIVE, training.getStatus());
    verify(trainingRepository).save(training);
  }

  @Test
  @DisplayName("suspendTraining: Success from ACTIVE status")
  void suspendTraining_fromActive_success() {
    // Given
    Training training = Training.builder().id(1L).status(TrainingStatus.ACTIVE).build();
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(trainingRepository.save(any(Training.class))).thenAnswer(inv -> inv.getArgument(0));

    // When
    Long id = trainingService.suspendTraining(1L);

    // Then
    assertEquals(1L, id);
    assertEquals(TrainingStatus.SUSPENDED, training.getStatus());
    verify(trainingRepository).save(training);
  }

  @Test
  @DisplayName("suspendTraining: In DRAFT throws BusinessValidationException")
  void suspendTraining_fromDraft_throwsException() {
    // Given
    Training training = Training.builder().id(1L).status(TrainingStatus.DRAFT).build();
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));

    // When & Then
    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> trainingService.suspendTraining(1L));

    assertEquals("SPECIALTY_TRAINING_DRAFT_CANNOT_BE_SUSPENDED", exception.getMessage());
    verify(trainingRepository, never()).save(any(Training.class));
  }

  @Test
  @DisplayName("suspendTraining: In ARCHIVED throws BusinessValidationException")
  void suspendTraining_fromArchived_throwsException() {
    // Given
    Training training = Training.builder().id(1L).status(TrainingStatus.ARCHIVED).build();
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));

    // When & Then
    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> trainingService.suspendTraining(1L));

    assertEquals("SPECIALTY_TRAINING_ARCHIVED_CANNOT_BE_MODIFIED", exception.getMessage());
    verify(trainingRepository, never()).save(any(Training.class));
  }

  @Test
  @DisplayName("archiveTraining: Success from ACTIVE status")
  void archiveTraining_fromActive_success() {
    // Given
    Training training = Training.builder().id(1L).status(TrainingStatus.ACTIVE).build();
    when(trainingRepository.findById(1L)).thenReturn(Optional.of(training));
    when(trainingRepository.save(any(Training.class))).thenAnswer(inv -> inv.getArgument(0));

    // When
    Long id = trainingService.archiveTraining(1L);

    // Then
    assertEquals(1L, id);
    assertEquals(TrainingStatus.ARCHIVED, training.getStatus());
    verify(trainingRepository).save(training);
  }

  @Test
  @DisplayName("updateTraining: Success on DRAFT training calls mapper and updates fields")
  void updateTraining_draftStatus_success() {
    // Given
    Long trainingId = 10L;
    TrainingRequest request =
        new TrainingRequest(
            "Updated description",
            TrainingType.ACCREDITED,
            2,
            DurationUnit.YEARS,
            1L,
            2L);

    Training existingTraining =
        Training.builder()
            .id(trainingId)
            .status(TrainingStatus.DRAFT)
            .trainingType(TrainingType.ACCREDITED)
            .build();

    Level activeLevel = Level.builder().id(1L).code("bts").isActive(true).build();
    Specialty activeSpecialty = Specialty.builder().id(2L).code("info").isActive(true).build();

    when(trainingRepository.findById(trainingId)).thenReturn(Optional.of(existingTraining));
    when(promotionRepository.existsByTrainingId(trainingId)).thenReturn(false);
    when(levelRepository.findById(1L)).thenReturn(Optional.of(activeLevel));
    when(specialtyRepository.findById(2L)).thenReturn(Optional.of(activeSpecialty));
    when(trainingRepository.existsByLevelIdAndSpecialtyIdAndTrainingTypeAndIdNot(
            1L, 2L, TrainingType.ACCREDITED, trainingId))
        .thenReturn(false);
    when(trainingRepository.save(existingTraining)).thenReturn(existingTraining);

    // When
    Long updatedId = trainingService.updateTraining(trainingId, request);

    // Then
    assertEquals(trainingId, updatedId);
    verify(trainingMapper).updateEntityFromRequest(request, existingTraining);
    assertEquals(activeLevel, existingTraining.getLevel());
    assertEquals(activeSpecialty, existingTraining.getSpecialty());
    assertEquals("BTS-INFO-HOM", existingTraining.getCode());
    verify(trainingRepository).save(existingTraining);
  }

  @Test
  @DisplayName("getActiveTrainingStats: Returns stats mapped via trainingMapper")
  void getActiveTrainingStats_success() {
    // Given
    TrainingTypeCountProjection projection = mock(TrainingTypeCountProjection.class);
    List<TrainingTypeCountProjection> projections = List.of(projection);
    List<TrainingTypeCountResponse> expectedResponses =
        List.of(new TrainingTypeCountResponse(TrainingType.ACCREDITED, 5L));

    when(trainingRepository.countTrainingsByTypeAndStatus(TrainingStatus.ACTIVE))
        .thenReturn(projections);
    when(trainingMapper.toTrainingTypeCountResponseList(projections))
        .thenReturn(expectedResponses);

    // When
    List<TrainingTypeCountResponse> result = trainingService.getActiveTrainingStats();

    // Then
    assertEquals(expectedResponses, result);
    verify(trainingMapper).toTrainingTypeCountResponseList(projections);
  }
}
