package com.tiba.pts.modules.academicyear.domain.event;

import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;

public record AcademicYearStatusChangedEvent(Long academicYearId, YearStatus newStatus) {}
