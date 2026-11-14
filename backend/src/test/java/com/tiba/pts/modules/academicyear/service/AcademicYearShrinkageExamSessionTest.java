package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.AcademicYearRequest;
import com.tiba.pts.modules.academicyear.mapper.AcademicYearMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.HolidayRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.trainingsession.service.AccreditedPromotionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AcademicYearShrinkageExamSessionTest {

  @Mock
  private AcademicYearRepository academicYearRepository;

  @Mock
  private AcademicYearMapper academicYearMapper;

  @Mock
  private PeriodRepository periodRepository;

  @Mock
  private HolidayRepository holidayRepository;

  @Mock
  private ExamSessionRepository examSessionRepository;

  @Mock
  private AccreditedPromotionService accreditedPromotionService;

  @InjectMocks
  private AcademicYearService academicYearService;

  @Test
  @DisplayName("Should allow shrinking year start date independently of exam session dates")
  void updateAcademicYear_allowsShrinkingStartDateWithoutCheckingExamSessions() {
    Long yearId = 1L;
    AcademicYear year = AcademicYear.builder()
        .id(yearId)
        .label("2027-2028")
        .startDate(LocalDate.of(2027, 9, 1))
        .endDate(LocalDate.of(2028, 6, 30))
        .status(YearStatus.PLANNED)
        .isLocked(false)
        .build();

    AcademicYearRequest request = new AcademicYearRequest(
        "2027-2028",
        LocalDate.of(2027, 11, 1),
        LocalDate.of(2028, 6, 30)
    );

    when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
    when(periodRepository.findMinStartDateByAcademicYearId(yearId)).thenReturn(Optional.empty());
    when(holidayRepository.findMinStartDateByAcademicYearId(yearId)).thenReturn(Optional.empty());
    when(academicYearRepository.existsOverlappingDates(request.startDate(), request.endDate(), yearId))
        .thenReturn(false);
    doAnswer(invocation -> {
      year.setStartDate(request.startDate());
      year.setEndDate(request.endDate());
      return null;
    }).when(academicYearMapper).updateEntityFromRequest(request, year);
    when(academicYearRepository.save(any(AcademicYear.class))).thenReturn(year);

    Long resultId = academicYearService.updateAcademicYear(yearId, request);

    assertEquals(yearId, resultId);
    verify(academicYearRepository).save(year);
    verify(accreditedPromotionService)
        .syncDatesWithAcademicYear(yearId, request.startDate(), request.endDate());
    verifyNoInteractions(examSessionRepository);
  }

  @Test
  @DisplayName("Should allow shrinking year end date independently of exam session dates")
  void updateAcademicYear_allowsShrinkingEndDateWithoutCheckingExamSessions() {
    Long yearId = 1L;
    AcademicYear year = AcademicYear.builder()
        .id(yearId)
        .label("2027-2028")
        .startDate(LocalDate.of(2027, 9, 1))
        .endDate(LocalDate.of(2028, 6, 30))
        .status(YearStatus.PLANNED)
        .isLocked(false)
        .build();

    AcademicYearRequest request = new AcademicYearRequest(
        "2027-2028",
        LocalDate.of(2027, 9, 1),
        LocalDate.of(2028, 6, 10)
    );

    when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
    when(periodRepository.findMaxEndDateByAcademicYearId(yearId)).thenReturn(Optional.empty());
    when(holidayRepository.findMaxEndDateByAcademicYearId(yearId)).thenReturn(Optional.empty());
    when(academicYearRepository.existsOverlappingDates(request.startDate(), request.endDate(), yearId))
        .thenReturn(false);
    doAnswer(invocation -> {
      year.setStartDate(request.startDate());
      year.setEndDate(request.endDate());
      return null;
    }).when(academicYearMapper).updateEntityFromRequest(request, year);
    when(academicYearRepository.save(any(AcademicYear.class))).thenReturn(year);

    Long resultId = academicYearService.updateAcademicYear(yearId, request);

    assertEquals(yearId, resultId);
    verify(academicYearRepository).save(year);
    verify(accreditedPromotionService)
        .syncDatesWithAcademicYear(yearId, request.startDate(), request.endDate());
    verifyNoInteractions(examSessionRepository);
  }
}
