package com.tiba.pts.modules.trainingsession.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.subject.domain.entity.Subject;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Table(
    name = "promotion_subjects",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uk_promotion_subjects_promotion_subject_period",
          columnNames = {"promotion_id", "subject_id", "academic_period_id"})
    },
    indexes = {
      @Index(name = "idx_promotion_subjects_period", columnList = "academic_period_id"),
      @Index(name = "idx_promotion_subjects_subject", columnList = "subject_id")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PromotionSubject extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "promotion_subject_seq")
  @SequenceGenerator(
      name = "promotion_subject_seq",
      sequenceName = "promotion_subject_seq",
      allocationSize = 1)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "promotion_id",
      nullable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_promotion_subjects_promotion"))
  private Promotion promotion;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "subject_id",
      nullable = false,
      updatable = false,
      foreignKey = @ForeignKey(name = "fk_promotion_subjects_subject"))
  private Subject subject;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "academic_period_id",
      nullable = true,
      foreignKey = @ForeignKey(name = "fk_promotion_subjects_academic_period"))
  private Period academicPeriod;

  @Column(name = "coefficient", nullable = false, precision = 5, scale = 2)
  private BigDecimal coefficient;

  @Column(name = "theory_hours", nullable = false)
  private Integer theoryHours;

  @Column(name = "practical_hours", nullable = false)
  private Integer practicalHours;

  @Column(name = "total_hours", nullable = false)
  private Integer totalHours;
}
