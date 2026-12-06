package com.tiba.pts.modules.trainingsession.mapper;

import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.dto.request.AcceleratedPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.AcceleratedPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.dto.response.AcceleratedPromotionResponse;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
    componentModel = "spring",
    uses = {TrainingLabelMapper.class},
    builder = @Builder(disableBuilder = true))
public interface AcceleratedPromotionMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "code", ignore = true)
  @Mapping(target = "status", ignore = true)
  @Mapping(target = "enrollmentCount", ignore = true)
  @Mapping(target = "training", ignore = true)
  @Mapping(target = "durationValue", ignore = true)
  @Mapping(target = "durationUnit", ignore = true)
  @Mapping(target = "cancellationReason", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  @Mapping(target = "version", ignore = true)
  AcceleratedPromotion toEntity(AcceleratedPromotionRequest request);

  @Mapping(source = "training.id", target = "trainingId")
  @Mapping(source = "training", target = "trainingLabel")
  @Mapping(source = "training.specialty.label", target = "specialityLabel")
  AcceleratedPromotionResponse toResponse(AcceleratedPromotion entity);

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "code", ignore = true)
  @Mapping(target = "status", ignore = true)
  @Mapping(target = "enrollmentCount", ignore = true)
  @Mapping(target = "training", ignore = true)
  @Mapping(target = "durationValue", ignore = true)
  @Mapping(target = "durationUnit", ignore = true)
  @Mapping(target = "totalDuration", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
  @Mapping(target = "cancellationReason", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  @Mapping(target = "version", ignore = true)
  void updateEntity(
      AcceleratedPromotionUpdateRequest request, @MappingTarget AcceleratedPromotion entity);
}
