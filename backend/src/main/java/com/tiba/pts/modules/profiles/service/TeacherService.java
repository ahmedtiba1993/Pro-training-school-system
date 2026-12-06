package com.tiba.pts.modules.profiles.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.core.service.CodeSequenceService;
import com.tiba.pts.modules.profiles.domain.entity.RefTeacherSpecialty;
import com.tiba.pts.modules.profiles.domain.entity.Teacher;
import com.tiba.pts.modules.profiles.domain.enums.TeacherStatus;
import com.tiba.pts.modules.profiles.dto.request.TeacherFiltreRequest;
import com.tiba.pts.modules.profiles.dto.request.TeacherRequest;
import com.tiba.pts.modules.profiles.dto.response.TeacherResponse;
import com.tiba.pts.modules.profiles.dto.response.TeacherSimpleResponse;
import com.tiba.pts.modules.profiles.mapper.TeacherMapper;
import com.tiba.pts.modules.profiles.repository.PersonRepository;
import java.util.List;
import com.tiba.pts.modules.profiles.repository.RefTeacherSpecialtyRepository;
import com.tiba.pts.modules.profiles.repository.TeacherRepository;
import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.domain.enums.Role;
import com.tiba.pts.modules.user.domain.enums.UserStatus;
import com.tiba.pts.modules.user.dto.request.UserCreateRequest;
import com.tiba.pts.modules.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TeacherService {

  private final TeacherRepository teacherRepository;
  private final RefTeacherSpecialtyRepository specialtyRepository;
  private final TeacherMapper teacherMapper;
  private final UserService userService;
  private final PersonRepository personRepository;
  private final CodeSequenceService codeSequenceService;

  @Transactional
  public Long createTeacher(TeacherRequest request) {
    // Duplication check (Email, CIN and phone number)
    if (request.email() != null
        && !request.email().isBlank()
        && personRepository.existsByEmailIgnoreCase(request.email().trim())) {
      throw new EntityAlreadyExistsException("EMAIL_ALREADY_EXISTS");
    }
    if (request.cin() != null
        && !request.cin().isBlank()
        && personRepository.existsByCinIgnoreCase(request.cin().trim())) {
      throw new EntityAlreadyExistsException("CIN_ALREADY_EXISTS");
    }
    if (request.phone() != null
        && !request.phone().isBlank()
        && personRepository.existsByPhone(request.phone().trim())) {
      throw new EntityAlreadyExistsException("PHONE_NUMBER_ALREADY_EXISTS");
    }

    // Request to Entity mapping
    Teacher teacher = teacherMapper.toEntity(request);
    teacher.setStatus(TeacherStatus.ONBOARDING);

    // Validation and association of specialties
    if (request.specialtyIds() != null && !request.specialtyIds().isEmpty()) {
      Set<RefTeacherSpecialty> specialties =
          specialtyRepository.findByIdIn(request.specialtyIds());
      if (specialties.size() != request.specialtyIds().size()) {
        throw new ResourceNotFoundException("ONE_OR_MORE_SPECIALTIES_NOT_FOUND");
      }
      teacher.setSpecialties(specialties);
    }

    // Automatic code generation
    teacher.setCode(generateTeacherCode());

    // Database save
    Teacher savedTeacher = teacherRepository.save(teacher);
    return savedTeacher.getId();
  }

  @Transactional(readOnly = true)
  public PageResponse<TeacherResponse> getAllPaged(
      TeacherFiltreRequest filtre, int page, int size) {

    // Default pagination and sorting definition
    Pageable pageable = PageRequest.of(page, size, Sort.by("lastName").ascending());

    // Step 1: SQL-paginated teacher IDs (no collection fetch -> true SQL LIMIT/OFFSET)
    Page<Long> idPage =
        teacherRepository.searchTeacherIds(
            filtre.keyword(),
            filtre.specialtyId(),
            filtre.contractType(),
            filtre.status(),
            pageable);

    if (idPage.isEmpty()) {
      return new PageResponse<>(
          List.of(),
          idPage.getNumber(),
          idPage.getSize(),
          idPage.getTotalElements(),
          idPage.getTotalPages(),
          idPage.isLast());
    }

    // Step 2: Fetch teachers with specialties for the current page IDs only, preserving sort order
    Map<Long, Teacher> teachersById =
        teacherRepository.findAllWithSpecialtiesByIdIn(idPage.getContent()).stream()
            .collect(Collectors.toMap(Teacher::getId, Function.identity()));

    List<Teacher> orderedTeachers =
        idPage.getContent().stream().map(teachersById::get).filter(Objects::nonNull).toList();

    Page<Teacher> teacherPage =
        new PageImpl<>(orderedTeachers, pageable, idPage.getTotalElements());

    // Transformation to standard format
    return PageResponse.of(teacherPage, teacherMapper::toResponse);
  }

  @Transactional(readOnly = true)
  public long countActiveTeachers() {
    return teacherRepository.countByStatus(TeacherStatus.ACTIVE);
  }

  @Transactional(readOnly = true)
  public List<TeacherSimpleResponse> getActiveTeachers() {
    List<Teacher> activeTeachers = teacherRepository.findByStatus(TeacherStatus.ACTIVE);
    return teacherMapper.toSimpleResponseList(activeTeachers);
  }

  @Transactional(readOnly = true)
  public TeacherResponse getTeacherById(Long id) {
    Teacher teacher =
        teacherRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("TEACHER_NOT_FOUND"));

    return teacherMapper.toResponse(teacher);
  }

  @Transactional
  public Long updateTeacherStatus(Long id, TeacherStatus status) {
    // Retrieve the teacher
    Teacher teacher =
        teacherRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("TEACHER_NOT_FOUND"));

    TeacherStatus oldStatus = teacher.getStatus();
    TeacherStatus newStatus = status;

    // If the status doesn't change, we do nothing to avoid unnecessary calls
    if (oldStatus == newStatus) {
      return teacher.getId();
    }

    // State machine check before any mutation or persistence
    if (newStatus == null || !oldStatus.canTransitionTo(newStatus)) {
      throw new BusinessValidationException("PROFILES_TEACHER_INVALID_STATUS_TRANSITION");
    }

    // Fail-fast precondition check before mutating or persisting state
    if (newStatus == TeacherStatus.ACTIVE
        && teacher.getUser() == null
        && (teacher.getEmail() == null || teacher.getEmail().isBlank())) {
      throw new BusinessValidationException("PROFILES_TEACHER_EMAIL_REQUIRED_FOR_ACTIVATION");
    }

    // Update the profile status
    teacher.setStatus(newStatus);
    Teacher savedTeacher = teacherRepository.save(teacher);

    // BUSINESS LOGIC: USER ACCOUNT LIFECYCLE
    User teacherUser = teacher.getUser();
    switch (newStatus) {
      case ACTIVE:
        if (teacherUser == null) {
          // First transition to ACTIVE -> Account creation
          UserCreateRequest userRequest =
              UserCreateRequest.builder()
                  .username(teacher.getEmail())
                  .password("12345678") // Default password
                  .role(Role.ROLE_TEACHER)
                  .personId(teacher.getId())
                  .build();

          userService.createUser(userRequest);
        } else if (teacherUser.getStatus() == UserStatus.SUSPENDED) {
          // Return from suspension or leave -> Reactivation
          userService.activateUser(teacherUser.getId());
        }
        break;

      case ON_LEAVE, SUSPENDED:
        // Block system access during leave or suspension
        if (teacherUser != null && teacherUser.getStatus() != UserStatus.SUSPENDED) {
          userService.suspendUser(teacherUser.getId());
        }
        break;

      case DEPARTED:
        // If they leave the school, permanently archive their account
        if (teacherUser != null && teacherUser.getStatus() != UserStatus.ARCHIVED) {
          userService.archiveUser(teacherUser.getId());
        }
        break;

      default:
        break;
    }

    return savedTeacher.getId();
  }

  @Transactional
  public Long updateTeacher(Long id, TeacherRequest request) {
    // Retrieve the existing teacher
    Teacher teacher =
        teacherRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("TEACHER_NOT_FOUND"));

    User teacherUser = teacher.getUser();
    if (teacherUser != null && (request.email() == null || request.email().isBlank())) {
      throw new BusinessValidationException("PROFILES_TEACHER_EMAIL_REQUIRED_WHEN_ACCOUNT_EXISTS");
    }

    // Duplication check (Email, CIN and Phone) EXCLUDING the current ID
    if (request.email() != null
        && !request.email().isBlank()
        && personRepository.existsByEmailIgnoreCaseAndIdNot(request.email().trim(), id)) {
      throw new EntityAlreadyExistsException("EMAIL_ALREADY_EXISTS");
    }

    if (request.cin() != null
        && !request.cin().isBlank()
        && personRepository.existsByCinIgnoreCaseAndIdNot(request.cin().trim(), id)) {
      throw new EntityAlreadyExistsException("CIN_ALREADY_EXISTS");
    }

    if (request.phone() != null
        && !request.phone().isBlank()
        && personRepository.existsByPhoneAndIdNot(request.phone().trim(), id)) {
      throw new EntityAlreadyExistsException("PHONE_NUMBER_ALREADY_EXISTS");
    }

    // Update basic fields via MapStruct
    teacherMapper.updateEntityFromRequest(request, teacher);

    // Update specialties
    if (request.specialtyIds() != null && !request.specialtyIds().isEmpty()) {
      Set<RefTeacherSpecialty> specialties =
          specialtyRepository.findByIdIn(request.specialtyIds());
      if (specialties.size() != request.specialtyIds().size()) {
        throw new ResourceNotFoundException("ONE_OR_MORE_SPECIALTIES_NOT_FOUND");
      }
      teacher.setSpecialties(specialties);
    } else {
      teacher.getSpecialties().clear();
    }

    // Save
    Teacher updatedTeacher = teacherRepository.save(teacher);

    // Synchronize login username if email changed on an active/linked account
    if (teacherUser != null
        && updatedTeacher.getEmail() != null
        && !updatedTeacher.getEmail().equalsIgnoreCase(teacherUser.getUsername())) {
      userService.updateUsername(teacherUser.getId(), updatedTeacher.getEmail());
    }

    return updatedTeacher.getId();
  }

  /** Private business method to generate the trainer's code in YYNNN format (e.g., 26001). */
  private String generateTeacherCode() {
    String yearSuffix = DateTimeFormatter.ofPattern("yy").format(LocalDate.now());
    long sequence = codeSequenceService.nextValue("TEACHER_" + yearSuffix);
    return yearSuffix + String.format("%03d", sequence);
  }
}
