package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.dto.response.AcademicYearResponse;
import com.tiba.pts.modules.academicyear.mapper.AcademicYearMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.HolidayRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.trainingsession.service.AccreditedPromotionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AcademicYearServicePaginationTest {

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
  @DisplayName("Should use requested page and size when values are within valid bounds")
  void getAllPaged_normalBounds() {
    Page<AcademicYear> emptyPage = new PageImpl<>(Collections.emptyList());
    when(academicYearRepository.findAll(any(Pageable.class))).thenReturn(emptyPage);

    PageResponse<AcademicYearResponse> response = academicYearService.getAllPaged(2, 25);

    assertNotNull(response);
    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(academicYearRepository).findAll(captor.capture());
    Pageable usedPageable = captor.getValue();
    assertEquals(2, usedPageable.getPageNumber());
    assertEquals(25, usedPageable.getPageSize());
  }

  @Test
  @DisplayName("Should clamp negative page to 0 without throwing IllegalArgumentException")
  void getAllPaged_clampsNegativePage() {
    Page<AcademicYear> emptyPage = new PageImpl<>(Collections.emptyList());
    when(academicYearRepository.findAll(any(Pageable.class))).thenReturn(emptyPage);

    PageResponse<AcademicYearResponse> response = academicYearService.getAllPaged(-3, 15);

    assertNotNull(response);
    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(academicYearRepository).findAll(captor.capture());
    Pageable usedPageable = captor.getValue();
    assertEquals(0, usedPageable.getPageNumber());
    assertEquals(15, usedPageable.getPageSize());
  }

  @Test
  @DisplayName("Should clamp size <= 0 to default 10 without throwing IllegalArgumentException")
  void getAllPaged_clampsZeroOrNegativeSize() {
    Page<AcademicYear> emptyPage = new PageImpl<>(Collections.emptyList());
    when(academicYearRepository.findAll(any(Pageable.class))).thenReturn(emptyPage);

    PageResponse<AcademicYearResponse> response = academicYearService.getAllPaged(0, 0);

    assertNotNull(response);
    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(academicYearRepository).findAll(captor.capture());
    Pageable usedPageable = captor.getValue();
    assertEquals(0, usedPageable.getPageNumber());
    assertEquals(10, usedPageable.getPageSize());
  }

  @Test
  @DisplayName("Should clamp excessively large size to maximum 100 to prevent DoS memory exhaustion")
  void getAllPaged_clampsExcessiveSizeTo100() {
    Page<AcademicYear> emptyPage = new PageImpl<>(Collections.emptyList());
    when(academicYearRepository.findAll(any(Pageable.class))).thenReturn(emptyPage);

    PageResponse<AcademicYearResponse> response = academicYearService.getAllPaged(0, 50000);

    assertNotNull(response);
    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(academicYearRepository).findAll(captor.capture());
    Pageable usedPageable = captor.getValue();
    assertEquals(0, usedPageable.getPageNumber());
    assertEquals(100, usedPageable.getPageSize());
  }
}
