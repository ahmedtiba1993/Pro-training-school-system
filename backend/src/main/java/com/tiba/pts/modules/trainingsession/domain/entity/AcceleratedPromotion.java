package com.tiba.pts.modules.trainingsession.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "accelerated_promotions")
@PrimaryKeyJoinColumn(
    name = "id",
    foreignKey = @ForeignKey(name = "fk_accelerated_promotions_promotion"))
@Getter
@Setter
@NoArgsConstructor
public class AcceleratedPromotion extends ShortTermPromotion {

  @Column(name = "total_duration")
  private Integer totalDuration;

  @Column(name = "cancellation_reason", length = 500)
  private String cancellationReason;
}
