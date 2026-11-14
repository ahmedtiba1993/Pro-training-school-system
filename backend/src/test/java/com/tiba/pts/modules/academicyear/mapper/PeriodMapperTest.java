package com.tiba.pts.modules.academicyear.mapper;

import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.dto.response.DefaultPeriodResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PeriodMapperTest {

  private PeriodMapper mapper;

  @BeforeEach
  void setUp() {
    mapper = new PeriodMapperImpl();
  }

  @Test
  @DisplayName("toDefaultResponse should map Period to immutable DefaultPeriodResponse record")
  void toDefaultResponse_shouldMapCorrectly() {
    Period period = Period.builder()
        .id(42L)
        .label("Semestre 1")
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 1, 31))
        .orderIndex(1)
        .isLocked(false)
        .build();

    DefaultPeriodResponse response = mapper.toDefaultResponse(period);

    assertNotNull(response);
    assertEquals(42L, response.id());
    assertEquals("Semestre 1", response.label());
  }

  @Test
  @DisplayName("toDefaultResponse should return null when input is null")
  void toDefaultResponse_shouldReturnNull_whenEntityIsNull() {
    assertNull(mapper.toDefaultResponse(null));
  }

  @Test
  @DisplayName("toDefaultResponseList should map list of Period entities to list of DefaultPeriodResponse records")
  void toDefaultResponseList_shouldMapListCorrectly() {
    Period p1 = Period.builder().id(1L).label("Trimestre 1").build();
    Period p2 = Period.builder().id(2L).label("Trimestre 2").build();

    List<DefaultPeriodResponse> responses = mapper.toDefaultResponseList(List.of(p1, p2));

    assertNotNull(responses);
    assertEquals(2, responses.size());
    assertEquals(1L, responses.get(0).id());
    assertEquals("Trimestre 1", responses.get(0).label());
    assertEquals(2L, responses.get(1).id());
    assertEquals("Trimestre 2", responses.get(1).label());
  }
}
