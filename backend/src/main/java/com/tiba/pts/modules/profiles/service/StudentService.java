package com.tiba.pts.modules.profiles.service;

import com.tiba.pts.core.dto.ErrorDetail;
import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.core.service.CodeSequenceService;
import com.tiba.pts.modules.profiles.domain.entity.Parent;
import com.tiba.pts.modules.profiles.domain.entity.Student;
import com.tiba.pts.modules.profiles.domain.entity.StudentParent;
import com.tiba.pts.modules.profiles.domain.enums.ParentalLink;
import com.tiba.pts.modules.profiles.domain.enums.StudentStatus;
import com.tiba.pts.modules.profiles.dto.request.StudentParentRequest;
import com.tiba.pts.modules.profiles.dto.request.StudentRequest;
import com.tiba.pts.modules.profiles.dto.response.ExistenceCheckResponse;
import com.tiba.pts.modules.profiles.dto.response.StudentListResponse;
import com.tiba.pts.modules.profiles.dto.response.StudentResponse;
import com.tiba.pts.modules.profiles.dto.response.StudentSearchResponse;
import com.tiba.pts.modules.profiles.mapper.ParentMapper;
import com.tiba.pts.modules.profiles.mapper.StudentMapper;
import com.tiba.pts.modules.profiles.repository.ParentRepository;
import com.tiba.pts.modules.profiles.repository.PersonRepository;
import com.tiba.pts.modules.profiles.repository.StudentParentRepository;
import com.tiba.pts.modules.profiles.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudentService {

  private static final int MAX_SEARCH_LIMIT = 50;
  private static final int MAX_PAGE_SIZE = 100;

  private final StudentRepository studentRepository;
  private final StudentMapper studentMapper;
  private final PersonRepository personRepository;
  private final CodeSequenceService codeSequenceService;

  private final ParentRepository parentRepository;
  private final ParentMapper parentMapper;
  private final StudentParentRepository studentParentRepository;

  @Transactional
  public Long createStudent(StudentRequest request) {

    // Call to the validation function
    validateStudent(request);

    // Mapping (MapStruct now ignores the 'parents' list)
    Student student = studentMapper.toEntity(request);

    // --- Siblings ---
    if (student.getStudentSiblings() != null) {
      student.getStudentSiblings().forEach(sibling -> sibling.setStudent(student));
    }

    // --- MANUAL PARENT MANAGEMENT (BUG FIX) ---
    if (request.parents() != null && !request.parents().isEmpty()) {
      List<StudentParent> resolvedParents = new ArrayList<>();

      for (StudentParentRequest parentReq : request.parents()) {
        Parent parent;

        if (parentReq.existingParentId() != null) {
          // CASE A: Existing Parent
          parent =
              parentRepository
                  .findById(parentReq.existingParentId())
                  .orElseThrow(() -> new ResourceNotFoundException("PARENT_NOT_FOUND"));
        } else if (parentReq.parent() != null) {
          // CASE B: New Parent
          parent = parentMapper.toEntity(parentReq.parent());
          // Immediate save of the Parent to generate its ID before the join
          parent = parentRepository.save(parent);
        } else {
          throw new BusinessValidationException("PARENT_DATA_MISSING");
        }

        // Clean creation of the relationship
        StudentParent studentParent = new StudentParent();
        studentParent.setStudent(student);
        studentParent.setParent(parent);
        studentParent.setLink(parentReq.link());
        studentParent.setLegalGuardian(parentReq.isLegalGuardian());

        resolvedParents.add(studentParent);
      }

      // We attach the clean and healthy list to the student
      student.setParents(resolvedParents);
    }

    // Automatic generation of the student code
    student.setStudentCode(generateStudentCode());

    // Final save of the student (which will properly cascade the save of StudentParent)
    return studentRepository.save(student).getId();
  }

  private void validateStudent(StudentRequest request) {
    List<ErrorDetail> errors = new ArrayList<>();

    // ==========================================
    // STUDENT VALIDATION
    // ==========================================
    if (StringUtils.hasText(request.cin())) {
      if (personRepository.existsByCinIgnoreCase(request.cin().trim())) {
        errors.add(new ErrorDetail("student.cin", "CIN_STUDENT_ALREADY_EXISTS"));
      }
    }

    if (StringUtils.hasText(request.email())) {
      if (personRepository.existsByEmailIgnoreCase(request.email().trim())) {
        errors.add(new ErrorDetail("student.email", "EMAIL_STUDENT_ALREADY_EXISTS"));
      }
    }

    if (StringUtils.hasText(request.phone())) {
      if (personRepository.existsByPhone(request.phone().trim())) {
        errors.add(new ErrorDetail("student.phone", "PHONE_STUDENT_ALREADY_EXISTS"));
      }
    }

    // ==========================================
    // PARENTS VALIDATION
    // ==========================================
    if (request.parents() != null) {
      for (int i = 0; i < request.parents().size(); i++) {

        // VERY IMPORTANT: We only validate DB conflicts if it's a NEW parent
        if (request.parents().get(i).parent() != null) {

          var parentInfo = request.parents().get(i).parent();
          ParentalLink prefix = request.parents().get(i).link();

          // Parent Email Verification
          if (StringUtils.hasText(parentInfo.email())) {
            if (personRepository.existsByEmailIgnoreCase(parentInfo.email().trim())) {
              errors.add(new ErrorDetail(prefix + "_EMAIL", "EMAIL_ALREADY_EXISTS"));
            }
          }

          // Parent Phone Verification
          if (StringUtils.hasText(parentInfo.phone())) {
            if (personRepository.existsByPhone(parentInfo.phone().trim())) {
              errors.add(new ErrorDetail(prefix + "_PHONE", "PHONE_ALREADY_EXISTS"));
            }
          }

          // Parent CIN Verification
          if (StringUtils.hasText(parentInfo.cin())) {
            if (personRepository.existsByCinIgnoreCase(parentInfo.cin().trim())) {
              errors.add(new ErrorDetail(prefix + "_CIN", "CIN_ALREADY_EXISTS"));
            }
          }
        }
      }
    }

    // ==========================================
    // EXCEPTION TRIGGERING
    // ==========================================
    if (!errors.isEmpty()) {
      throw new BusinessValidationException("STUDENT_CREATION_VALIDATION_FAILED", errors);
    }
  }

  /** Private method to generate the student code in YYNNN format (e.g., 26001) */
  private String generateStudentCode() {
    String yearSuffix = DateTimeFormatter.ofPattern("yy").format(LocalDate.now());
    long sequence = codeSequenceService.nextValue("STUDENT_" + yearSuffix);
    return yearSuffix + String.format("%03d", sequence);
  }

  @Transactional(readOnly = true)
  public StudentResponse getStudentById(Long id) {
    Student student =
        studentRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("STUDENT_NOT_FOUND"));

    return studentMapper.toResponse(student);
  }

  @Transactional(readOnly = true)
  public List<StudentSearchResponse> searchStudents(String keyword, int limit) {
    if (!StringUtils.hasText(keyword)) {
      return List.of();
    }
    int safeLimit = Math.clamp(limit, 1, MAX_SEARCH_LIMIT);
    Pageable pageable = PageRequest.of(0, safeLimit, Sort.by("lastName").ascending());
    List<Student> students = studentRepository.searchStudentsAsList(keyword.trim(), pageable);
    return students.stream().map(studentMapper::toSearchResponse).toList();
  }

  @Transactional(readOnly = true)
  public ExistenceCheckResponse checkExistence(String cin, String email, String phone) {
    boolean cinExists =
        StringUtils.hasText(cin) && personRepository.existsByCinIgnoreCase(cin.trim());
    boolean emailExists =
        StringUtils.hasText(email) && personRepository.existsByEmailIgnoreCase(email.trim());
    boolean phoneExists = StringUtils.hasText(phone) && personRepository.existsByPhone(phone.trim());

    return ExistenceCheckResponse.builder()
        .cinExists(cinExists)
        .emailExists(emailExists)
        .phoneExists(phoneExists)
        .build();
  }

  @Transactional(readOnly = true)
  public PageResponse<StudentListResponse> getStudentsPaginated(
      int page, int size, String keyword, StudentStatus status) {

    int safePage = Math.max(0, page);
    int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
    Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdDate"));

    // Cleaning the keyword to avoid errors with empty spaces
    String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;

    // Call to the optimized query
    Page<Student> studentPage =
        studentRepository.findAllWithFilters(cleanKeyword, status, pageable);

    if (studentPage.isEmpty()) {
      return PageResponse.of(studentPage, student -> studentMapper.toListResponse(student, null));
    }

    List<Long> studentIds = studentPage.getContent().stream().map(Student::getId).toList();
    Map<Long, String> guardianPhonesByStudentId =
        studentParentRepository.findGuardianPhonesByStudentIds(studentIds).stream()
            .collect(
                Collectors.toMap(
                    StudentParentRepository.GuardianContactProjection::getStudentId,
                    StudentParentRepository.GuardianContactProjection::getPhone,
                    (first, ignored) -> first));

    return PageResponse.of(
        studentPage,
        student ->
            studentMapper.toListResponse(
                student, guardianPhonesByStudentId.get(student.getId())));
  }

  @Transactional
  public void updateStudentStatus(Long studentId, StudentStatus newStatus) {
    Student student =
        studentRepository
            .findById(studentId)
            .orElseThrow(() -> new ResourceNotFoundException("STUDENT_NOT_FOUND"));

    StudentStatus currentStatus = student.getStatus();
    if (currentStatus == newStatus) {
      return;
    }

    if (newStatus == null || !currentStatus.canTransitionTo(newStatus)) {
      throw new BusinessValidationException("PROFILES_STUDENT_INVALID_STATUS_TRANSITION");
    }

    student.setStatus(newStatus);
    studentRepository.save(student);
  }

  @Transactional(readOnly = true)
  public Long countActiveStudents() {
    return studentRepository.countByStatus(StudentStatus.ACTIVE);
  }
}
