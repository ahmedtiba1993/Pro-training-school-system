package com.tiba.pts.modules.specialty.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import com.tiba.pts.modules.specialty.domain.enums.AccessLevel;
import com.tiba.pts.modules.specialty.dto.request.LevelRequest;
import com.tiba.pts.modules.specialty.dto.response.LevelResponse;
import com.tiba.pts.modules.specialty.mapper.LevelMapper;
import com.tiba.pts.modules.specialty.repository.LevelRepository;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LevelServiceTest {

  @Mock private LevelRepository levelRepository;

  @Mock private LevelMapper levelMapper;

  @Mock private TrainingRepository trainingRepository;

  @InjectMocks private LevelService levelService;

  @Test
  @DisplayName("create: Success when code and label are unique (case-insensitive)")
  void create_success() {
    LevelRequest request = new LevelRequest("BTS", "Brevet Technicien Superieur", AccessLevel.BACCALAUREATE);
    Level entity = Level.builder().id(1L).code("BTS").label("Brevet Technicien Superieur").accessLevel(AccessLevel.BACCALAUREATE).build();

    when(levelRepository.existsByCodeIgnoreCase("BTS")).thenReturn(false);
    when(levelRepository.existsByLabelIgnoreCase("Brevet Technicien Superieur")).thenReturn(false);
    when(levelMapper.toEntity(request)).thenReturn(entity);
    when(levelRepository.save(entity)).thenReturn(entity);

    Long createdId = levelService.create(request);

    assertEquals(1L, createdId);
    verify(levelRepository).existsByCodeIgnoreCase("BTS");
    verify(levelRepository).existsByLabelIgnoreCase("Brevet Technicien Superieur");
    verify(levelRepository).save(entity);
  }

  @Test
  @DisplayName("create: Throws exception when code already exists case-insensitively")
  void create_codeAlreadyExists_throwsException() {
    LevelRequest request = new LevelRequest("bts", "Brevet Technicien", AccessLevel.NONE);
    when(levelRepository.existsByCodeIgnoreCase("BTS")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> levelService.create(request));
    assertEquals("SPECIALTY_LEVEL_CODE_ALREADY_EXISTS", ex.getMessage());
    verify(levelRepository, never()).save(any());
  }

  @Test
  @DisplayName("create: Throws exception when label already exists case-insensitively")
  void create_labelAlreadyExists_throwsException() {
    LevelRequest request = new LevelRequest("BTP", "Brevet Technicien", AccessLevel.NONE);
    when(levelRepository.existsByCodeIgnoreCase("BTP")).thenReturn(false);
    when(levelRepository.existsByLabelIgnoreCase("Brevet Technicien")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> levelService.create(request));
    assertEquals("SPECIALTY_LEVEL_LABEL_ALREADY_EXISTS", ex.getMessage());
    verify(levelRepository, never()).save(any());
  }

  @Test
  @DisplayName("update: Successfully updates when code changed and no trainings exist")
  void update_codeChanged_noTrainingsExist_success() {
    Long levelId = 1L;
    LevelRequest request = new LevelRequest("BTS_NEW", "Brevet Modifie", AccessLevel.BACCALAUREATE);
    Level existing = Level.builder().id(levelId).code("BTS_OLD").label("Brevet Ancien").build();

    when(levelRepository.findById(levelId)).thenReturn(Optional.of(existing));
    when(trainingRepository.existsByLevelId(levelId)).thenReturn(false);
    when(levelRepository.existsByCodeIgnoreCaseAndIdNot("BTS_NEW", levelId)).thenReturn(false);
    when(levelRepository.existsByLabelIgnoreCaseAndIdNot("Brevet Modifie", levelId)).thenReturn(false);
    when(levelRepository.save(existing)).thenReturn(existing);

    Long updatedId = levelService.update(levelId, request);

    assertEquals(levelId, updatedId);
    verify(levelMapper).updateEntityFromRequest(request, existing);
    verify(levelRepository).save(existing);
  }

  @Test
  @DisplayName("update: Successfully updates label when code is unchanged even if trainings exist")
  void update_codeUnchanged_trainingsExist_success() {
    Long levelId = 1L;
    LevelRequest request = new LevelRequest("BTS", "Nouveau Libelle", AccessLevel.BACCALAUREATE);
    Level existing = Level.builder().id(levelId).code("BTS").label("Ancien Libelle").build();

    when(levelRepository.findById(levelId)).thenReturn(Optional.of(existing));
    when(levelRepository.existsByCodeIgnoreCaseAndIdNot("BTS", levelId)).thenReturn(false);
    when(levelRepository.existsByLabelIgnoreCaseAndIdNot("Nouveau Libelle", levelId)).thenReturn(false);
    when(levelRepository.save(existing)).thenReturn(existing);

    Long updatedId = levelService.update(levelId, request);

    assertEquals(levelId, updatedId);
    verify(trainingRepository, never()).existsByLevelId(any());
    verify(levelMapper).updateEntityFromRequest(request, existing);
    verify(levelRepository).save(existing);
  }

  @Test
  @DisplayName("update: Throws exception when attempting to modify code while trainings exist")
  void update_codeChanged_trainingsExist_throwsException() {
    Long levelId = 1L;
    LevelRequest request = new LevelRequest("BTS_NEW", "Nouveau Libelle", AccessLevel.BACCALAUREATE);
    Level existing = Level.builder().id(levelId).code("BTS").label("Ancien Libelle").build();

    when(levelRepository.findById(levelId)).thenReturn(Optional.of(existing));
    when(trainingRepository.existsByLevelId(levelId)).thenReturn(true);

    BusinessValidationException ex =
        assertThrows(BusinessValidationException.class, () -> levelService.update(levelId, request));
    assertEquals("SPECIALTY_LEVEL_CODE_LOCKED_TRAININGS_EXIST", ex.getMessage());
    verify(levelRepository, never()).save(any());
  }

  @Test
  @DisplayName("update: Throws ResourceNotFoundException when level not found")
  void update_notFound_throwsException() {
    when(levelRepository.findById(99L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(
            ResourceNotFoundException.class,
            () ->
                levelService.update(
                    99L, new LevelRequest("BTS", "Libelle", AccessLevel.BACCALAUREATE)));
    assertEquals("SPECIALTY_LEVEL_NOT_FOUND", ex.getMessage());
  }

  @Test
  @DisplayName("updateStatus: Successfully toggle status")
  void updateStatus_success() {
    Level existing = Level.builder().id(1L).code("BTS").label("Libelle").isActive(true).build();
    when(levelRepository.findById(1L)).thenReturn(Optional.of(existing));
    when(levelRepository.save(existing)).thenReturn(existing);

    Long result = levelService.updateStatus(1L, false);

    assertEquals(1L, result);
    assertFalse(existing.getIsActive());
  }

  @Test
  @DisplayName("getAllActive: Returns only active levels")
  void getAllActive_returnsList() {
    Level active = Level.builder().id(1L).code("BTS").isActive(true).build();
    LevelResponse resp =
        LevelResponse.builder()
            .id(1L)
            .code("BTS")
            .label("Brevet")
            .isActive(true)
            .accessLevel(AccessLevel.BACCALAUREATE)
            .build();

    when(levelRepository.findByIsActiveTrue()).thenReturn(List.of(active));
    when(levelMapper.toResponse(active)).thenReturn(resp);

    List<LevelResponse> list = levelService.getAllActive();

    assertEquals(1, list.size());
    assertEquals("BTS", list.get(0).getCode());
  }
}
