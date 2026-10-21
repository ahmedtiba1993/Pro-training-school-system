package com.tiba.pts.modules.trainingsession.domain.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class PromotionStatusTest {

  @Test
  @DisplayName("PLANNED transitions: allowed to ENROLLMENT and CANCELLED, forbidden to others")
  void plannedTransitions() {
    assertThat(PromotionStatus.PLANNED.canTransitionTo(PromotionStatus.ENROLLMENT)).isTrue();
    assertThat(PromotionStatus.PLANNED.canTransitionTo(PromotionStatus.CANCELLED)).isTrue();

    assertThat(PromotionStatus.PLANNED.canTransitionTo(PromotionStatus.IN_PROGRESS)).isFalse();
    assertThat(PromotionStatus.PLANNED.canTransitionTo(PromotionStatus.CLOSING)).isFalse();
    assertThat(PromotionStatus.PLANNED.canTransitionTo(PromotionStatus.COMPLETED)).isFalse();
    assertThat(PromotionStatus.PLANNED.canTransitionTo(PromotionStatus.PLANNED)).isFalse();
    assertThat(PromotionStatus.PLANNED.canTransitionTo(null)).isFalse();
  }

  @Test
  @DisplayName("ENROLLMENT transitions: allowed to IN_PROGRESS and CANCELLED, forbidden to others")
  void enrollmentTransitions() {
    assertThat(PromotionStatus.ENROLLMENT.canTransitionTo(PromotionStatus.IN_PROGRESS)).isTrue();
    assertThat(PromotionStatus.ENROLLMENT.canTransitionTo(PromotionStatus.CANCELLED)).isTrue();

    assertThat(PromotionStatus.ENROLLMENT.canTransitionTo(PromotionStatus.PLANNED)).isFalse();
    assertThat(PromotionStatus.ENROLLMENT.canTransitionTo(PromotionStatus.CLOSING)).isFalse();
    assertThat(PromotionStatus.ENROLLMENT.canTransitionTo(PromotionStatus.COMPLETED)).isFalse();
    assertThat(PromotionStatus.ENROLLMENT.canTransitionTo(PromotionStatus.ENROLLMENT)).isFalse();
  }

  @Test
  @DisplayName("IN_PROGRESS transitions: allowed to CLOSING and CANCELLED, forbidden to others")
  void inProgressTransitions() {
    assertThat(PromotionStatus.IN_PROGRESS.canTransitionTo(PromotionStatus.CLOSING)).isTrue();
    assertThat(PromotionStatus.IN_PROGRESS.canTransitionTo(PromotionStatus.CANCELLED)).isTrue();

    assertThat(PromotionStatus.IN_PROGRESS.canTransitionTo(PromotionStatus.PLANNED)).isFalse();
    assertThat(PromotionStatus.IN_PROGRESS.canTransitionTo(PromotionStatus.ENROLLMENT)).isFalse();
    assertThat(PromotionStatus.IN_PROGRESS.canTransitionTo(PromotionStatus.COMPLETED)).isFalse();
    assertThat(PromotionStatus.IN_PROGRESS.canTransitionTo(PromotionStatus.IN_PROGRESS)).isFalse();
  }

  @Test
  @DisplayName("CLOSING transitions: allowed only to COMPLETED")
  void closingTransitions() {
    assertThat(PromotionStatus.CLOSING.canTransitionTo(PromotionStatus.COMPLETED)).isTrue();

    assertThat(PromotionStatus.CLOSING.canTransitionTo(PromotionStatus.CANCELLED)).isFalse();
    assertThat(PromotionStatus.CLOSING.canTransitionTo(PromotionStatus.IN_PROGRESS)).isFalse();
    assertThat(PromotionStatus.CLOSING.canTransitionTo(PromotionStatus.ENROLLMENT)).isFalse();
    assertThat(PromotionStatus.CLOSING.canTransitionTo(PromotionStatus.PLANNED)).isFalse();
    assertThat(PromotionStatus.CLOSING.canTransitionTo(PromotionStatus.CLOSING)).isFalse();
  }

  @ParameterizedTest
  @EnumSource(PromotionStatus.class)
  @DisplayName("COMPLETED is terminal: cannot transition to any status")
  void completedIsTerminal(PromotionStatus target) {
    assertThat(PromotionStatus.COMPLETED.canTransitionTo(target)).isFalse();
  }

  @ParameterizedTest
  @EnumSource(PromotionStatus.class)
  @DisplayName("CANCELLED is terminal: cannot transition to any status")
  void cancelledIsTerminal(PromotionStatus target) {
    assertThat(PromotionStatus.CANCELLED.canTransitionTo(target)).isFalse();
  }
}
