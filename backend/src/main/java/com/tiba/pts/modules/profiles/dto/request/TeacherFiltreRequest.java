package com.tiba.pts.modules.profiles.dto.request;

import com.tiba.pts.modules.profiles.domain.enums.ContractType;
import com.tiba.pts.modules.profiles.domain.enums.TeacherStatus;

public record TeacherFiltreRequest(
    String keyword, Long specialtyId, ContractType contractType, TeacherStatus status) {}
