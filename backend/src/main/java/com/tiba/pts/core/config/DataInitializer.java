package com.tiba.pts.core.config;

import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.domain.enums.Role;
import com.tiba.pts.modules.user.domain.enums.UserStatus;
import com.tiba.pts.modules.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;

  @Override
  public void run(String... args) {

    if (userRepository.findByUsername("admin").isEmpty()) {

      User admin =
          User.builder()
              .username("admin")
              .password(passwordEncoder.encode("admin"))
              .role(Role.ROLE_ADMIN)
              .status(UserStatus.ACTIVE)
              .forcePasswordChange(true)
              .build();

      userRepository.save(admin);

      log.info("Admin user created.");
    }
  }
}
