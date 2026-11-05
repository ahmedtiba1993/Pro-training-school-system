package com.tiba.pts.modules.user.mapper;

import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.dto.request.UserCreateRequest;
import com.tiba.pts.modules.user.dto.response.UserResponse;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface UserMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "role", ignore = true)
  User toEntity(UserCreateRequest request);

  @Mapping(source = "person.id", target = "personId")
  @Mapping(source = "person.firstName", target = "firstName")
  @Mapping(source = "person.lastName", target = "lastName")
  @Mapping(source = "person.phone", target = "phone")
  @Mapping(source = "person.email", target = "email")
  UserResponse toResponse(User user);
}
