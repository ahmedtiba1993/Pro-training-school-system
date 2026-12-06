package com.tiba.pts.modules.trainingsession.dto.response;

import java.math.BigDecimal;

public record PromotionSubjectResponse(
    Long id,
    String subjectName,
    Integer theoryHours,
    Integer practicalHours,
    Integer totalHours,
    BigDecimal coefficient) {}
