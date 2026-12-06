package com.tiba.pts.modules.trainingsession.mapper;

import com.tiba.pts.modules.trainingsession.domain.entity.AccreditedPromotion;
import com.tiba.pts.modules.trainingsession.dto.request.AccreditedPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.AccreditedPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.dto.response.AccreditedPromotionResponse;
import com.tiba.pts.modules.trainingsession.dto.response.OngoingPromotionResponse;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(
    componentModel = "spring",
    uses = {TrainingLabelMapper.class},
    builder = @Builder(disableBuilder = true))
public interface AccreditedPromotionMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "code", ignore = true)
  @Mapping(target = "status", ignore = true)
  @Mapping(target = "enrollmentCount", ignore = true)
  @Mapping(target = "training", ignore = true)
  @Mapping(target = "academicYear", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  @Mapping(target = "version", ignore = true)
  AccreditedPromotion toEntity(AccreditedPromotionRequest request);

  @Mapping(source = "training.id", target = "trainingId")
  @Mapping(source = "training", target = "trainingLabel")
  @Mapping(source = "training.specialty.label", target = "specialityLabel")
  @Mapping(source = "academicYear.id", target = "academicYearId")
  @Mapping(source = "academicYear.label", target = "academicYearLabel")
  @Mapping(source = "academicYear.startDate", target = "startDate")
  @Mapping(source = "academicYear.endDate", target = "endDate")
  AccreditedPromotionResponse toResponse(AccreditedPromotion entity);

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "status", ignore = true)
  @Mapping(target = "code", ignore = true)
  @Mapping(target = "enrollmentCount", ignore = true)
  @Mapping(target = "training", ignore = true)
  @Mapping(target = "academicYear", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  @Mapping(target = "version", ignore = true)
  void updateEntity(
      AccreditedPromotionUpdateRequest request, @MappingTarget AccreditedPromotion entity);

  OngoingPromotionResponse toOngoingResponse(AccreditedPromotion entity);
}
