package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionLookupResponse;
import com.tiba.pts.modules.trainingsession.dto.response.PromotionStatisticsResponse;
import com.tiba.pts.modules.trainingsession.mapper.PromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PromotionServiceTest {

  @Mock private PromotionRepository promotionRepository;
  @Mock private TrainingRepository trainingRepository;
  @Mock private PromotionMapper promotionMapper;

  @InjectMocks private PromotionService promotionService;

  @Test
  void getStatistics_shouldDelegateToRepository() {
    PromotionStatisticsResponse expected = new PromotionStatisticsResponse(1, 2, 3, 4, 50);
    when(promotionRepository.getStatisticsByTrainingType(TrainingType.ACCREDITED))
        .thenReturn(expected);

    PromotionStatisticsResponse actual = promotionService.getStatistics(TrainingType.ACCREDITED);

    assertThat(actual).isEqualTo(expected);
  }

  @Test
  void getOpenPromotionsLookupByTrainingId_shouldThrowWhenTrainingNotFound() {
    when(trainingRepository.existsById(99L)).thenReturn(false);

    assertThatThrownBy(() -> promotionService.getOpenPromotionsLookupByTrainingId(99L))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("SESSION_TRAINING_NOT_FOUND");
  }

  @Test
  void getOpenPromotionsLookupByTrainingId_shouldReturnOpenPromotionsOnly() {
    AcceleratedPromotion promo = new AcceleratedPromotion();
    promo.setId(5L);
    promo.setName("Java Bootcamp");
    PromotionLookupResponse dto = new PromotionLookupResponse(5L, "Java Bootcamp");

    when(trainingRepository.existsById(1L)).thenReturn(true);
    when(promotionRepository.findOpenForEnrollmentByTrainingId(1L)).thenReturn(List.of(promo));
    when(promotionMapper.toLookupResponse(promo)).thenReturn(dto);

    List<PromotionLookupResponse> result =
        promotionService.getOpenPromotionsLookupByTrainingId(1L);

    assertThat(result).containsExactly(dto);
    verify(promotionRepository).findOpenForEnrollmentByTrainingId(1L);
  }

  @Test
  void getActivePromotionsLookup_shouldQueryTargetStatuses() {
    AcceleratedPromotion promo = new AcceleratedPromotion();
    promo.setId(7L);
    PromotionLookupResponse dto = new PromotionLookupResponse(7L, "Active");

    List<PromotionStatus> expectedStatuses =
        List.of(
            PromotionStatus.ENROLLMENT,
            PromotionStatus.IN_PROGRESS,
            PromotionStatus.CLOSING,
            PromotionStatus.COMPLETED);
    when(promotionRepository.findByStatusIn(expectedStatuses)).thenReturn(List.of(promo));
    when(promotionMapper.toLookupResponse(promo)).thenReturn(dto);

    assertThat(promotionService.getActivePromotionsLookup()).containsExactly(dto);
  }
}
