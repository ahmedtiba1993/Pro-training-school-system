package com.tiba.pts.modules.profiles.service;

import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.profiles.domain.entity.RefTeacherSpecialty;
import com.tiba.pts.modules.profiles.domain.entity.Teacher;
import com.tiba.pts.modules.profiles.domain.enums.TeacherStatus;
import com.tiba.pts.modules.profiles.dto.request.RefTeacherSpecialtyRequest;
import com.tiba.pts.modules.profiles.dto.request.UpdateSpecialtyRequest;
import com.tiba.pts.modules.profiles.dto.response.RefTeacherSpecialtyResponse;
import com.tiba.pts.modules.profiles.dto.response.RefTeacherSpecialtySimpleResponse;
import com.tiba.pts.modules.profiles.dto.response.TeacherSimpleResponse;
import com.tiba.pts.modules.profiles.mapper.RefTeacherSpecialtyMapper;
import com.tiba.pts.modules.profiles.mapper.TeacherMapper;
import com.tiba.pts.modules.profiles.repository.RefTeacherSpecialtyRepository;
import com.tiba.pts.modules.profiles.repository.TeacherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class RefTeacherSpecialtyService {

  private final RefTeacherSpecialtyRepository specialtyRepository;
  private final RefTeacherSpecialtyMapper specialtyMapper;
  private final TeacherRepository teacherRepository;
  private final TeacherMapper teacherMapper;

  @Transactional
  public Long createSpecialty(RefTeacherSpecialtyRequest request) {
    String normalizedCode = request.code().trim().toUpperCase(Locale.ROOT);
    String normalizedLabel = request.label().trim();
    if (specialtyRepository.existsByCodeIgnoreCase(normalizedCode)) {
      throw new EntityAlreadyExistsException("SPECIALTY_CODE_ALREADY_EXISTS");
    }
    if (specialtyRepository.existsByLabelIgnoreCase(normalizedLabel)) {
      throw new EntityAlreadyExistsException("SPECIALTY_LABEL_ALREADY_EXISTS");
    }

    RefTeacherSpecialty specialty = specialtyMapper.toEntity(request);
    specialty.setCode(normalizedCode);
    specialty.setLabel(normalizedLabel);
    if (specialty.getDescription() != null) {
      String trimmedDesc = specialty.getDescription().trim();
      specialty.setDescription(trimmedDesc.isEmpty() ? null : trimmedDesc);
    }
    RefTeacherSpecialty savedSpecialty = specialtyRepository.save(specialty);

    return savedSpecialty.getId();
  }

  @Transactional(readOnly = true)
  public List<RefTeacherSpecialtyResponse> getAllSpecialtiesWithCount(String keyword) {
    String cleanKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
    List<RefTeacherSpecialtyRepository.SpecialtyWithActiveTeacherCount> specialties =
        specialtyRepository.findAllWithActiveTeacherCount(cleanKeyword, TeacherStatus.ACTIVE);
    return specialtyMapper.toResponseList(specialties);
  }

  @Transactional(readOnly = true)
  public List<RefTeacherSpecialtySimpleResponse> getAllSpecialtiesSimple() {
    List<RefTeacherSpecialty> specialties = specialtyRepository.findAll();
    return specialtyMapper.toSimpleResponseList(specialties);
  }

  @Transactional(readOnly = true)
  public RefTeacherSpecialtyResponse getSpecialtyById(Long id) {
    RefTeacherSpecialtyRepository.SpecialtyWithActiveTeacherCount specialty =
        specialtyRepository
            .findByIdWithActiveTeacherCount(id, TeacherStatus.ACTIVE)
            .orElseThrow(() -> new ResourceNotFoundException("SPECIALTY_NOT_FOUND"));
    return specialtyMapper.toResponse(specialty);
  }

  @Transactional
  public Long update(Long id, UpdateSpecialtyRequest request) {
    // Verify if the specialty exists
    RefTeacherSpecialty specialty =
        specialtyRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SPECIALTY_NOT_FOUND"));

    // Verify if the new label already exists on another row (trimmed, case-insensitive)
    String normalizedLabel = request.label().trim();
    if (specialtyRepository.existsByLabelIgnoreCaseAndIdNot(normalizedLabel, id)) {
      throw new EntityAlreadyExistsException("SPECIALTY_LABEL_ALREADY_EXISTS");
    }

    String normalizedDescription =
        (request.description() != null && !request.description().isBlank())
            ? request.description().trim()
            : null;

    // Mutation of editable fields and saving
    specialty.setLabel(normalizedLabel);
    specialty.setDescription(normalizedDescription);

    RefTeacherSpecialty updatedSpecialty = specialtyRepository.save(specialty);

    return updatedSpecialty.getId();
  }

  @Transactional(readOnly = true)
  public List<TeacherSimpleResponse> getActiveTeachersBySpecialty(Long specialtyId) {
    // Verify that the specialty exists before searching
    if (!specialtyRepository.existsById(specialtyId)) {
      throw new ResourceNotFoundException("SPECIALTY_NOT_FOUND");
    }

    // Retrieve only teachers with ACTIVE status for this specialty
    List<Teacher> activeTeachers =
        teacherRepository.findBySpecialtiesIdAndStatus(specialtyId, TeacherStatus.ACTIVE);

    // Map
    return teacherMapper.toSimpleResponseList(activeTeachers);
  }
}
