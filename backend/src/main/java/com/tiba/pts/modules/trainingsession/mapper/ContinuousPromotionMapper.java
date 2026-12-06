package com.tiba.pts.modules.trainingsession.mapper;

import com.tiba.pts.modules.trainingsession.domain.entity.ContinuousPromotion;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.dto.response.ContinuousPromotionResponse;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
    componentModel = "spring",
    uses = {TrainingLabelMapper.class},
    builder = @Builder(disableBuilder = true))
public interface ContinuousPromotionMapper {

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
  ContinuousPromotion toEntity(ContinuousPromotionRequest request);

  @Mapping(source = "training.id", target = "trainingId")
  @Mapping(source = "training", target = "trainingLabel")
  @Mapping(source = "training.specialty.label", target = "specialityLabel")
  ContinuousPromotionResponse toResponse(ContinuousPromotion entity);

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "code", ignore = true)
  @Mapping(target = "status", ignore = true)
  @Mapping(target = "enrollmentCount", ignore = true)
  @Mapping(target = "training", ignore = true)
  @Mapping(target = "durationValue", ignore = true)
  @Mapping(target = "durationUnit", ignore = true)
  @Mapping(target = "cancellationReason", ignore = true)
  @Mapping(target = "minCapacity", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  @Mapping(target = "version", ignore = true)
  void updateEntity(
      ContinuousPromotionUpdateRequest request, @MappingTarget ContinuousPromotion entity);
}
