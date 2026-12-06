package com.tiba.pts.modules.profiles.dto.response;

import lombok.Builder;

@Builder
public record ExistenceCheckResponse(
    boolean cinExists, boolean emailExists, boolean phoneExists) {

  public boolean hasAnyConflict() {
    return cinExists || emailExists || phoneExists;
  }
}
