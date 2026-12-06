package com.tiba.pts.modules.profiles.domain.enums;

import java.util.EnumSet;
import java.util.Set;

public enum TeacherStatus {
  ONBOARDING,
  ACTIVE,
  ON_LEAVE,
  SUSPENDED,
  DEPARTED;

  public boolean canTransitionTo(TeacherStatus target) {
    if (target == null) {
      return false;
    }
    return allowedTargets().contains(target);
  }

  private Set<TeacherStatus> allowedTargets() {
    return switch (this) {
      case ONBOARDING -> EnumSet.of(ACTIVE, DEPARTED);
      case ACTIVE -> EnumSet.of(ON_LEAVE, SUSPENDED, DEPARTED);
      case ON_LEAVE -> EnumSet.of(ACTIVE, SUSPENDED, DEPARTED);
      case SUSPENDED -> EnumSet.of(ACTIVE, DEPARTED);
      case DEPARTED -> EnumSet.noneOf(TeacherStatus.class);
    };
  }
}
