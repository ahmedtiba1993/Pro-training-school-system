package com.tiba.pts.modules.subject.dto.response;

import java.math.BigDecimal;

public record SubjectShortResponse(
    Long id,
    String name,
    BigDecimal defaultCoefficient,
    Integer theoryHours,
    Integer practicalHours) {}
