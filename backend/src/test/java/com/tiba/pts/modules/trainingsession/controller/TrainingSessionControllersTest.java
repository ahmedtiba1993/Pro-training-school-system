package com.tiba.pts.modules.trainingsession.controller;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.GlobalExceptionHandler;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.response.AccreditedPromotionResponse;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionStatisticsResponse;
import com.tiba.pts.modules.trainingsession.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class TrainingSessionControllersTest {

  @Mock private PromotionService promotionService;
  @Mock private AccreditedPromotionService accreditedService;
  @Mock private AcceleratedPromotionService acceleratedService;
  @Mock private ContinuousPromotionService continuousService;
  @Mock private PromotionSubjectService promotionSubjectService;

  private MockMvc buildMvc(Object controller) {
    return MockMvcBuilders.standaloneSetup(controller)
        .setControllerAdvice(new GlobalExceptionHandler())
        .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
        .build();
  }

  @Test
  void promotionStatistics_shouldReturn200() throws Exception {
    MockMvc mvc = buildMvc(new PromotionController(promotionService));
    when(promotionService.getStatistics(null))
        .thenReturn(new PromotionStatisticsResponse(1, 2, 3, 4, 50));

    mvc.perform(get("/api/v1/promotions/statistics"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SESSION_PROMOTION_STATISTICS_RETRIEVED"))
        .andExpect(jsonPath("$.data.totalEnrollments").value(50));
  }

  @Test
  void accreditedEndpoints_shouldHandlePaginationValidationAnd404() throws Exception {
    MockMvc mvc = buildMvc(new AccreditedPromotionController(accreditedService));

    PageResponse<AccreditedPromotionResponse> page =
        PageResponse.of(new PageImpl<AccreditedPromotionResponse>(List.of()), r -> r);
    when(accreditedService.getAllPaged(any(Pageable.class))).thenReturn(page);

    mvc.perform(get("/api/v1/promotions/accredited?page=0&size=5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("SESSION_ACCREDITED_PROMOTIONS_RETRIEVED"));

    verify(accreditedService).getAllPaged(any(Pageable.class));

    when(accreditedService.getById(99L))
        .thenThrow(new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));

    mvc.perform(get("/api/v1/promotions/accredited/99"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errorCode").value("ERR_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("SESSION_PROMOTION_NOT_FOUND"));

    mvc.perform(
            put("/api/v1/promotions/accredited/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "   ",
                      "registrationOpeningDate": "2026-06-01",
                      "registrationDeadline": "2026-05-01",
                      "registrationFee": -1,
                      "tuitionFee": 1000,
                      "capacity": 0
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void acceleratedCreate_shouldReturn201() throws Exception {
    MockMvc mvc = buildMvc(new AcceleratedPromotionController(acceleratedService));
    when(acceleratedService.create(any())).thenReturn(42L);

    mvc.perform(
            post("/api/v1/promotions/accelerated")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Java Bootcamp",
                      "registrationOpeningDate": "2026-08-01",
                      "registrationDeadline": "2026-09-20",
                      "startDate": "2026-10-01",
                      "endDate": "2026-12-30",
                      "registrationFee": 100,
                      "tuitionFee": 1200,
                      "capacity": 20,
                      "totalDuration": 120,
                      "trainingId": 2
                    }
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.message").value("SESSION_ACCELERATED_PROMOTION_CREATED"))
        .andExpect(jsonPath("$.data").value(42));
  }

  @Test
  void acceleratedCreate_shouldRejectNonPositiveTotalDuration() throws Exception {
    MockMvc mvc = buildMvc(new AcceleratedPromotionController(acceleratedService));

    mvc.perform(
            post("/api/v1/promotions/accelerated")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Java Bootcamp",
                      "registrationOpeningDate": "2026-08-01",
                      "registrationDeadline": "2026-09-20",
                      "startDate": "2026-10-01",
                      "endDate": "2026-12-30",
                      "registrationFee": 100,
                      "tuitionFee": 1200,
                      "capacity": 20,
                      "totalDuration": 0,
                      "trainingId": 2
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void acceleratedUpdate_shouldRejectNonPositiveTotalDuration() throws Exception {
    MockMvc mvc = buildMvc(new AcceleratedPromotionController(acceleratedService));

    mvc.perform(
            put("/api/v1/promotions/accelerated/42")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Java Bootcamp",
                      "registrationOpeningDate": "2026-08-01",
                      "registrationDeadline": "2026-09-20",
                      "startDate": "2026-10-01",
                      "endDate": "2026-12-30",
                      "registrationFee": 100,
                      "tuitionFee": 1200,
                      "capacity": 20,
                      "totalDuration": 0
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void acceleratedChangeStatus_shouldPassCancellationReasonToService() throws Exception {
    MockMvc mvc = buildMvc(new AcceleratedPromotionController(acceleratedService));

    mvc.perform(
            patch("/api/v1/promotions/accelerated/10/status")
                .param("status", "CANCELLED")
                .param("cancellationReason", "Effectif insuffisant"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SESSION_PROMOTION_STATUS_UPDATED"));

    verify(acceleratedService).changeStatus(10L, PromotionStatus.CANCELLED, "Effectif insuffisant");
  }

  @Test
  void continuousChangeStatus_shouldReturn409OnInvalidTransition() throws Exception {
    MockMvc mvc = buildMvc(new ContinuousPromotionController(continuousService));
    org.mockito.Mockito.doThrow(new BusinessValidationException("SESSION_INVALID_STATUS_TRANSITION"))
        .when(continuousService)
        .changeStatus(10L, PromotionStatus.COMPLETED, null);

    mvc.perform(
            patch("/api/v1/promotions/continuous/10/status")
                .param("status", "COMPLETED"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SESSION_INVALID_STATUS_TRANSITION"));
  }

  @Test
  void continuousChangeStatus_shouldPassCancellationReasonToService() throws Exception {
    MockMvc mvc = buildMvc(new ContinuousPromotionController(continuousService));

    mvc.perform(
            patch("/api/v1/promotions/continuous/10/status")
                .param("status", "CANCELLED")
                .param("cancellationReason", "Effectif insuffisant"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SESSION_PROMOTION_STATUS_UPDATED"));

    verify(continuousService).changeStatus(10L, PromotionStatus.CANCELLED, "Effectif insuffisant");
  }

  @Test
  void promotionSubject_shouldRejectOutOfRangeCoefficient() throws Exception {
    MockMvc mvc = buildMvc(new PromotionSubjectController(promotionSubjectService));

    mvc.perform(
            post("/api/v1/promotion-subjects")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "promotionId": 1,
                      "subjectId": 2,
                      "coefficient": 0.25,
                      "theoryHours": 10,
                      "practicalHours": 10
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }
}
