package com.tiba.pts.modules.trainingsession.domain.entity;

import com.tiba.pts.core.domain.enums.DurationUnit;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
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
@AllArgsConstructor
public class AcceleratedPromotion extends Promotion {

  @Column(nullable = false)
  private Integer durationValue;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private DurationUnit durationUnit;
}
