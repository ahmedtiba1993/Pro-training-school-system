package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.service.CodeSequenceService;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
public class PromotionCodeGenerator {

  private static final int MAX_SCOPE_KEY_LENGTH = 64;
  private static final DateTimeFormatter SESSION_DATE_FORMAT = DateTimeFormatter.ofPattern("yyMM");

  private final CodeSequenceService codeSequenceService;
  private final PromotionRepository promotionRepository;

  public String generateAccreditedCode(Training training, AcademicYear academicYear) {
    String label = academicYear.getLabel();
    if (label == null || !label.matches("^\\d{4}-\\d{4}$")) {
      throw new BusinessValidationException("SESSION_ACADEMIC_YEAR_INVALID_LABEL_FORMAT");
    }

    String[] parts = label.split("-");
    String yy1 = parts[0].substring(parts[0].length() - 2);
    String yy2 = parts[1].substring(parts[1].length() - 2);
    String yearSuffix = yy1 + yy2;

    String trainingCode = training.getCode().trim().toUpperCase();
    String baseCode = String.format("%s-%s", trainingCode, yearSuffix);
    String scopeKey = buildScopeKey(baseCode);

    long seq = codeSequenceService.nextValue(scopeKey);
    String generatedCode = formatAccreditedCode(baseCode, seq);

    while (promotionRepository.existsByCodeIgnoreCase(generatedCode)) {
      seq = codeSequenceService.nextValue(scopeKey);
      generatedCode = formatAccreditedCode(baseCode, seq);
    }

    return generatedCode;
  }

  private String formatAccreditedCode(String baseCode, long seq) {
    return seq == 1L ? baseCode : String.format("%s-R%02d", baseCode, seq - 1L);
  }

  public String generateSessionCode(Training training, LocalDate startDate) {
    String trainingCode = training.getCode().trim().toUpperCase();
    String dateSuffix = startDate.format(SESSION_DATE_FORMAT);
    String baseCodePrefix = String.format("%s-%s-S", trainingCode, dateSuffix);

    return nextAvailableCode(baseCodePrefix);
  }

  private String nextAvailableCode(String baseCodePrefix) {
    String scopeKey = buildScopeKey(baseCodePrefix);
    long seq = codeSequenceService.nextValue(scopeKey);
    String generatedCode = String.format("%s%02d", baseCodePrefix, seq);

    while (promotionRepository.existsByCodeIgnoreCase(generatedCode)) {
      seq = codeSequenceService.nextValue(scopeKey);
      generatedCode = String.format("%s%02d", baseCodePrefix, seq);
    }

    return generatedCode;
  }

  private String buildScopeKey(String baseCodePrefix) {
    String raw = "PROMO:" + baseCodePrefix;
    if (raw.length() <= MAX_SCOPE_KEY_LENGTH) {
      return raw;
    }
    String hash = Integer.toHexString(raw.hashCode());
    int maxPrefixLen = MAX_SCOPE_KEY_LENGTH - ("PROMO:" + hash + ":").length();
    return "PROMO:" + hash + ":" + baseCodePrefix.substring(0, Math.max(0, maxPrefixLen));
  }
}
