package com.tiba.pts.modules.user.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.domain.enums.Role;
import com.tiba.pts.modules.user.domain.enums.UserStatus;
import com.tiba.pts.modules.user.dto.response.UserResponse;
import com.tiba.pts.modules.user.mapper.UserMapper;
import com.tiba.pts.modules.user.repository.UserRepository;
import com.tiba.pts.modules.auth.service.RefreshTokenService;
import com.tiba.pts.modules.user.dto.request.ChangePasswordRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.modules.profiles.domain.entity.Person;
import com.tiba.pts.modules.profiles.domain.entity.Teacher;
import com.tiba.pts.modules.profiles.repository.PersonRepository;
import com.tiba.pts.modules.user.dto.request.AdminChangePasswordRequest;
import com.tiba.pts.modules.user.dto.request.UserCreateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

  @Mock
  private UserRepository userRepository;

  @Mock
  private UserMapper userMapper;

  @Mock
  private RefreshTokenService refreshTokenService;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Mock
  private PersonRepository personRepository;

  @InjectMocks
  private UserService userService;

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private void setAuthenticatedUser(User user) {
    Authentication auth = mock(Authentication.class);
    when(auth.getPrincipal()).thenReturn(user);
    SecurityContext securityContext = mock(SecurityContext.class);
    when(securityContext.getAuthentication()).thenReturn(auth);
    SecurityContextHolder.setContext(securityContext);
  }

  @Test
  void getUserById_whenSelfUser_shouldReturnUserResponseWithPersonDetails() {
    Long userId = 1L;
    User user =
        User.builder()
            .id(userId)
            .username("teacher_john")
            .role(Role.ROLE_TEACHER)
            .status(UserStatus.ACTIVE)
            .forcePasswordChange(false)
            .build();

    setAuthenticatedUser(user);

    UserResponse expectedResponse =
        UserResponse.builder()
            .id(userId)
            .username("teacher_john")
            .role(Role.ROLE_TEACHER)
            .status(UserStatus.ACTIVE)
            .forcePasswordChange(false)
            .personId(10L)
            .firstName("John")
            .lastName("Doe")
            .phone("+123456789")
            .email("john.doe@example.com")
            .build();

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(userMapper.toResponse(user)).thenReturn(expectedResponse);

    UserResponse actualResponse = userService.getUserById(userId);

    assertNotNull(actualResponse);
    assertEquals(userId, actualResponse.getId());
    assertEquals("teacher_john", actualResponse.getUsername());
    assertEquals("John", actualResponse.getFirstName());
    assertEquals("Doe", actualResponse.getLastName());
    assertEquals("+123456789", actualResponse.getPhone());
    assertEquals("john.doe@example.com", actualResponse.getEmail());

    verify(userRepository).findById(userId);
    verify(userMapper).toResponse(user);
  }

  @Test
  void getUserById_whenAdmin_shouldReturnAnyUserResponse() {
    Long targetUserId = 2L;
    User admin =
        User.builder()
            .id(99L)
            .username("admin")
            .role(Role.ROLE_ADMIN)
            .status(UserStatus.ACTIVE)
            .build();

    User targetUser =
        User.builder()
            .id(targetUserId)
            .username("student_bob")
            .role(Role.ROLE_STUDENT)
            .status(UserStatus.ACTIVE)
            .build();

    UserResponse expectedResponse =
        UserResponse.builder().id(targetUserId).username("student_bob").role(Role.ROLE_STUDENT).build();

    setAuthenticatedUser(admin);
    when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
    when(userMapper.toResponse(targetUser)).thenReturn(expectedResponse);

    UserResponse actualResponse = userService.getUserById(targetUserId);

    assertNotNull(actualResponse);
    assertEquals(targetUserId, actualResponse.getId());
    verify(userRepository).findById(targetUserId);
  }

  @Test
  void getUserById_whenOtherUserAndNotAdmin_shouldThrowAccessDeniedException() {
    Long targetUserId = 2L;
    User currentUser =
        User.builder()
            .id(1L)
            .username("teacher_john")
            .role(Role.ROLE_TEACHER)
            .status(UserStatus.ACTIVE)
            .build();

    setAuthenticatedUser(currentUser);

    AccessDeniedException exception =
        assertThrows(AccessDeniedException.class, () -> userService.getUserById(targetUserId));

    assertEquals("ERR_ACCESS_DENIED", exception.getMessage());
    verifyNoInteractions(userRepository);
    verifyNoInteractions(userMapper);
  }

  @Test
  void getUserById_whenNotAuthenticated_shouldThrowAccessDeniedException() {
    SecurityContextHolder.clearContext();

    AccessDeniedException exception =
        assertThrows(AccessDeniedException.class, () -> userService.getUserById(1L));

    assertEquals("ERR_ACCESS_DENIED", exception.getMessage());
    verifyNoInteractions(userRepository);
  }

  @Test
  void getUserById_whenUserDoesNotExist_shouldThrowResourceNotFoundException() {
    Long userId = 999L;
    User admin =
        User.builder()
            .id(1L)
            .username("admin")
            .role(Role.ROLE_ADMIN)
            .status(UserStatus.ACTIVE)
            .build();
    setAuthenticatedUser(admin);

    when(userRepository.findById(userId)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(userId));

    assertEquals("USER_NOT_FOUND", exception.getMessage());
    verify(userRepository).findById(userId);
    verifyNoInteractions(userMapper);
  }

  @Test
  void getUserByUsername_whenSelfUser_shouldReturnUserResponse() {
    String username = "teacher_john";
    User user =
        User.builder()
            .id(1L)
            .username(username)
            .role(Role.ROLE_TEACHER)
            .status(UserStatus.ACTIVE)
            .build();

    setAuthenticatedUser(user);

    UserResponse expectedResponse =
        UserResponse.builder().id(1L).username(username).role(Role.ROLE_TEACHER).build();

    when(userRepository.findByUsername(username)).thenReturn(Optional.of(user));
    when(userMapper.toResponse(user)).thenReturn(expectedResponse);

    UserResponse actualResponse = userService.getUserByUsername(username);

    assertNotNull(actualResponse);
    assertEquals(username, actualResponse.getUsername());
    verify(userRepository).findByUsername(username);
    verify(userMapper).toResponse(user);
  }

  @Test
  void getUserByUsername_whenAdmin_shouldReturnAnyUserResponse() {
    String targetUsername = "teacher_john";
    User admin =
        User.builder()
            .id(99L)
            .username("admin")
            .role(Role.ROLE_ADMIN)
            .status(UserStatus.ACTIVE)
            .build();

    User targetUser =
        User.builder()
            .id(1L)
            .username(targetUsername)
            .role(Role.ROLE_TEACHER)
            .status(UserStatus.ACTIVE)
            .build();

    UserResponse expectedResponse =
        UserResponse.builder().id(1L).username(targetUsername).role(Role.ROLE_TEACHER).build();

    setAuthenticatedUser(admin);
    when(userRepository.findByUsername(targetUsername)).thenReturn(Optional.of(targetUser));
    when(userMapper.toResponse(targetUser)).thenReturn(expectedResponse);

    UserResponse actualResponse = userService.getUserByUsername(targetUsername);

    assertNotNull(actualResponse);
    assertEquals(targetUsername, actualResponse.getUsername());
    verify(userRepository).findByUsername(targetUsername);
  }

  @Test
  void getUserByUsername_whenOtherUserAndNotAdmin_shouldThrowAccessDeniedException() {
    User currentUser =
        User.builder()
            .id(1L)
            .username("teacher_john")
            .role(Role.ROLE_TEACHER)
            .status(UserStatus.ACTIVE)
            .build();

    setAuthenticatedUser(currentUser);

    AccessDeniedException exception =
        assertThrows(AccessDeniedException.class, () -> userService.getUserByUsername("other_user"));

    assertEquals("ERR_ACCESS_DENIED", exception.getMessage());
    verifyNoInteractions(userRepository);
    verifyNoInteractions(userMapper);
  }

  @Test
  void getUserByUsername_whenUserDoesNotExist_shouldThrowResourceNotFoundException() {
    String username = "unknown_user";
    User admin =
        User.builder()
            .id(1L)
            .username("admin")
            .role(Role.ROLE_ADMIN)
            .status(UserStatus.ACTIVE)
            .build();
    setAuthenticatedUser(admin);

    when(userRepository.findByUsername(username)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> userService.getUserByUsername(username));

    assertEquals("USER_NOT_FOUND", exception.getMessage());
    verify(userRepository).findByUsername(username);
    verifyNoInteractions(userMapper);
  }

  @Test
  void activateUser_whenUserPending_shouldSetActiveAndSave() {
    Long userId = 1L;
    User user =
        User.builder()
            .id(userId)
            .username("pending_user")
            .role(Role.ROLE_STUDENT)
            .status(UserStatus.PENDING)
            .build();

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));

    userService.activateUser(userId);

    assertEquals(UserStatus.ACTIVE, user.getStatus());
    verify(userRepository).save(user);
  }

  @Test
  void activateUser_whenUserSuspended_shouldSetActiveAndSave() {
    Long userId = 2L;
    User user =
        User.builder()
            .id(userId)
            .username("suspended_user")
            .role(Role.ROLE_TEACHER)
            .status(UserStatus.SUSPENDED)
            .build();

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));

    userService.activateUser(userId);

    assertEquals(UserStatus.ACTIVE, user.getStatus());
    verify(userRepository).save(user);
  }

  @Test
  void activateUser_whenUserAlreadyActive_shouldThrowBusinessValidationException() {
    Long userId = 3L;
    User user =
        User.builder()
            .id(userId)
            .username("active_user")
            .role(Role.ROLE_ADMIN)
            .status(UserStatus.ACTIVE)
            .build();

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> userService.activateUser(userId));

    assertEquals("USER_INVALID_STATUS_FOR_ACTIVATION", exception.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void activateUser_whenUserArchived_shouldSetActiveAndSave() {
    Long userId = 4L;
    User user =
        User.builder()
            .id(userId)
            .username("archived_user")
            .role(Role.ROLE_STUDENT)
            .status(UserStatus.ARCHIVED)
            .build();

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));

    userService.activateUser(userId);

    assertEquals(UserStatus.ACTIVE, user.getStatus());
    verify(userRepository).save(user);
  }

  @Test
  void activateUser_whenUserNotFound_shouldThrowResourceNotFoundException() {
    Long userId = 999L;
    when(userRepository.findById(userId)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> userService.activateUser(userId));

    assertEquals("USER_NOT_FOUND", exception.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void changePassword_whenValid_shouldUpdatePasswordAndRevokeTokens() {
    Long userId = 1L;
    User user =
        User.builder()
            .id(userId)
            .username("student_alex")
            .password("encodedOldPassword")
            .status(UserStatus.PENDING)
            .forcePasswordChange(true)
            .build();

    ChangePasswordRequest request =
        new ChangePasswordRequest("oldSecret123", "newSecret123", "newSecret123");

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("oldSecret123", "encodedOldPassword")).thenReturn(true);
    when(passwordEncoder.matches("newSecret123", "encodedOldPassword")).thenReturn(false);
    when(passwordEncoder.encode("newSecret123")).thenReturn("encodedNewPassword");

    userService.changePassword(userId, request);

    assertEquals("encodedNewPassword", user.getPassword());
    assertFalse(user.isForcePasswordChange());
    assertEquals(UserStatus.ACTIVE, user.getStatus());
    assertNotNull(user.getPasswordChangedAt());
    verify(userRepository).save(user);
    verify(refreshTokenService).revokeAllUserTokens(user);
  }

  @Test
  void changePassword_whenOldPasswordIncorrect_shouldThrowBusinessValidationException() {
    Long userId = 1L;
    User user =
        User.builder()
            .id(userId)
            .username("student_alex")
            .password("encodedOldPassword")
            .build();

    ChangePasswordRequest request =
        new ChangePasswordRequest("wrongPassword", "newSecret123", "newSecret123");

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("wrongPassword", "encodedOldPassword")).thenReturn(false);

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> userService.changePassword(userId, request));

    assertEquals("USER_OLD_PASSWORD_INCORRECT", exception.getMessage());
    verify(userRepository, never()).save(any());
    verifyNoInteractions(refreshTokenService);
  }

  @Test
  void changePassword_whenPasswordReused_shouldThrowBusinessValidationException() {
    Long userId = 1L;
    User user =
        User.builder()
            .id(userId)
            .username("student_alex")
            .password("encodedOldPassword")
            .build();

    ChangePasswordRequest request =
        new ChangePasswordRequest("oldSecret123", "oldSecret123", "oldSecret123");

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("oldSecret123", "encodedOldPassword")).thenReturn(true);

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> userService.changePassword(userId, request));

    assertEquals("USER_PASSWORD_CANNOT_BE_REUSED", exception.getMessage());
    verify(userRepository, never()).save(any());
    verifyNoInteractions(refreshTokenService);
  }

  @Test
  void changePassword_whenUserNotFound_shouldThrowResourceNotFoundException() {
    Long userId = 999L;
    ChangePasswordRequest request =
        new ChangePasswordRequest("oldSecret123", "newSecret123", "newSecret123");

    when(userRepository.findById(userId)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> userService.changePassword(userId, request));

    assertEquals("USER_NOT_FOUND", exception.getMessage());
    verify(userRepository, never()).save(any());
    verifyNoInteractions(refreshTokenService);
  }

  // --- GET ALL USERS PAGED TESTS ---

  @Test
  void getAllUsersPaged_whenKeywordIsEmptyOrWhitespace_shouldNormalizeToNull() {
    Pageable expectedPageable = PageRequest.of(0, 10, Sort.by("id").descending());
    Page<User> emptyPage = new PageImpl<>(Collections.emptyList());
    when(userRepository.findAllFiltered(isNull(), isNull(), isNull(), eq(expectedPageable)))
        .thenReturn(emptyPage);

    PageResponse<UserResponse> result =
        userService.getAllUsersPaged("   ", null, null, 0, 10);

    assertNotNull(result);
    verify(userRepository).findAllFiltered(isNull(), isNull(), isNull(), eq(expectedPageable));
  }

  @Test
  void getAllUsersPaged_whenKeywordProvided_shouldTrimAndPassToRepository() {
    Pageable expectedPageable = PageRequest.of(0, 10, Sort.by("id").descending());
    Page<User> emptyPage = new PageImpl<>(Collections.emptyList());
    when(userRepository.findAllFiltered(eq("ahmed"), eq(Role.ROLE_TEACHER), eq(UserStatus.ACTIVE), eq(expectedPageable)))
        .thenReturn(emptyPage);

    PageResponse<UserResponse> result =
        userService.getAllUsersPaged("  ahmed  ", Role.ROLE_TEACHER, UserStatus.ACTIVE, 0, 10);

    assertNotNull(result);
    verify(userRepository).findAllFiltered(eq("ahmed"), eq(Role.ROLE_TEACHER), eq(UserStatus.ACTIVE), eq(expectedPageable));
  }

  // --- CREATE USER TESTS ---

  @Test
  void createUser_whenValid_shouldSetForcePasswordChangeTrueAndStatusPending() {
    UserCreateRequest request =
        UserCreateRequest.builder()
            .username("new_teacher")
            .password("tempPass123")
            .role(Role.ROLE_TEACHER)
            .build();

    User user = User.builder().username("new_teacher").build();

    when(userRepository.existsByUsername("new_teacher")).thenReturn(false);
    when(userMapper.toEntity(request)).thenReturn(user);
    when(passwordEncoder.encode("tempPass123")).thenReturn("encodedTempPass");

    userService.createUser(request);

    assertEquals(UserStatus.PENDING, user.getStatus());
    assertTrue(user.isForcePasswordChange());
    assertEquals(Role.ROLE_TEACHER, user.getRole());
    assertEquals("encodedTempPass", user.getPassword());
    verify(userRepository).save(user);
  }

  @Test
  void createUser_whenUsernameExists_shouldThrowEntityAlreadyExistsException() {
    UserCreateRequest request =
        UserCreateRequest.builder()
            .username("existing_user")
            .password("tempPass123")
            .role(Role.ROLE_STUDENT)
            .build();

    when(userRepository.existsByUsername("existing_user")).thenReturn(true);

    EntityAlreadyExistsException exception =
        assertThrows(EntityAlreadyExistsException.class, () -> userService.createUser(request));

    assertEquals("USER_USERNAME_ALREADY_EXISTS", exception.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void createUser_whenLinkedPersonHasDifferentRole_shouldSucceed() {
    Long personId = 10L;
    UserCreateRequest request =
        UserCreateRequest.builder()
            .username("ahmed_parent")
            .password("tempPass123")
            .role(Role.ROLE_PARENT)
            .personId(personId)
            .build();

    Person person = Teacher.builder().id(personId).firstName("Ahmed").lastName("Ben Ali").build();
    User user = User.builder().username("ahmed_parent").build();

    when(userRepository.existsByUsername("ahmed_parent")).thenReturn(false);
    when(userRepository.existsByPersonIdAndRole(personId, Role.ROLE_PARENT)).thenReturn(false);
    when(personRepository.findById(personId)).thenReturn(Optional.of(person));
    when(userMapper.toEntity(request)).thenReturn(user);
    when(passwordEncoder.encode("tempPass123")).thenReturn("encodedTempPass");

    userService.createUser(request);

    assertEquals(UserStatus.PENDING, user.getStatus());
    assertTrue(user.isForcePasswordChange());
    assertEquals(Role.ROLE_PARENT, user.getRole());
    assertEquals(person, user.getPerson());
    verify(userRepository).save(user);
  }

  @Test
  void createUser_whenLinkedPersonAlreadyHasSameRole_shouldThrowEntityAlreadyExistsException() {
    Long personId = 10L;
    UserCreateRequest request =
        UserCreateRequest.builder()
            .username("ahmed_teacher_duplicate")
            .password("tempPass123")
            .role(Role.ROLE_TEACHER)
            .personId(personId)
            .build();

    when(userRepository.existsByUsername("ahmed_teacher_duplicate")).thenReturn(false);
    when(userRepository.existsByPersonIdAndRole(personId, Role.ROLE_TEACHER)).thenReturn(true);

    EntityAlreadyExistsException exception =
        assertThrows(EntityAlreadyExistsException.class, () -> userService.createUser(request));

    assertEquals("USER_PERSON_ROLE_ALREADY_EXISTS", exception.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void createUser_whenLinkedPersonNotFound_shouldThrowResourceNotFoundException() {
    Long personId = 999L;
    UserCreateRequest request =
        UserCreateRequest.builder()
            .username("ghost_user")
            .password("tempPass123")
            .role(Role.ROLE_TEACHER)
            .personId(personId)
            .build();

    when(userRepository.existsByUsername("ghost_user")).thenReturn(false);
    when(userRepository.existsByPersonIdAndRole(personId, Role.ROLE_TEACHER)).thenReturn(false);
    when(personRepository.findById(personId)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> userService.createUser(request));

    assertEquals("USER_PERSON_NOT_FOUND", exception.getMessage());
    verify(userRepository, never()).save(any());
  }

  @Test
  void resetPassword_whenValid_shouldHashPasswordAndRevokeTokens() {
    Long userId = 1L;
    User user =
        User.builder()
            .id(userId)
            .username("teacher_john")
            .role(Role.ROLE_TEACHER)
            .status(UserStatus.ACTIVE)
            .forcePasswordChange(false)
            .build();

    AdminChangePasswordRequest request =
        new AdminChangePasswordRequest("NewSecret123", "NewSecret123");

    when(userRepository.findById(userId)).thenReturn(Optional.of(user));
    when(passwordEncoder.encode("NewSecret123")).thenReturn("encodedNewSecret");

    userService.resetPassword(userId, request);

    assertEquals("encodedNewSecret", user.getPassword());
    assertTrue(user.isForcePasswordChange());
    assertNotNull(user.getPasswordChangedAt());
    verify(userRepository).save(user);
    verify(refreshTokenService).revokeAllUserTokens(user);
  }

  @Test
  void updateUserStatusByPersonIdSafe_whenSuspended_shouldUpdateStatusAndRevokeTokens() {
    Long personId = 10L;
    User user1 =
        User.builder()
            .id(1L)
            .username("user1")
            .status(UserStatus.ACTIVE)
            .build();
    User user2 =
        User.builder()
            .id(2L)
            .username("user2")
            .status(UserStatus.ACTIVE)
            .build();

    when(userRepository.findAllByPersonId(personId)).thenReturn(List.of(user1, user2));

    userService.updateUserStatusByPersonIdSafe(personId, UserStatus.SUSPENDED);

    assertEquals(UserStatus.SUSPENDED, user1.getStatus());
    assertEquals(UserStatus.SUSPENDED, user2.getStatus());
    verify(userRepository).save(user1);
    verify(userRepository).save(user2);
    verify(refreshTokenService).revokeAllUserTokens(user1);
    verify(refreshTokenService).revokeAllUserTokens(user2);
  }

  @Test
  void updateUserStatusByPersonIdSafe_whenArchived_shouldUpdateStatusAndRevokeTokens() {
    Long personId = 20L;
    User user =
        User.builder()
            .id(3L)
            .username("user3")
            .status(UserStatus.ACTIVE)
            .build();

    when(userRepository.findAllByPersonId(personId)).thenReturn(List.of(user));

    userService.updateUserStatusByPersonIdSafe(personId, UserStatus.ARCHIVED);

    assertEquals(UserStatus.ARCHIVED, user.getStatus());
    verify(userRepository).save(user);
    verify(refreshTokenService).revokeAllUserTokens(user);
  }

  @Test
  void updateUserStatusByPersonIdSafe_whenActive_shouldUpdateStatusWithoutRevokingTokens() {
    Long personId = 30L;
    User user =
        User.builder()
            .id(4L)
            .username("user4")
            .status(UserStatus.SUSPENDED)
            .build();

    when(userRepository.findAllByPersonId(personId)).thenReturn(List.of(user));

    userService.updateUserStatusByPersonIdSafe(personId, UserStatus.ACTIVE);

    assertEquals(UserStatus.ACTIVE, user.getStatus());
    verify(userRepository).save(user);
    verify(refreshTokenService, never()).revokeAllUserTokens(any());
  }
}
