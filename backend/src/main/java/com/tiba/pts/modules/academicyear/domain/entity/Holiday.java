package com.tiba.pts.modules.academicyear.domain.entity;

import com.tiba.pts.core.domain.BaseEntity;
import com.tiba.pts.modules.academicyear.domain.enums.HolidayType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "holidays")
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
public class Holiday extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "holiday_seq")
  @SequenceGenerator(name = "holiday_seq", sequenceName = "holiday_seq", allocationSize = 1)
  private Long id;

  @Column(nullable = false)
  private String label;

  private String labelAr;

  @Column(nullable = false)
  private LocalDate startDate;

  @Column private LocalDate endDate;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private HolidayType type;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "academic_year_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_holidays_academic_year"))
  private AcademicYear academicYear;

  @Transient
  public long getNumberOfDays() {
    if (startDate == null) {
      return 0;
    }
    LocalDate effectiveEnd = endDate != null ? endDate : startDate;
    return ChronoUnit.DAYS.between(startDate, effectiveEnd) + 1;
  }
}
