package com.tiba.pts.modules.user.dto.request;

import com.tiba.pts.modules.user.domain.enums.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record UserCreateRequest(
    @NotBlank(message = "USER_USERNAME_REQUIRED")
    String username,

    @NotBlank(message = "USER_PASSWORD_REQUIRED")
    String password,

    @NotNull(message = "USER_ROLE_REQUIRED")
    Role role,

    Long personId
) {}
