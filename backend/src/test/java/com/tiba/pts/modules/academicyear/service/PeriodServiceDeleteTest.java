package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.mapper.PeriodMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.domain.event.BeforePeriodDeleteEvent;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PeriodServiceDeleteTest {

  @Mock
  private PeriodRepository periodRepository;

  @Mock
  private AcademicYearRepository academicYearRepository;

  @Mock
  private PeriodMapper periodMapper;

  @Mock
  private PromotionRepository promotionRepository;

  @Mock
  private ExamSessionRepository examSessionRepository;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  @InjectMocks
  private PeriodService periodService;

  @Test
  @DisplayName("Should successfully delete period and decrement orderIndex of subsequent periods")
  void deletePeriod_success() {
    Long periodId = 2L;
    Long yearId = 10L;

    AcademicYear year = AcademicYear.builder()
        .id(yearId)
        .status(YearStatus.PLANNED)
        .isLocked(false)
        .build();

    Period firstPeriod = Period.builder()
        .id(1L)
        .orderIndex(1)
        .isLocked(false)
        .academicYear(year)
        .build();

    Period periodToDelete = Period.builder()
        .id(periodId)
        .orderIndex(2)
        .isLocked(false)
        .academicYear(year)
        .build();

    Period subsequentPeriod = Period.builder()
        .id(3L)
        .orderIndex(3)
        .isLocked(false)
        .academicYear(year)
        .build();

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(periodToDelete));
    when(examSessionRepository.existsByPeriodId(periodId)).thenReturn(false);
    when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(yearId))
        .thenReturn(List.of(firstPeriod, subsequentPeriod));

    periodService.deletePeriod(periodId);

    verify(eventPublisher).publishEvent(new BeforePeriodDeleteEvent(periodId));
    verify(periodRepository).delete(periodToDelete);
    verify(periodRepository).flush();
    assertEquals(1, firstPeriod.getOrderIndex());
    assertEquals(2, subsequentPeriod.getOrderIndex());
    verify(periodRepository).saveAll(List.of(firstPeriod, subsequentPeriod));
  }

  @Test
  @DisplayName("Should throw ResourceNotFoundException when period not found")
  void deletePeriod_notFound() {
    Long periodId = 99L;
    when(periodRepository.findById(periodId)).thenReturn(Optional.empty());

    ResourceNotFoundException ex = assertThrows(
        ResourceNotFoundException.class,
        () -> periodService.deletePeriod(periodId)
    );

    assertEquals("ACADEMIC_PERIOD_NOT_FOUND", ex.getMessage());
    verify(periodRepository, never()).delete(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when period is locked")
  void deletePeriod_locked() {
    Long periodId = 1L;
    Period period = Period.builder()
        .id(periodId)
        .isLocked(true)
        .build();

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> periodService.deletePeriod(periodId)
    );

    assertEquals("PERIOD_CANNOT_DELETE_LOCKED", ex.getMessage());
    verify(periodRepository, never()).delete(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when parent year is locked")
  void deletePeriod_lockedYear() {
    Long periodId = 1L;
    AcademicYear year = AcademicYear.builder()
        .id(10L)
        .isLocked(true)
        .build();

    Period period = Period.builder()
        .id(periodId)
        .isLocked(false)
        .academicYear(year)
        .build();

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> periodService.deletePeriod(periodId)
    );

    assertEquals("PERIOD_CANNOT_DELETE_LOCKED", ex.getMessage());
    verify(periodRepository, never()).delete(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when period has sessions attached")
  void deletePeriod_hasSessions() {
    Long periodId = 1L;
    AcademicYear year = AcademicYear.builder()
        .id(10L)
        .status(YearStatus.PLANNED)
        .isLocked(false)
        .build();

    Period period = Period.builder()
        .id(periodId)
        .isLocked(false)
        .academicYear(year)
        .build();

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
    when(examSessionRepository.existsByPeriodId(periodId)).thenReturn(true);

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> periodService.deletePeriod(periodId)
    );

    assertEquals("PERIOD_CANNOT_BE_DELETED_HAS_EXAM_SESSIONS", ex.getMessage());
    verify(periodRepository, never()).delete(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException with PERIOD_CANNOT_DELETE_IN_USE on DataIntegrityViolationException")
  void deletePeriod_inUse() {
    Long periodId = 1L;
    AcademicYear year = AcademicYear.builder()
        .id(10L)
        .isLocked(false)
        .build();

    Period period = Period.builder()
        .id(periodId)
        .orderIndex(1)
        .isLocked(false)
        .academicYear(year)
        .build();

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
    when(examSessionRepository.existsByPeriodId(periodId)).thenReturn(false);
    doThrow(new DataIntegrityViolationException("Foreign key violation"))
        .when(periodRepository)
        .flush();

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> periodService.deletePeriod(periodId)
    );

    assertEquals("PERIOD_CANNOT_DELETE_IN_USE", ex.getMessage());
    verify(periodRepository).delete(period);
    verify(periodRepository).flush();
    verify(periodRepository, never()).saveAll(any());
  }
}
