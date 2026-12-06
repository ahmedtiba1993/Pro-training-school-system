package com.tiba.pts.modules.profiles.domain.enums;

import java.util.EnumSet;
import java.util.Set;

public enum StudentStatus {
  PROSPECT, // File created, no validated enrollment
  ACTIVE, // Currently studying
  SUSPENDED, // Temporary exclusion or blocked
  DROPPED_OUT, // Dropout or no re-enrollment
  ALUMNI; // Graduated / Course completed

  public boolean canTransitionTo(StudentStatus target) {
    if (target == null) {
      return false;
    }
    return allowedTargets().contains(target);
  }

  private Set<StudentStatus> allowedTargets() {
    return switch (this) {
      case PROSPECT -> EnumSet.of(ACTIVE, DROPPED_OUT);
      case ACTIVE -> EnumSet.of(SUSPENDED, DROPPED_OUT, ALUMNI);
      case SUSPENDED -> EnumSet.of(ACTIVE, DROPPED_OUT);
      case DROPPED_OUT -> EnumSet.of(ACTIVE);
      case ALUMNI -> EnumSet.of(ACTIVE);
    };
  }
}
