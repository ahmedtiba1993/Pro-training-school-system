package com.tiba.pts.modules.profiles.mapper;

import com.tiba.pts.modules.profiles.domain.entity.RefTeacherSpecialty;
import com.tiba.pts.modules.profiles.dto.request.RefTeacherSpecialtyRequest;
import com.tiba.pts.modules.profiles.dto.response.RefTeacherSpecialtyResponse;
import com.tiba.pts.modules.profiles.dto.response.RefTeacherSpecialtySimpleResponse;
import com.tiba.pts.modules.profiles.repository.RefTeacherSpecialtyRepository;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface RefTeacherSpecialtyMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "teachers", ignore = true)
  RefTeacherSpecialty toEntity(RefTeacherSpecialtyRequest request);

  @Mapping(target = "teacherCount", expression = "java((int) projection.getTeacherCount())")
  RefTeacherSpecialtyResponse toResponse(
      RefTeacherSpecialtyRepository.SpecialtyWithActiveTeacherCount projection);

  List<RefTeacherSpecialtyResponse> toResponseList(
      List<RefTeacherSpecialtyRepository.SpecialtyWithActiveTeacherCount> projections);

  RefTeacherSpecialtySimpleResponse toSimpleResponse(RefTeacherSpecialty entity);

  List<RefTeacherSpecialtySimpleResponse> toSimpleResponseList(List<RefTeacherSpecialty> entities);
}
