package com.tiba.pts.modules.specialty.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.entity.Specialty;
import com.tiba.pts.modules.specialty.dto.request.SpecialtyRequest;
import com.tiba.pts.modules.specialty.dto.response.SpecialtyResponse;
import com.tiba.pts.modules.specialty.mapper.SpecialtyMapper;
import com.tiba.pts.modules.specialty.repository.SpecialtyRepository;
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
class SpecialtyServiceTest {

  @Mock private SpecialtyRepository specialtyRepository;

  @Mock private SpecialtyMapper specialtyMapper;

  @Mock private TrainingRepository trainingRepository;

  @InjectMocks private SpecialtyService specialtyService;

  @Test
  @DisplayName("createSpecialty: Success when code and label are unique (case-insensitive)")
  void createSpecialty_success() {
    SpecialtyRequest request = new SpecialtyRequest("INFO", "Informatique");
    Specialty entity = Specialty.builder().id(1L).code("INFO").label("Informatique").isActive(true).build();

    when(specialtyRepository.existsByLabelIgnoreCase("Informatique")).thenReturn(false);
    when(specialtyRepository.existsByCodeIgnoreCase("INFO")).thenReturn(false);
    when(specialtyMapper.toEntity(request)).thenReturn(entity);
    when(specialtyRepository.save(entity)).thenReturn(entity);

    Long createdId = specialtyService.createSpecialty(request);

    assertEquals(1L, createdId);
    verify(specialtyRepository).existsByLabelIgnoreCase("Informatique");
    verify(specialtyRepository).existsByCodeIgnoreCase("INFO");
    verify(specialtyRepository).save(entity);
  }

  @Test
  @DisplayName("createSpecialty: Throws exception when code already exists case-insensitively")
  void createSpecialty_codeAlreadyExists_throwsException() {
    SpecialtyRequest request = new SpecialtyRequest("info", "Informatique");
    when(specialtyRepository.existsByLabelIgnoreCase("Informatique")).thenReturn(false);
    when(specialtyRepository.existsByCodeIgnoreCase("INFO")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> specialtyService.createSpecialty(request));
    assertEquals("SPECIALTY_CODE_ALREADY_EXISTS", ex.getMessage());
    verify(specialtyRepository, never()).save(any());
  }

  @Test
  @DisplayName("createSpecialty: Throws exception when label already exists case-insensitively")
  void createSpecialty_labelAlreadyExists_throwsException() {
    SpecialtyRequest request = new SpecialtyRequest("GEST", "Gestion");
    when(specialtyRepository.existsByLabelIgnoreCase("Gestion")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> specialtyService.createSpecialty(request));
    assertEquals("SPECIALTY_LABEL_ALREADY_EXISTS", ex.getMessage());
    verify(specialtyRepository, never()).save(any());
  }

  @Test
  @DisplayName("updateSpecialty: Successfully updates when code changed and no trainings exist")
  void updateSpecialty_codeChanged_noTrainingsExist_success() {
    Long specialtyId = 1L;
    SpecialtyRequest request = new SpecialtyRequest("DEV", "Developpement");
    Specialty existing = Specialty.builder().id(specialtyId).code("INFO").label("Informatique").build();

    when(specialtyRepository.findById(specialtyId)).thenReturn(Optional.of(existing));
    when(trainingRepository.existsBySpecialtyId(specialtyId)).thenReturn(false);
    when(specialtyRepository.existsByLabelIgnoreCaseAndIdNot("Developpement", specialtyId)).thenReturn(false);
    when(specialtyRepository.existsByCodeIgnoreCaseAndIdNot("DEV", specialtyId)).thenReturn(false);
    when(specialtyRepository.save(existing)).thenReturn(existing);

    Long updatedId = specialtyService.updateSpecialty(specialtyId, request);

    assertEquals(specialtyId, updatedId);
    verify(specialtyMapper).updateEntityFromRequest(request, existing);
    verify(specialtyRepository).save(existing);
  }

