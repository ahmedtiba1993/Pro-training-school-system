package com.tiba.pts.modules.room.repository;

import com.tiba.pts.modules.room.domain.entity.Room;
import com.tiba.pts.modules.room.domain.enums.RoomStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {

  boolean existsByCode(String code);

  boolean existsByNameIgnoreCase(String name);

  boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

  Page<Room> findAll(Pageable pageable);

  List<Room> findAllByStatus(RoomStatus status);

  @Query("SELECT r.status, COUNT(r) FROM Room r GROUP BY r.status")
  List<Object[]> countGroupByStatus();
}
