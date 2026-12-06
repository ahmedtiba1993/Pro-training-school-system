package com.tiba.pts.modules.trainingsession.domain.entity;

import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "accredited_promotions")
@PrimaryKeyJoinColumn(
    name = "id",
    foreignKey = @ForeignKey(name = "fk_accredited_promotions_promotion"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AccreditedPromotion extends Promotion {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "academic_year_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_accredited_promotions_academic_year"))
  private AcademicYear academicYear;
}
