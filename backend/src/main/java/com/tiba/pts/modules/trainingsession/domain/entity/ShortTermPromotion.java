package com.tiba.pts.modules.trainingsession.domain.entity;

import com.tiba.pts.core.domain.enums.DurationUnit;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
public abstract class ShortTermPromotion extends Promotion {

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date", nullable = false)
  private LocalDate endDate;

  @Column(nullable = false)
  private Integer durationValue;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private DurationUnit durationUnit;
}