  @Test
  @DisplayName("updateSpecialty: Successfully updates label when code is unchanged even if trainings exist")
  void updateSpecialty_codeUnchanged_trainingsExist_success() {
    Long specialtyId = 1L;
    SpecialtyRequest request = new SpecialtyRequest("INFO", "Nouveau Libelle");
    Specialty existing = Specialty.builder().id(specialtyId).code("INFO").label("Ancien Libelle").build();

    when(specialtyRepository.findById(specialtyId)).thenReturn(Optional.of(existing));
    when(specialtyRepository.existsByLabelIgnoreCaseAndIdNot("Nouveau Libelle", specialtyId)).thenReturn(false);
    when(specialtyRepository.existsByCodeIgnoreCaseAndIdNot("INFO", specialtyId)).thenReturn(false);
    when(specialtyRepository.save(existing)).thenReturn(existing);

    Long updatedId = specialtyService.updateSpecialty(specialtyId, request);

    assertEquals(specialtyId, updatedId);
    verify(trainingRepository, never()).existsBySpecialtyId(any());
    verify(specialtyMapper).updateEntityFromRequest(request, existing);
    verify(specialtyRepository).save(existing);
  }

  @Test
  @DisplayName("updateSpecialty: Throws exception when attempting to modify code while trainings exist")
  void updateSpecialty_codeChanged_trainingsExist_throwsException() {
    Long specialtyId = 1L;
    SpecialtyRequest request = new SpecialtyRequest("DEV", "Developpement");
    Specialty existing = Specialty.builder().id(specialtyId).code("INFO").label("Informatique").build();

    when(specialtyRepository.findById(specialtyId)).thenReturn(Optional.of(existing));
    when(trainingRepository.existsBySpecialtyId(specialtyId)).thenReturn(true);

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class, () -> specialtyService.updateSpecialty(specialtyId, request));
    assertEquals("SPECIALTY_CODE_LOCKED_TRAININGS_EXIST", ex.getMessage());
    verify(specialtyRepository, never()).save(any());
  }

  @Test
  @DisplayName("updateSpecialty: Throws ResourceNotFoundException when specialty not found")
  void updateSpecialty_notFound_throwsException() {
    when(specialtyRepository.findById(99L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(
            ResourceNotFoundException.class,
            () -> specialtyService.updateSpecialty(99L, new SpecialtyRequest("INFO", "Informatique")));
    assertEquals("SPECIALTY_NOT_FOUND", ex.getMessage());
  }

  @Test
  @DisplayName("updateStatus: Successfully toggle status")
  void updateStatus_success() {
    Specialty existing = Specialty.builder().id(1L).code("INFO").label("Informatique").isActive(true).build();
    when(specialtyRepository.findById(1L)).thenReturn(Optional.of(existing));
    when(specialtyRepository.save(existing)).thenReturn(existing);

    Long result = specialtyService.updateStatus(1L, false);

    assertEquals(1L, result);
    assertFalse(existing.getIsActive());
  }

  @Test
  @DisplayName("getAll: Returns all specialties mapped via specialtyMapper")
  void getAll_returnsList() {
    Specialty specialty = Specialty.builder().id(1L).code("INFO").isActive(true).build();
    SpecialtyResponse resp =
        SpecialtyResponse.builder()
            .id(1L)
            .label("Informatique")
            .code("INFO")
            .isActive(true)
            .build();

    when(specialtyRepository.findAll()).thenReturn(List.of(specialty));
    when(specialtyMapper.toResponseList(List.of(specialty))).thenReturn(List.of(resp));

    List<SpecialtyResponse> list = specialtyService.getAll();

    assertEquals(1, list.size());
    assertEquals("INFO", list.get(0).getCode());
    verify(specialtyMapper).toResponseList(List.of(specialty));
  }

  @Test
  @DisplayName("getAllActive: Returns only active specialties")
  void getAllActive_returnsList() {
    Specialty active = Specialty.builder().id(1L).code("INFO").isActive(true).build();
    SpecialtyResponse resp =
        SpecialtyResponse.builder()
            .id(1L)
            .label("Informatique")
            .code("INFO")
            .isActive(true)
            .build();

    when(specialtyRepository.findByIsActiveTrue()).thenReturn(List.of(active));
    when(specialtyMapper.toResponseList(List.of(active))).thenReturn(List.of(resp));

    List<SpecialtyResponse> list = specialtyService.getAllActive();

    assertEquals(1, list.size());
    assertEquals("INFO", list.get(0).getCode());
    verify(specialtyMapper).toResponseList(List.of(active));
  }
}
