package com.tiba.pts.modules.profiles.dto.response;

import com.tiba.pts.modules.profiles.domain.enums.Gender;
import com.tiba.pts.modules.profiles.domain.enums.StudentStatus;

import java.time.LocalDate;

public record StudentSearchResponse(
    Long id,
    String studentCode,
    String firstName,
    String lastName,
    String firstNameAr,
    String lastNameAr,
    String email,
    String phone,
    String cin,
    Gender gender,
    LocalDate birthDate,
    StudentStatus status) {}
