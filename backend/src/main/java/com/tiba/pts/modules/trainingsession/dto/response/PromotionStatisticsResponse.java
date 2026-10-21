package com.tiba.pts.modules.trainingsession.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromotionStatisticsResponse {

  private long planned;
  private long enrollment;
  private long inProgress;
  private long closing;
  private long totalEnrollments;
}
