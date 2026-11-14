package com.tiba.pts.modules.academicyear.mapper;

import com.tiba.pts.modules.academicyear.domain.entity.ExamSession;
import com.tiba.pts.modules.academicyear.dto.request.ExamSessionRequest;
import com.tiba.pts.modules.academicyear.dto.response.ExamSessionResponse;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface ExamSessionMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "isLocked", ignore = true)
  @Mapping(target = "period", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  ExamSession toEntity(ExamSessionRequest request);

  ExamSessionResponse toResponse(ExamSession entity);

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "isLocked", ignore = true)
  @Mapping(target = "sessionType", ignore = true)
  @Mapping(target = "period", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  void updateEntityFromRequest(ExamSessionRequest request, @MappingTarget ExamSession entity);
}
