package com.tiba.pts.modules.room.repository;

import com.tiba.pts.modules.room.domain.entity.Room;
import com.tiba.pts.modules.room.domain.enums.RoomStatus;
import com.tiba.pts.modules.room.repository.projection.RoomStatusCountProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {

  boolean existsByCodeIgnoreCase(String code);

  boolean existsByNameIgnoreCase(String name);

  boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

  List<Room> findAllByOrderByIdAsc();

  List<Room> findAllByStatusOrderByIdAsc(RoomStatus status);

  @Query("SELECT r.status AS status, COUNT(r) AS count FROM Room r GROUP BY r.status")
  List<RoomStatusCountProjection> countGroupByStatus();
}
