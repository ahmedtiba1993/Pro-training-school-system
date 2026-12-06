package com.tiba.pts.modules.profiles.mapper;

import com.tiba.pts.modules.profiles.domain.entity.Parent;
import com.tiba.pts.modules.profiles.domain.entity.Student;
import com.tiba.pts.modules.profiles.domain.entity.StudentSibling;
import com.tiba.pts.modules.profiles.dto.request.StudentRequest;
import com.tiba.pts.modules.profiles.dto.request.StudentSiblingRequest;
import com.tiba.pts.modules.profiles.dto.response.ParentResponse;
import com.tiba.pts.modules.profiles.dto.response.StudentListResponse;
import com.tiba.pts.modules.profiles.dto.response.StudentResponse;
import com.tiba.pts.modules.profiles.dto.response.StudentSearchResponse;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface StudentMapper {

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  @Mapping(target = "users", ignore = true)
  @Mapping(target = "studentCode", ignore = true)
  @Mapping(target = "status", ignore = true)
  @Mapping(target = "graduations", ignore = true)
  @Mapping(
      target = "parents",
      ignore = true) // Ignored because it is handled manually in the Service
  Student toEntity(StudentRequest request);

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "createdDate", ignore = true)
  @Mapping(target = "modifiedDate", ignore = true)
  @Mapping(target = "student", ignore = true)
  StudentSibling toSiblingEntity(StudentSiblingRequest request);

  StudentResponse toResponse(Student entity);

  StudentSearchResponse toSearchResponse(Student entity);

  ParentResponse toParentResponse(Parent entity);

  @Mapping(target = "studentContact", source = "student.phone")
  @Mapping(target = "guardianContact", source = "guardianContact")
  StudentListResponse toListResponse(Student student, String guardianContact);
}
