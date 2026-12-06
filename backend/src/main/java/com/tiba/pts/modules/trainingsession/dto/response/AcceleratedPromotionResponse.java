package com.tiba.pts.modules.trainingsession.dto.response;

import com.tiba.pts.core.domain.enums.DurationUnit;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AcceleratedPromotionResponse(
    Long id,
    String name,
    String code,
    LocalDate startDate,
    LocalDate endDate,
    PromotionStatus status,
    BigDecimal registrationFee,
    BigDecimal tuitionFee,
    Integer capacity,
    Integer enrollmentCount,
    LocalDate registrationOpeningDate,
    LocalDate registrationDeadline,
    Long trainingId,
    String trainingLabel,
    String specialityLabel,
    Integer durationValue,
    DurationUnit durationUnit,
    Integer totalDuration,
    String cancellationReason) {}
