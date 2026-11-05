package com.tiba.pts.modules.user.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminChangePasswordRequest(
    @NotBlank(message = "USER_PASSWORD_REQUIRED")
    @Size(min = 6, message = "USER_PASSWORD_TOO_SHORT")
    String newPassword,

    @NotBlank(message = "USER_CONFIRM_PASSWORD_REQUIRED")
    String confirmNewPassword
) {

  @JsonIgnore
  @AssertTrue(message = "USER_PASSWORDS_DO_NOT_MATCH")
  public boolean isPasswordsMatching() {
    if (newPassword == null || confirmNewPassword == null) {
      return false;
    }
    return newPassword.equals(confirmNewPassword);
  }
}
