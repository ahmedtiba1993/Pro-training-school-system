package com.tiba.pts.modules.trainingsession.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.subject.domain.entity.Subject;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "promotion_subjects")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromotionSubject extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "promotion_subject_seq")
  @SequenceGenerator(
      name = "promotion_subject_seq",
      sequenceName = "promotion_subject_seq",
      allocationSize = 1)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "promotion_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_promotion_subjects_promotion"))
  private Promotion promotion;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "subject_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_promotion_subjects_subject"))
  private Subject subject;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "academic_period_id",
      nullable = true,
      foreignKey = @ForeignKey(name = "fk_promotion_subjects_academic_period"))
  private Period academicPeriod;

  @Column(nullable = false)
  private Double coefficient;
}
