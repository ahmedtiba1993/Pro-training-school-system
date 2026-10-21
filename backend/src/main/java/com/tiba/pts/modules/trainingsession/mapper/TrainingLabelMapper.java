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

    String levelCode =
        (training.getLevel() != null && training.getLevel().getCode() != null)
            ? training.getLevel().getCode().trim()
            : "";

    String specialtyCode =
        (training.getSpecialty() != null && training.getSpecialty().getCode() != null)
            ? training.getSpecialty().getCode().trim()
            : "";

    String result = (levelCode + " " + specialtyCode).trim();
    return result.isEmpty() ? null : result;
  }
}
