package com.tiba.pts.modules.room.dto.request;

import com.tiba.pts.modules.room.domain.enums.RoomType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RoomUpdateRequest(
    @NotBlank(message = "ROOM_NAME_REQUIRED")
        @Size(max = 100, message = "ROOM_NAME_TOO_LONG")
        String name,
    @NotNull(message = "ROOM_CAPACITY_REQUIRED")
        @Positive(message = "ROOM_CAPACITY_MUST_BE_GREATER_THAN_ZERO")
        @Max(value = 2000, message = "ROOM_CAPACITY_EXCEEDS_MAXIMUM_LIMIT")
        Integer capacity,
    @NotNull(message = "ROOM_TYPE_REQUIRED") RoomType type,
    @NotBlank(message = "ROOM_EMPLACEMENT_REQUIRED")
        @Size(max = 255, message = "ROOM_EMPLACEMENT_TOO_LONG")
        String emplacement) {

  public RoomUpdateRequest {
    name = name != null ? name.trim() : null;
    emplacement = emplacement != null ? emplacement.trim() : null;
  }
}
