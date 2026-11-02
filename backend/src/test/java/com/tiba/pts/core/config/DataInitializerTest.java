package com.tiba.pts.core.config;

import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.domain.enums.Role;
import com.tiba.pts.modules.user.domain.enums.UserStatus;
import com.tiba.pts.modules.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

  @Mock
  private UserRepository userRepository;

  @Mock
  private PasswordEncoder passwordEncoder;

  @InjectMocks
  private DataInitializer dataInitializer;

  @Test
  @DisplayName("DataInitializer doit être restreint exclusivement au profil 'dev'")
  void shouldBeAnnotatedWithDevProfile() {
    Profile profileAnnotation = DataInitializer.class.getAnnotation(Profile.class);

    assertNotNull(profileAnnotation, "DataInitializer doit comporter l'annotation @Profile");
    assertArrayEquals(new String[]{"dev"}, profileAnnotation.value(), "Le profil configuré doit être uniquement 'dev'");
  }

  @Test
  @DisplayName("Doit créer l'administrateur avec forcePasswordChange=true quand le compte n'existe pas")
  void shouldCreateAdminWithForcePasswordChangeTrue_whenAdminDoesNotExist() {
    when(userRepository.findByUsername("admin")).thenReturn(Optional.empty());
    when(passwordEncoder.encode("admin")).thenReturn("encoded_admin_pass");

    dataInitializer.run();

    ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(userCaptor.capture());

    User savedUser = userCaptor.getValue();
    assertEquals("admin", savedUser.getUsername());
    assertEquals("encoded_admin_pass", savedUser.getPassword());
    assertEquals(Role.ROLE_ADMIN, savedUser.getRole());
    assertEquals(UserStatus.ACTIVE, savedUser.getStatus());
    assertTrue(savedUser.isForcePasswordChange(), "forcePasswordChange doit impérativement être à true");
  }

  @Test
  @DisplayName("Ne doit rien insérer si l'administrateur existe déjà")
  void shouldNotCreateAdmin_whenAdminAlreadyExists() {
    User existingAdmin = User.builder().username("admin").build();
    when(userRepository.findByUsername("admin")).thenReturn(Optional.of(existingAdmin));

    dataInitializer.run();

    verify(userRepository, never()).save(any());
  }
}
