package com.tiba.pts.modules.trainingsession.domain.entity;

import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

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

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "academic_year_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_accredited_promotions_academic_year"))
  private AcademicYear academicYear;

  public void assignAcademicYearAndSyncDates(AcademicYear academicYear) {
    this.academicYear = academicYear;
    syncDatesWithAcademicYear();
  }

  public void syncDatesWithAcademicYear() {
    if (this.academicYear != null) {
      this.setStartDate(this.academicYear.getStartDate());
      this.setEndDate(this.academicYear.getEndDate());
    }
  }
}
