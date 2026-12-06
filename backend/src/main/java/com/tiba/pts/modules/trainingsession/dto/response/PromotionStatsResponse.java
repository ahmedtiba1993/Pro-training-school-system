package com.tiba.pts.modules.trainingsession.dto.response;

import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record PromotionStatsResponse(
    String promotionName,
    String academicYearLabel,
    Long totalSubjects,
    BigDecimal totalCoefficient,
    Long globalHourlyVolume,
    String promotionType,
    PromotionStatus promotionStatus,
    String trainingLabel) {}
