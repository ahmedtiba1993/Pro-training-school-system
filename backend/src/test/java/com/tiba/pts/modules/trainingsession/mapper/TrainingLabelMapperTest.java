package com.tiba.pts.modules.trainingsession.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.tiba.pts.modules.specialty.domain.entity.Level;
import com.tiba.pts.modules.specialty.domain.entity.Specialty;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrainingLabelMapperTest {

  private TrainingLabelMapper mapper;

  @BeforeEach
  void setUp() {
    mapper = new TrainingLabelMapper();
  }

  @Test
  @DisplayName("Should return null when training is null")
  void mapTrainingLabel_shouldReturnNull_whenTrainingIsNull() {
    String label = mapper.mapTrainingLabel(null);
    assertThat(label).isNull();
  }

  @Test
  @DisplayName("Should return concatenated level and specialty codes when both are present")
  void mapTrainingLabel_shouldReturnConcatenatedCodes_whenBothPresent() {
    Level level = Level.builder().code("BTS").build();
    Specialty specialty = Specialty.builder().code("INFO").build();
    Training training = Training.builder().level(level).specialty(specialty).build();

    String label = mapper.mapTrainingLabel(training);

    assertThat(label).isEqualTo("BTS INFO");
  }

  @Test
  @DisplayName("Should trim and concatenate properly when codes have spaces")
  void mapTrainingLabel_shouldTrimAndConcatenate() {
    Level level = Level.builder().code("  BTS  ").build();
    Specialty specialty = Specialty.builder().code("  INFO  ").build();
    Training training = Training.builder().level(level).specialty(specialty).build();

    String label = mapper.mapTrainingLabel(training);

    assertThat(label).isEqualTo("BTS INFO");
  }

  @Test
  @DisplayName("Should safely return level code without NPE when specialty is null")
  void mapTrainingLabel_shouldReturnLevelOnly_whenSpecialtyIsNull() {
    Level level = Level.builder().code("BTP").build();
    Training training = Training.builder().level(level).specialty(null).build();

    String label = mapper.mapTrainingLabel(training);

    assertThat(label).isEqualTo("BTP");
  }

  @Test
  @DisplayName("Should safely return specialty code without NPE when level is null")
  void mapTrainingLabel_shouldReturnSpecialtyOnly_whenLevelIsNull() {
    Specialty specialty = Specialty.builder().code("GESTION").build();
    Training training = Training.builder().level(null).specialty(specialty).build();

    String label = mapper.mapTrainingLabel(training);

    assertThat(label).isEqualTo("GESTION");
  }

  @Test
  @DisplayName("Should return level only when specialty code is null")
  void mapTrainingLabel_shouldReturnLevelOnly_whenSpecialtyCodeIsNull() {
    Level level = Level.builder().code("CAP").build();
    Specialty specialty = Specialty.builder().code(null).build();
    Training training = Training.builder().level(level).specialty(specialty).build();

    String label = mapper.mapTrainingLabel(training);

    assertThat(label).isEqualTo("CAP");
  }

  @Test
  @DisplayName("Should return specialty only when level code is null")
  void mapTrainingLabel_shouldReturnSpecialtyOnly_whenLevelCodeIsNull() {
    Level level = Level.builder().code(null).build();
    Specialty specialty = Specialty.builder().code("MECANIQUE").build();
    Training training = Training.builder().level(level).specialty(specialty).build();

    String label = mapper.mapTrainingLabel(training);

    assertThat(label).isEqualTo("MECANIQUE");
  }

  @Test
  @DisplayName("Should return null when both level and specialty are null")
  void mapTrainingLabel_shouldReturnNull_whenBothAreNull() {
    Training training = Training.builder().level(null).specialty(null).build();

    String label = mapper.mapTrainingLabel(training);

    assertThat(label).isNull();
  }

  @Test
  @DisplayName("Should return null when both codes are blank")
  void mapTrainingLabel_shouldReturnNull_whenBothCodesAreBlank() {
    Level level = Level.builder().code("   ").build();
    Specialty specialty = Specialty.builder().code("   ").build();
    Training training = Training.builder().level(level).specialty(specialty).build();

    String label = mapper.mapTrainingLabel(training);

    assertThat(label).isNull();
  }
}
