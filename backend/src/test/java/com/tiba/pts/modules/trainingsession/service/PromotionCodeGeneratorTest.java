package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.service.CodeSequenceService;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromotionCodeGeneratorTest {

  @Mock private CodeSequenceService codeSequenceService;
  @Mock private PromotionRepository promotionRepository;

  @InjectMocks private PromotionCodeGenerator generator;

  @Test
  void generateAccreditedCode_shouldGenerateBaseCodeWithoutSuffixOnFirstCreation() {
    Training training = Training.builder().code("  bts-info ").build();
    AcademicYear year = AcademicYear.builder().label("2025-2026").build();

    when(codeSequenceService.nextValue("PROMO:BTS-INFO-2526")).thenReturn(1L);
    when(promotionRepository.existsByCodeIgnoreCase("BTS-INFO-2526")).thenReturn(false);

    String code = generator.generateAccreditedCode(training, year);

    assertThat(code).isEqualTo("BTS-INFO-2526");
    verify(codeSequenceService).nextValue("PROMO:BTS-INFO-2526");
  }

  @Test
  void generateAccreditedCode_shouldUseRetrySuffixWhenBaseCodeAlreadyExists() {
    Training training = Training.builder().code("  bts-info ").build();
    AcademicYear year = AcademicYear.builder().label("2025-2026").build();

    when(codeSequenceService.nextValue("PROMO:BTS-INFO-2526")).thenReturn(1L, 2L);
    when(promotionRepository.existsByCodeIgnoreCase("BTS-INFO-2526")).thenReturn(true);
    when(promotionRepository.existsByCodeIgnoreCase("BTS-INFO-2526-R01")).thenReturn(false);

    String code = generator.generateAccreditedCode(training, year);

    assertThat(code).isEqualTo("BTS-INFO-2526-R01");
    verify(codeSequenceService, times(2)).nextValue("PROMO:BTS-INFO-2526");
  }

  @Test
  void generateAccreditedCode_shouldThrowWhenYearLabelInvalid() {
    Training training = Training.builder().code("BTS").build();
    AcademicYear year = AcademicYear.builder().label("2025/2026").build();

    assertThatThrownBy(() -> generator.generateAccreditedCode(training, year))
        .isInstanceOf(BusinessValidationException.class)
        .hasMessage("SESSION_ACADEMIC_YEAR_INVALID_LABEL_FORMAT");
  }

  @Test
  void generateSessionCode_shouldBoundScopeKeyTo64Chars() {
    String longCode = "A".repeat(70);
    Training training = Training.builder().code(longCode).build();
    when(codeSequenceService.nextValue(anyString())).thenReturn(1L);
    when(promotionRepository.existsByCodeIgnoreCase(anyString())).thenReturn(false);

    String code = generator.generateSessionCode(training, LocalDate.of(2026, 10, 1));

    assertThat(code).endsWith("-2610-S01");
    verify(codeSequenceService).nextValue(org.mockito.ArgumentMatchers.argThat(k -> k.length() <= 64));
  }
}
