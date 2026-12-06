package com.tiba.pts.modules.trainingsession.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "continuous_promotions")
@PrimaryKeyJoinColumn(
    name = "id",
    foreignKey = @ForeignKey(name = "fk_continuous_promotions_promotion"))
@Getter
@Setter
@NoArgsConstructor
public class ContinuousPromotion extends ShortTermPromotion {

  @Column(name = "min_capacity", nullable = false)
  private Integer minCapacity = 1;

  @Column(name = "cancellation_reason", length = 500)
  private String cancellationReason;
}
