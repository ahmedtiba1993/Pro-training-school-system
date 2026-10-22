package com.tiba.pts.modules.room.repository.projection;

import com.tiba.pts.modules.room.domain.enums.RoomStatus;

public interface RoomStatusCountProjection {

  RoomStatus getStatus();

  Long getCount();
}
