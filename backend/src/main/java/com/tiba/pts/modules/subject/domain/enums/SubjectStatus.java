package com.tiba.pts.modules.subject.domain.enums;

public enum SubjectStatus {
  DRAFT, // Draft in progress, not yet visible for trainings
  ACTIVE, // Validated, ready to be used in programs (Syllabus)
  ARCHIVED; // Obsolete, no longer appears in lists, but kept in DB for history

  /**
   * Validates allowed lifecycle transitions for a subject.
   * Allowed workflow: DRAFT -> ACTIVE -> ARCHIVED (ARCHIVED is terminal).
   */
  public boolean canTransitionTo(SubjectStatus target) {
    if (target == null || this == target) {
      return false;
    }

    return switch (this) {
      case DRAFT -> target == ACTIVE;
      case ACTIVE -> target == ARCHIVED;
      case ARCHIVED -> false;
    };
  }
}
