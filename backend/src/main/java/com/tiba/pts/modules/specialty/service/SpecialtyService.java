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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SpecialtyService {

  private final SpecialtyRepository specialtyRepository;
  private final SpecialtyMapper specialtyMapper;
  private final TrainingRepository trainingRepository;

  /**
   * Creates a new specialty.
   */
  @Transactional
  public Long createSpecialty(SpecialtyRequest request) {
    validateSpecialtyUniqueness(null, request);
    Specialty specialty = specialtyMapper.toEntity(request);
    specialty.setIsActive(true);
    return specialtyRepository.save(specialty).getId();
  }

  /**
   * Updates an existing specialty.
   */
  @Transactional
  public Long updateSpecialty(Long id, SpecialtyRequest request) {
    Specialty specialty =
        specialtyRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SPECIALTY_NOT_FOUND"));

    if (request.code() != null
        && !specialty.getCode().equalsIgnoreCase(request.code().trim())
        && trainingRepository.existsBySpecialtyId(id)) {
      throw new BusinessValidationException("SPECIALTY_CODE_LOCKED_TRAININGS_EXIST");
    }

    validateSpecialtyUniqueness(id, request);
    specialtyMapper.updateEntityFromRequest(request, specialty);

    return specialtyRepository.save(specialty).getId();
  }

  /**
   * Retrieves a specialty by its ID.
   */
  @Transactional(readOnly = true)
  public SpecialtyResponse getById(Long id) {
    return specialtyRepository
        .findById(id)
        .map(specialtyMapper::toResponse)
        .orElseThrow(() -> new ResourceNotFoundException("SPECIALTY_NOT_FOUND"));
  }

  /**
   * Retrieves all specialties.
   */
  @Transactional(readOnly = true)
  public List<SpecialtyResponse> getAll() {
    return specialtyMapper.toResponseList(specialtyRepository.findAll());
  }

  /**
   * Updates the active status of a specialty.
   */
  @Transactional
  public Long updateStatus(Long id, boolean isActive) {
    Specialty existingSpecialty =
        specialtyRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SPECIALTY_NOT_FOUND"));

    existingSpecialty.setIsActive(isActive);
    return specialtyRepository.save(existingSpecialty).getId();
  }

  /**
   * Retrieves all active specialties.
   */
  @Transactional(readOnly = true)
  public List<SpecialtyResponse> getAllActive() {
    return specialtyMapper.toResponseList(specialtyRepository.findByIsActiveTrue());
  }

  /**
   * Validates uniqueness of specialty code and label.
   */
  private void validateSpecialtyUniqueness(Long specialtyId, SpecialtyRequest request) {
    boolean labelExists =
        (specialtyId == null)
            ? specialtyRepository.existsByLabelIgnoreCase(request.label())
            : specialtyRepository.existsByLabelIgnoreCaseAndIdNot(request.label(), specialtyId);

    if (labelExists) {
      throw new EntityAlreadyExistsException("SPECIALTY_LABEL_ALREADY_EXISTS");
    }

    boolean codeExists =
        (specialtyId == null)
            ? specialtyRepository.existsByCodeIgnoreCase(request.code())
            : specialtyRepository.existsByCodeIgnoreCaseAndIdNot(request.code(), specialtyId);

    if (codeExists) {
      throw new EntityAlreadyExistsException("SPECIALTY_CODE_ALREADY_EXISTS");
    }
  }
}
