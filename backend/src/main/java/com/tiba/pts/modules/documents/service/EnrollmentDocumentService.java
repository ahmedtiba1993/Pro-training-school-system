package com.tiba.pts.modules.documents.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.core.service.PdfGeneratorService;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.classmanagement.repository.ClassGroupRepository;
import com.tiba.pts.modules.documents.domain.entity.EnrollmentDocument;
import com.tiba.pts.modules.documents.dto.request.EnrollmentDocumentRequest;
import com.tiba.pts.modules.documents.dto.response.EnrollmentDocumentResponse;
import com.tiba.pts.modules.documents.dto.response.EnrollmentDocumentSimpleResponse;
import com.tiba.pts.modules.documents.mapper.EnrollmentDocumentMapper;
import com.tiba.pts.modules.documents.repository.EnrollmentDocumentRepository;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import com.tiba.pts.modules.specialty.repository.LevelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class EnrollmentDocumentService {

  private final EnrollmentDocumentRepository documentRepository;
  private final EnrollmentDocumentMapper mapper;
  private final LevelRepository levelRepository;
  private final PdfGeneratorService pdfGeneratorService;
  private final AcademicYearRepository academicYearRepository;
  private final ClassGroupRepository classGroupRepository;

  @Transactional
  public Long addDocument(EnrollmentDocumentRequest request) {
    validateDocumentUniqueness(request.label(), request.labelAr(), request.code(), null);

    EnrollmentDocument document = mapper.toEntity(request);
    document.setIsActive(false);
    document.setLevels(resolveLevels(request.levelIds()));

    return documentRepository.save(document).getId();
  }

  @Transactional(readOnly = true)
  public List<EnrollmentDocumentResponse> getAll() {
    List<EnrollmentDocument> documents = documentRepository.findAllWithLevels();
    return documents.stream().map(mapper::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public List<EnrollmentDocumentResponse> getAllActive() {
    List<EnrollmentDocument> documents = documentRepository.findAllActiveWithLevels();
    return documents.stream().map(mapper::toResponse).toList();
  }

  @Transactional
  public Long updateStatus(Long id, boolean isActive) {
    EnrollmentDocument document =
        documentRepository
            .findById(id)
            .orElseThrow(
                () -> new ResourceNotFoundException("DOCUMENTS_ENROLLMENT_DOCUMENT_NOT_FOUND"));

    document.setIsActive(isActive);
    return documentRepository.save(document).getId();
  }

  @Transactional
  public Long update(Long id, EnrollmentDocumentRequest request) {

    EnrollmentDocument document =
        documentRepository
            .findById(id)
            .orElseThrow(
                () -> new ResourceNotFoundException("DOCUMENTS_ENROLLMENT_DOCUMENT_NOT_FOUND"));

    if (document.getCode() != null && !document.getCode().equalsIgnoreCase(request.code())) {
      throw new BusinessValidationException("DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_IMMUTABLE");
    }

    validateDocumentUniqueness(request.label(), request.labelAr(), null, id);

    mapper.updateEntityFromRequest(request, document);
    document.setLevels(resolveLevels(request.levelIds()));

    EnrollmentDocument updatedDocument = documentRepository.save(document);
    return updatedDocument.getId();
  }

  @Transactional(readOnly = true)
  public List<EnrollmentDocumentResponse> getDocumentsByLevelId(Long levelId) {
    if (!levelRepository.existsById(levelId)) {
      throw new ResourceNotFoundException("DOCUMENTS_LEVEL_NOT_FOUND");
    }

    List<EnrollmentDocument> documents = documentRepository.findByLevelsIdAndIsActiveTrue(levelId);
    return documents.stream().map(mapper::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public byte[] exportArabicEnrollmentForm(Long levelId) {
    List<EnrollmentDocumentResponse> documents;
    String levelLabel = null;
    String levelCode = null;

    if (levelId != null) {
      Level level =
          levelRepository
              .findById(levelId)
              .orElseThrow(() -> new ResourceNotFoundException("DOCUMENTS_LEVEL_NOT_FOUND"));
      levelLabel = level.getLabel();
      levelCode = level.getCode();
      documents =
          documentRepository.findByLevelsIdAndIsActiveTrue(levelId).stream()
              .map(mapper::toResponse)
              .toList();
    } else {
      documents = this.getAllActive();
    }

    String currentAcademicYear =
        academicYearRepository.findByIsDefaultTrue().map(AcademicYear::getLabel).orElse(null);

    Map<String, Object> data = new HashMap<>();
    data.put("documents", documents);
    data.put("academicYear", currentAcademicYear);
    data.put("levelLabel", levelLabel);
    data.put("levelCode", levelCode);

    return pdfGeneratorService.generateArPdf("enrollment-documents-ar", data);
  }

  @Transactional(readOnly = true)
  public List<EnrollmentDocumentSimpleResponse> getDocumentsByClassGroupId(Long classGroupId) {
    if (!classGroupRepository.existsById(classGroupId)) {
      throw new ResourceNotFoundException("DOCUMENTS_CLASS_GROUP_NOT_FOUND");
    }

    List<EnrollmentDocument> documents = documentRepository.findByClassGroupId(classGroupId);
    return documents.stream().map(mapper::toSimpleResponse).toList();
  }

  private Set<Level> resolveLevels(Set<Long> levelIds) {
    if (levelIds == null || levelIds.isEmpty()) {
      return new HashSet<>();
    }

    if (levelIds.stream().anyMatch(Objects::isNull)) {
      throw new BusinessValidationException("DOCUMENTS_LEVEL_ID_REQUIRED");
    }

    List<Level> levels = levelRepository.findAllById(levelIds);

    if (levels.size() != levelIds.size()) {
      throw new ResourceNotFoundException("DOCUMENTS_LEVEL_NOT_FOUND");
    }

    if (levels.stream().anyMatch(level -> !Boolean.TRUE.equals(level.getIsActive()))) {
      throw new BusinessValidationException("DOCUMENTS_LEVEL_NOT_ACTIVE");
    }

    return new HashSet<>(levels);
  }

  private void validateDocumentUniqueness(String label, String labelAr, String code, Long id) {
    boolean labelExists =
        (id == null)
            ? documentRepository.existsByLabelIgnoreCase(label)
            : documentRepository.existsByLabelIgnoreCaseAndIdNot(label, id);

    if (labelExists) {
      throw new EntityAlreadyExistsException("DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_ALREADY_EXISTS");
    }

    boolean labelArExists =
        (id == null)
            ? documentRepository.existsByLabelArIgnoreCase(labelAr)
            : documentRepository.existsByLabelArIgnoreCaseAndIdNot(labelAr, id);

    if (labelArExists) {
      throw new EntityAlreadyExistsException(
          "DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS");
    }

    if (id == null && documentRepository.existsByCodeIgnoreCase(code)) {
      throw new EntityAlreadyExistsException("DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_ALREADY_EXISTS");
    }
  }
}
