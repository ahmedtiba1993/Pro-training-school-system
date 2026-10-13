package com.tiba.pts.modules.room.dto.response;

import com.tiba.pts.modules.room.domain.enums.RoomType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomSimpleResponse {
  private Long id;
  private String code;
  private String name;
  private String emplacement;
  private Integer capacity;
  private RoomType type;
}
