package com.tiba.pts.modules.specialty.controller;

import com.tiba.pts.core.exception.GlobalExceptionHandler;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.dto.response.TrainingResponse;
import com.tiba.pts.modules.specialty.service.TrainingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TrainingControllerTest {

  private MockMvc mockMvc;

  @Mock private TrainingService trainingService;

  @InjectMocks private TrainingController trainingController;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(trainingController)
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();
  }

  @Test
  void getDraftAndActiveTrainingsByLevel_whenFound_shouldReturn200WithDraftAndActive()
      throws Exception {
    TrainingResponse draftTraining =
        TrainingResponse.builder()
            .id(10L)
            .specialtyLabel("Génie Logiciel")
            .status(TrainingStatus.DRAFT)
            .build();
    TrainingResponse activeTraining =
        TrainingResponse.builder()
            .id(11L)
            .specialtyLabel("Réseaux")
            .status(TrainingStatus.ACTIVE)
            .build();

    List<TrainingStatus> expectedStatuses = List.of(TrainingStatus.DRAFT, TrainingStatus.ACTIVE);
    when(trainingService.getTrainingsByLevelAndStatuses(1L, expectedStatuses))
        .thenReturn(List.of(draftTraining, activeTraining));

    mockMvc
        .perform(get("/api/v1/trainings/level/{levelId}/draft-active", 1L))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SPECIALTY_TRAINING_DRAFT_ACTIVE_BY_LEVEL_RETRIEVED"))
        .andExpect(jsonPath("$.data[0].id").value(10))
        .andExpect(jsonPath("$.data[0].status").value("DRAFT"))
        .andExpect(jsonPath("$.data[1].id").value(11))
        .andExpect(jsonPath("$.data[1].status").value("ACTIVE"));

    verify(trainingService).getTrainingsByLevelAndStatuses(1L, expectedStatuses);
  }

  @Test
  void getDraftAndActiveTrainingsByLevel_whenLevelNotFound_shouldReturn404() throws Exception {
    List<TrainingStatus> expectedStatuses = List.of(TrainingStatus.DRAFT, TrainingStatus.ACTIVE);
    when(trainingService.getTrainingsByLevelAndStatuses(999L, expectedStatuses))
        .thenThrow(new ResourceNotFoundException("SPECIALTY_LEVEL_NOT_FOUND"));

    mockMvc
        .perform(get("/api/v1/trainings/level/{levelId}/draft-active", 999L))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("SPECIALTY_LEVEL_NOT_FOUND"));
  }

  @Test
  void getOngoingTrainingsByLevel_shouldKeepDraftActiveAndSuspendedStatuses() throws Exception {
    TrainingResponse suspendedTraining =
        TrainingResponse.builder()
            .id(12L)
            .specialtyLabel("Sécurité")
            .status(TrainingStatus.SUSPENDED)
            .build();

    List<TrainingStatus> expectedStatuses =
        List.of(TrainingStatus.DRAFT, TrainingStatus.ACTIVE, TrainingStatus.SUSPENDED);
    when(trainingService.getTrainingsByLevelAndStatuses(1L, expectedStatuses))
        .thenReturn(List.of(suspendedTraining));

    mockMvc
        .perform(get("/api/v1/trainings/level/{levelId}/ongoing", 1L))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SPECIALTY_TRAINING_BY_LEVEL_RETRIEVED"))
        .andExpect(jsonPath("$.data[0].status").value("SUSPENDED"));

    verify(trainingService).getTrainingsByLevelAndStatuses(1L, expectedStatuses);
  }
}
