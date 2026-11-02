package com.tiba.pts.modules.user.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FirstLoginPasswordChangeRequest(
    @NotBlank(message = "USER_NEW_PASSWORD_REQUIRED")
    @Size(min = 8, max = 128, message = "USER_PASSWORD_INVALID_LENGTH")
    String newPassword,

    @NotBlank(message = "USER_CONFIRM_PASSWORD_REQUIRED")
    String confirmNewPassword
) {

  @JsonIgnore
  @AssertTrue(message = "PASSWORDS_DO_NOT_MATCH")
  public boolean isPasswordsMatching() {
    if (newPassword == null || confirmNewPassword == null) {
      return false;
    }
    return newPassword.equals(confirmNewPassword);
  }
}
