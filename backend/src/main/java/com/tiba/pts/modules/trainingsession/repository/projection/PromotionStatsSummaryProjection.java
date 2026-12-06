package com.tiba.pts.modules.trainingsession.repository.projection;

import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;

import java.math.BigDecimal;

public interface PromotionStatsSummaryProjection {
  String getPromotionName();

  TrainingType getTrainingType();

  PromotionStatus getPromotionStatus();

  String getAcademicYearLabel();

  String getLevelCode();

  String getSpecialtyCode();

  Long getTotalSubjects();

  BigDecimal getTotalCoefficient();

  Long getGlobalHourlyVolume();
}
