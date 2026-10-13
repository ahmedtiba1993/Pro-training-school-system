package com.tiba.pts.modules.room.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomStatusStatsResponse {
  private long draftCount;
  private long activeCount;
  private long maintenanceCount;
  private long archivedCount;
  private long totalCount;
  private long totalOperationalCount;
}
