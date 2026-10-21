package com.tiba.pts.modules.trainingsession.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.*;
import org.hibernate.annotations.Formula;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "promotions")
@Inheritance(strategy = InheritanceType.JOINED)
@Getter
@Setter
@NoArgsConstructor
public abstract class Promotion extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "promotion_seq")
  @SequenceGenerator(name = "promotion_seq", sequenceName = "promotion_seq", allocationSize = 1)
  private Long id;

  @Column(nullable = false)
  private String name;

  @Column(unique = true, nullable = false, updatable = false)
  private String code;

  @Column(nullable = false)
  private LocalDate startDate;

  @Column(nullable = false)
  private LocalDate endDate;

  @Column(nullable = false)
  private LocalDate registrationOpeningDate;

  @Column(nullable = false)
  private LocalDate registrationDeadline;

  @Column(nullable = false)
  private Integer enrollmentCount = 0;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private PromotionStatus status = PromotionStatus.PLANNED;

  @Column(precision = 10, scale = 2, nullable = false)
  private BigDecimal registrationFee;

  @Column(precision = 10, scale = 2, nullable = false)
  private BigDecimal tuitionFee;

  @Column(nullable = false)
  private Integer capacity;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "training_id", nullable = false, foreignKey = @ForeignKey(name = "fk_promotions_training"))
  private Training training;
}
