package com.tiba.pts.modules.profiles.mapper;

import com.tiba.pts.modules.profiles.domain.entity.Parent;
import com.tiba.pts.modules.profiles.dto.request.ParentRequest;
import com.tiba.pts.modules.profiles.dto.response.ParentResponse;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface ParentMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  @Mapping(target = "users", ignore = true)
  @Mapping(target = "studentLinks", ignore = true)
  Parent toEntity(ParentRequest request);

  ParentResponse toResponse(Parent entity);
}
