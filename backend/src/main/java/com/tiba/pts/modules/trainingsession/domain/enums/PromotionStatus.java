package com.tiba.pts.modules.trainingsession.domain.enums;

public enum PromotionStatus {
  PLANNED,
  ENROLLMENT,
  IN_PROGRESS,
  CLOSING,
  COMPLETED,
  CANCELLED;

  /**
   * Simplified state machine for promotion status transitions. Expected workflow:
   * PLANNED -> ENROLLMENT -> IN_PROGRESS -> CLOSING -> COMPLETED
   * With cancellation allowed from PLANNED, ENROLLMENT, and IN_PROGRESS.
   */
  public boolean canTransitionTo(PromotionStatus target) {
    if (target == null || this == target) {
      return false;
    }

    return switch (this) {
      case PLANNED -> target == ENROLLMENT || target == CANCELLED;
      case ENROLLMENT -> target == IN_PROGRESS || target == CANCELLED;
      case IN_PROGRESS -> target == CLOSING || target == CANCELLED;
      case CLOSING -> target == COMPLETED;
      case COMPLETED, CANCELLED -> false;
    };
  }
}
