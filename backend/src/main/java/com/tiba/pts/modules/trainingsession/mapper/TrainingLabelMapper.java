package com.tiba.pts.modules.trainingsession.mapper;

import com.tiba.pts.modules.specialty.domain.entity.Training;
import org.springframework.stereotype.Component;

@Component
public class TrainingLabelMapper {

  /**
   * Safely concatenates the level code and specialty code.
   * Example: "BTS" + " " + "INFO" -> "BTS INFO".
   */
  public String mapTrainingLabel(Training training) {
    if (training == null) {
      return null;
    }

    String levelCode = training.getLevel() != null ? training.getLevel().getCode() : null;
    String specialtyCode =
        training.getSpecialty() != null ? training.getSpecialty().getCode() : null;

    return mapTrainingLabel(levelCode, specialtyCode);
  }

  /**
   * Safely concatenates raw level and specialty codes.
   * Example: "BTS" + " " + "INFO" -> "BTS INFO".
   */
  public String mapTrainingLabel(String levelCode, String specialtyCode) {
    String cleanedLevelCode = levelCode != null ? levelCode.trim() : "";
    String cleanedSpecialtyCode = specialtyCode != null ? specialtyCode.trim() : "";

    String result = (cleanedLevelCode + " " + cleanedSpecialtyCode).trim();
    return result.isEmpty() ? null : result;
  }
}
