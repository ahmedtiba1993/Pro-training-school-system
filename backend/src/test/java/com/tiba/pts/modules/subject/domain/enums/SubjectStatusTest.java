package com.tiba.pts.modules.subject.domain.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubjectStatusTest {

  @Test
  void canTransitionTo_shouldAllowOnlyForwardLifecycleTransitions() {
    assertTrue(SubjectStatus.DRAFT.canTransitionTo(SubjectStatus.ACTIVE));
    assertTrue(SubjectStatus.ACTIVE.canTransitionTo(SubjectStatus.ARCHIVED));

    assertFalse(SubjectStatus.DRAFT.canTransitionTo(SubjectStatus.ARCHIVED));
    assertFalse(SubjectStatus.DRAFT.canTransitionTo(SubjectStatus.DRAFT));
    assertFalse(SubjectStatus.ACTIVE.canTransitionTo(SubjectStatus.DRAFT));
    assertFalse(SubjectStatus.ACTIVE.canTransitionTo(SubjectStatus.ACTIVE));

    assertFalse(SubjectStatus.ARCHIVED.canTransitionTo(SubjectStatus.ACTIVE));
    assertFalse(SubjectStatus.ARCHIVED.canTransitionTo(SubjectStatus.DRAFT));
    assertFalse(SubjectStatus.ARCHIVED.canTransitionTo(SubjectStatus.ARCHIVED));

    for (SubjectStatus status : SubjectStatus.values()) {
      assertFalse(status.canTransitionTo(null));
    }
  }
}
