package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AcademicYearService Update Validations Tests")
class AcademicYearUpdateValidationTest {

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

  @Nested
  @DisplayName("Early Exit: When nothing changed")
  class EarlyExitTests {

    @Test
    @DisplayName("Should return ID immediately without saving or querying DB when no fields changed")
    void update_whenNoChanges_returnsIdImmediately() {
      Long yearId = 1L;
      AcademicYear year = AcademicYear.builder()
          .id(yearId)
          .label("2027-2028")
          .startDate(LocalDate.of(2027, 9, 1))
          .endDate(LocalDate.of(2028, 6, 30))
          .status(YearStatus.IN_PROGRESS)
          .isLocked(false)
          .build();

      AcademicYearRequest request = new AcademicYearRequest(
          "2027-2028",
          LocalDate.of(2027, 9, 1),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      Long resultId = academicYearService.updateAcademicYear(yearId, request);

      assertEquals(yearId, resultId);
      verify(academicYearRepository, never()).save(any());
      verify(academicYearMapper, never()).updateEntityFromRequest(any(), any());
    }
  }

  @Nested
  @DisplayName("Status Validation: Cannot update when CLOSING or COMPLETED")
  class StatusValidationTests {

    @Test
    @DisplayName("Should throw UPDATE_FORBIDDEN_FOR_CURRENT_STATUS when status is CLOSING")
    void update_whenStatusIsClosing_throwsException() {
      Long yearId = 1L;
      AcademicYear year = AcademicYear.builder()
          .id(yearId)
          .label("2027-2028")
          .startDate(LocalDate.of(2027, 9, 1))
          .endDate(LocalDate.of(2028, 6, 30))
          .status(YearStatus.CLOSING)
          .isLocked(false)
          .build();

      AcademicYearRequest request = new AcademicYearRequest(
          "2027-2028",
          LocalDate.of(2027, 9, 1),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      BusinessValidationException ex = assertThrows(
          BusinessValidationException.class,
          () -> academicYearService.updateAcademicYear(yearId, request)
      );

      assertEquals("UPDATE_FORBIDDEN_FOR_CURRENT_STATUS", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw UPDATE_FORBIDDEN_FOR_CURRENT_STATUS when status is COMPLETED")
    void update_whenStatusIsCompleted_throwsException() {
      Long yearId = 1L;
      AcademicYear year = AcademicYear.builder()
          .id(yearId)
          .label("2027-2028")
          .startDate(LocalDate.of(2027, 9, 1))
          .endDate(LocalDate.of(2028, 6, 30))
          .status(YearStatus.COMPLETED)
          .isLocked(false)
          .build();

      AcademicYearRequest request = new AcademicYearRequest(
          "2027-2028",
          LocalDate.of(2027, 9, 1),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      BusinessValidationException ex = assertThrows(
          BusinessValidationException.class,
          () -> academicYearService.updateAcademicYear(yearId, request)
      );

      assertEquals("UPDATE_FORBIDDEN_FOR_CURRENT_STATUS", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }
  }

  @Nested
  @DisplayName("Label Validation: Rules on label changes")
  class LabelModificationTests {

    @Test
    @DisplayName("Should throw LABEL_NOT_MODIFIABLE_WHEN_ENROLLMENT when status is ENROLLMENT and label changes")
    void update_whenEnrollmentAndLabelChanges_throwsException() {
      Long yearId = 1L;
      AcademicYear year = AcademicYear.builder()
          .id(yearId)
          .label("2027-2028")
          .startDate(LocalDate.of(2027, 9, 1))
          .endDate(LocalDate.of(2028, 6, 30))
          .status(YearStatus.ENROLLMENT)
          .isLocked(false)
          .build();

      AcademicYearRequest request = new AcademicYearRequest(
          "2028-2029",
          LocalDate.of(2027, 9, 1),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      BusinessValidationException ex = assertThrows(
          BusinessValidationException.class,
          () -> academicYearService.updateAcademicYear(yearId, request)
      );

      assertEquals("LABEL_NOT_MODIFIABLE_WHEN_ENROLLMENT", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw LABEL_NOT_MODIFIABLE_WHEN_IN_PROGRESS when status is IN_PROGRESS and label changes")
    void update_whenInProgressAndLabelChanges_throwsException() {
      Long yearId = 1L;
      AcademicYear year = AcademicYear.builder()
          .id(yearId)
          .label("2027-2028")
          .startDate(LocalDate.of(2027, 9, 1))
          .endDate(LocalDate.of(2028, 6, 30))
          .status(YearStatus.IN_PROGRESS)
          .isLocked(false)
          .build();

      AcademicYearRequest request = new AcademicYearRequest(
          "2028-2029",
          LocalDate.of(2027, 9, 1),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      BusinessValidationException ex = assertThrows(
          BusinessValidationException.class,
          () -> academicYearService.updateAcademicYear(yearId, request)
      );

      assertEquals("LABEL_NOT_MODIFIABLE_WHEN_IN_PROGRESS", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw ACADEMIC_YEAR_LABEL_ALREADY_EXISTS when status is PLANNED and label is already taken")
    void update_whenPlannedAndLabelAlreadyExists_throwsException() {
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
          "2028-2029",
          LocalDate.of(2027, 9, 1),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(academicYearRepository.existsByLabelIgnoreCase("2028-2029")).thenReturn(true);

      EntityAlreadyExistsException ex = assertThrows(
          EntityAlreadyExistsException.class,
          () -> academicYearService.updateAcademicYear(yearId, request)
      );

      assertEquals("ACADEMIC_YEAR_LABEL_ALREADY_EXISTS", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should allow label modification when status is PLANNED and label is unique")
    void update_whenPlannedAndLabelChanges_allowed() {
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
          "2028-2029",
          LocalDate.of(2027, 9, 1),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(academicYearRepository.existsByLabelIgnoreCase("2028-2029")).thenReturn(false);
      when(academicYearRepository.save(any(AcademicYear.class))).thenReturn(year);

      academicYearService.updateAcademicYear(yearId, request);

      verify(academicYearRepository).save(year);
    }
  }

  @Nested
  @DisplayName("Dates Validation: Rules on date changes")
  class DatesModificationTests {

    @Test
    @DisplayName("Should throw START_DATE_NOT_MODIFIABLE_WHEN_IN_PROGRESS when status is IN_PROGRESS and startDate changes")
    void update_whenInProgressAndStartDateChanges_throwsException() {
      Long yearId = 1L;
      AcademicYear year = AcademicYear.builder()
          .id(yearId)
          .label("2027-2028")
          .startDate(LocalDate.of(2027, 9, 1))
          .endDate(LocalDate.of(2028, 6, 30))
          .status(YearStatus.IN_PROGRESS)
          .isLocked(false)
          .build();

      AcademicYearRequest request = new AcademicYearRequest(
          "2027-2028",
          LocalDate.of(2027, 9, 15),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      BusinessValidationException ex = assertThrows(
          BusinessValidationException.class,
          () -> academicYearService.updateAcademicYear(yearId, request)
      );

      assertEquals("START_DATE_NOT_MODIFIABLE_WHEN_IN_PROGRESS", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should allow update when endDate is in the past")
    void update_whenEndDateInPast_allowed() {
      Long yearId = 1L;
      LocalDate yesterday = LocalDate.now().minusDays(1);
      LocalDate startDate = yesterday.minusMonths(8);
      int startYear = startDate.getYear();
      int endYear = startYear + 1;
      String label = startYear + "-" + endYear;

      AcademicYear year = AcademicYear.builder()
          .id(yearId)
          .label(label)
          .startDate(startDate)
          .endDate(LocalDate.now().plusMonths(2))
          .status(YearStatus.IN_PROGRESS)
          .isLocked(false)
          .build();

      AcademicYearRequest request = new AcademicYearRequest(
          label,
          startDate,
          yesterday
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(periodRepository.findMaxEndDateByAcademicYearId(yearId)).thenReturn(Optional.empty());
      when(holidayRepository.findMaxEndDateByAcademicYearId(yearId)).thenReturn(Optional.empty());
      when(academicYearRepository.existsOverlappingDates(request.startDate(), request.endDate(), yearId))
          .thenReturn(false);
      doAnswer(invocation -> {
        year.setEndDate(request.endDate());
        return null;
      }).when(academicYearMapper).updateEntityFromRequest(request, year);
      when(academicYearRepository.save(any(AcademicYear.class))).thenReturn(year);

      Long resultId = academicYearService.updateAcademicYear(yearId, request);

      assertEquals(yearId, resultId);
      verify(academicYearRepository).save(year);
      verify(accreditedPromotionService)
          .syncDatesWithAcademicYear(yearId, request.startDate(), request.endDate());
    }

    @Test
    @DisplayName("Should throw ACADEMIC_YEAR_DATES_OVERLAP when new dates overlap another year")
    void update_whenDatesOverlap_throwsException() {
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
          LocalDate.of(2027, 8, 15),
          LocalDate.of(2028, 6, 30)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(academicYearRepository.existsOverlappingDates(request.startDate(), request.endDate(), yearId))
          .thenReturn(true);

      EntityAlreadyExistsException ex = assertThrows(
          EntityAlreadyExistsException.class,
          () -> academicYearService.updateAcademicYear(yearId, request)
      );

      assertEquals("ACADEMIC_YEAR_DATES_OVERLAP", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should allow update when dates are valid and do not overlap")
    void update_whenDatesValid_allowed() {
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
          LocalDate.of(2028, 7, 15)
      );

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(academicYearRepository.existsOverlappingDates(request.startDate(), request.endDate(), yearId))
          .thenReturn(false);
      doAnswer(invocation -> {
        year.setEndDate(request.endDate());
        return null;
      }).when(academicYearMapper).updateEntityFromRequest(request, year);
      when(academicYearRepository.save(any(AcademicYear.class))).thenReturn(year);

      academicYearService.updateAcademicYear(yearId, request);

      verify(academicYearRepository).save(year);
      verify(accreditedPromotionService).syncDatesWithAcademicYear(yearId, request.startDate(), request.endDate());
    }
  }
}
