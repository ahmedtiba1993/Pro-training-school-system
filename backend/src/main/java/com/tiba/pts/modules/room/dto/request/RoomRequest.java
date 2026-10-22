package com.tiba.pts.modules.room.dto.request;

import com.tiba.pts.modules.room.domain.enums.RoomType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RoomRequest(
    @NotBlank(message = "ROOM_CODE_REQUIRED")
        @Size(max = 50, message = "ROOM_CODE_TOO_LONG")
        String code,
    @NotBlank(message = "ROOM_NAME_REQUIRED")
        @Size(max = 100, message = "ROOM_NAME_TOO_LONG")
        String name,
    @NotBlank(message = "ROOM_EMPLACEMENT_REQUIRED")
        @Size(max = 255, message = "ROOM_EMPLACEMENT_TOO_LONG")
        String emplacement,
    @NotNull(message = "ROOM_CAPACITY_REQUIRED")
        @Positive(message = "ROOM_CAPACITY_MUST_BE_GREATER_THAN_ZERO")
        @Max(value = 2000, message = "ROOM_CAPACITY_EXCEEDS_MAXIMUM_LIMIT")
        Integer capacity,
    @NotNull(message = "ROOM_TYPE_REQUIRED") RoomType type) {

  public RoomRequest {
    code = code != null ? code.trim().toUpperCase() : null;
    name = name != null ? name.trim() : null;
    emplacement = emplacement != null ? emplacement.trim() : null;
  }
}
