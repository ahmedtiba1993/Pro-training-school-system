package com.tiba.pts.modules.trainingsession.repository.projection;

import java.math.BigDecimal;

public interface PromotionSubjectStatsProjection {
  Long getTotalSubjects();

  BigDecimal getTotalCoefficient();

  Long getGlobalHourlyVolume();
}
