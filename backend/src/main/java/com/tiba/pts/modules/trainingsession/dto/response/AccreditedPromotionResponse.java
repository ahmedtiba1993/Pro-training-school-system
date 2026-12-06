package com.tiba.pts.modules.trainingsession.dto.response;

import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AccreditedPromotionResponse(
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
    Long academicYearId,
    String academicYearLabel) {}
