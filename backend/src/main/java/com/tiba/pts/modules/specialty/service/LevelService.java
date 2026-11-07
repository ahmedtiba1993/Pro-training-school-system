package com.tiba.pts.modules.specialty.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import com.tiba.pts.modules.specialty.dto.request.LevelRequest;
import com.tiba.pts.modules.specialty.dto.response.LevelResponse;
import com.tiba.pts.modules.specialty.mapper.LevelMapper;
import com.tiba.pts.modules.specialty.repository.LevelRepository;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LevelService {

  private final LevelRepository levelRepository;
  private final LevelMapper levelMapper;
  private final TrainingRepository trainingRepository;

  /**
   * Creates a new educational level.
   */
  @Transactional
  public Long create(LevelRequest request) {
    validateLevelUniqueness(request, null);
    Level levelEntity = levelMapper.toEntity(request);
    return levelRepository.save(levelEntity).getId();
  }

  /**
   * Retrieves all educational levels.
   */
  @Transactional(readOnly = true)
  public List<LevelResponse> getAll() {
    return levelRepository.findAll().stream().map(levelMapper::toResponse).toList();
  }

  /**
   * Retrieves an educational level by its ID.
   */
  @Transactional(readOnly = true)
  public LevelResponse getById(Long id) {
    return levelRepository
        .findById(id)
        .map(levelMapper::toResponse)
        .orElseThrow(() -> new ResourceNotFoundException("SPECIALTY_LEVEL_NOT_FOUND"));
  }

  /**
   * Updates an existing educational level.
   */
  @Transactional
  public Long update(Long id, LevelRequest request) {
    Level existingLevel =
        levelRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SPECIALTY_LEVEL_NOT_FOUND"));

    if (request.code() != null
        && !existingLevel.getCode().equalsIgnoreCase(request.code().trim())
        && trainingRepository.existsByLevelId(id)) {
      throw new BusinessValidationException("SPECIALTY_LEVEL_CODE_LOCKED_TRAININGS_EXIST");
    }

    validateLevelUniqueness(request, id);

    levelMapper.updateEntityFromRequest(request, existingLevel);
    return levelRepository.save(existingLevel).getId();
  }

  /**
   * Updates the active status of an educational level.
   */
  @Transactional
  public Long updateStatus(Long id, boolean isActive) {
    Level existingLevel =
        levelRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SPECIALTY_LEVEL_NOT_FOUND"));

    existingLevel.setIsActive(isActive);
    return levelRepository.save(existingLevel).getId();
  }

  /**
   * Retrieves all active educational levels.
   */
  @Transactional(readOnly = true)
  public List<LevelResponse> getAllActive() {
    return levelRepository.findByIsActiveTrue().stream().map(levelMapper::toResponse).toList();
  }

  /**
   * Validates uniqueness of level code and label.
   */
  private void validateLevelUniqueness(LevelRequest request, Long id) {
    boolean codeExists =
        (id == null)
            ? levelRepository.existsByCodeIgnoreCase(request.code())
            : levelRepository.existsByCodeIgnoreCaseAndIdNot(request.code(), id);

    if (codeExists) {
      throw new EntityAlreadyExistsException("SPECIALTY_LEVEL_CODE_ALREADY_EXISTS");
    }

    boolean labelExists =
        (id == null)
            ? levelRepository.existsByLabelIgnoreCase(request.label())
            : levelRepository.existsByLabelIgnoreCaseAndIdNot(request.label(), id);

    if (labelExists) {
      throw new EntityAlreadyExistsException("SPECIALTY_LEVEL_LABEL_ALREADY_EXISTS");
    }
  }
}
