package com.tiba.pts.modules.room.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.room.domain.entity.Room;
import com.tiba.pts.modules.room.domain.enums.RoomStatus;
import com.tiba.pts.modules.room.dto.request.RoomRequest;
import com.tiba.pts.modules.room.dto.request.RoomUpdateRequest;
import com.tiba.pts.modules.room.dto.response.RoomResponse;
import com.tiba.pts.modules.room.dto.response.RoomSimpleResponse;
import com.tiba.pts.modules.room.dto.response.RoomStatusStatsResponse;
import com.tiba.pts.modules.room.mapper.RoomMapper;
import com.tiba.pts.modules.room.repository.RoomRepository;
import com.tiba.pts.modules.room.repository.projection.RoomStatusCountProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RoomService {

  private final RoomRepository roomRepository;
  private final RoomMapper roomMapper;

  @Transactional
  public Long createRoom(RoomRequest request) {
    if (roomRepository.existsByCodeIgnoreCase(request.code())) {
      throw new EntityAlreadyExistsException("ROOM_CODE_ALREADY_EXISTS");
    }

    if (roomRepository.existsByNameIgnoreCase(request.name())) {
      throw new EntityAlreadyExistsException("ROOM_NAME_ALREADY_EXISTS");
    }

    Room room = roomMapper.toEntity(request);
    room.setStatus(RoomStatus.DRAFT);

    return roomRepository.save(room).getId();
  }

  @Transactional(readOnly = true)
  public RoomResponse getRoomById(Long id) {
    return roomMapper.toResponse(findRoomOrThrow(id));
  }

  @Transactional(readOnly = true)
  public List<RoomResponse> getAllRooms() {
    return roomRepository.findAll().stream()
        .map(roomMapper::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<RoomResponse> getActiveRooms() {
    return roomRepository.findAllByStatus(RoomStatus.ACTIVE).stream()
        .map(roomMapper::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<RoomSimpleResponse> getActiveRoomsSimple() {
    return roomRepository.findAllByStatus(RoomStatus.ACTIVE).stream()
        .map(roomMapper::toSimpleResponse)
        .toList();
  }

  @Transactional
  public Long updateRoom(Long id, RoomUpdateRequest request) {
    Room room = findRoomOrThrow(id);

    if (room.getStatus() == RoomStatus.ARCHIVED) {
      throw new BusinessValidationException("ROOM_CANNOT_MODIFY_ARCHIVED");
    }

    if (roomRepository.existsByNameIgnoreCaseAndIdNot(request.name(), id)) {
      throw new EntityAlreadyExistsException("ROOM_NAME_ALREADY_EXISTS");
    }

    roomMapper.updateEntityFromRequest(request, room);
    return room.getId();
  }

  @Transactional
  public void activateRoom(Long id) {
    Room room = findRoomOrThrow(id);
    room.activate();
  }

  @Transactional
  public void putRoomInMaintenance(Long id) {
    Room room = findRoomOrThrow(id);

    if (room.getStatus() != RoomStatus.ACTIVE) {
      throw new BusinessValidationException("ROOM_CANNOT_SET_MAINTENANCE_NON_ACTIVE");
    }

    room.setStatus(RoomStatus.MAINTENANCE);
  }

  @Transactional
  public void archiveRoom(Long id) {
    Room room = findRoomOrThrow(id);

    if (room.getStatus() != RoomStatus.ACTIVE && room.getStatus() != RoomStatus.MAINTENANCE) {
      throw new BusinessValidationException("ROOM_CANNOT_ARCHIVE_INVALID_STATUS");
    }

    room.setStatus(RoomStatus.ARCHIVED);
  }

  @Transactional
  public void deleteRoom(Long id) {
    Room room = findRoomOrThrow(id);

    if (room.getStatus() != RoomStatus.DRAFT) {
      throw new BusinessValidationException("ROOM_CANNOT_DELETE_NON_DRAFT");
    }

    roomRepository.delete(room);
  }

  private Room findRoomOrThrow(Long id) {
    return roomRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND"));
  }

  @Transactional(readOnly = true)
  public RoomStatusStatsResponse getRoomStatusStats() {
    List<RoomStatusCountProjection> rows = roomRepository.countGroupByStatus();
    Map<RoomStatus, Long> counts = new EnumMap<>(RoomStatus.class);

    for (RoomStatusCountProjection row : rows) {
      if (row.getStatus() != null && row.getCount() != null) {
        counts.put(row.getStatus(), row.getCount());
      }
    }

    long draft = counts.getOrDefault(RoomStatus.DRAFT, 0L);
    long active = counts.getOrDefault(RoomStatus.ACTIVE, 0L);
    long maintenance = counts.getOrDefault(RoomStatus.MAINTENANCE, 0L);
    long archived = counts.getOrDefault(RoomStatus.ARCHIVED, 0L);
    long total = draft + active + maintenance + archived;
    long totalOperational = active + maintenance;

    return RoomStatusStatsResponse.builder()
        .draftCount(draft)
        .activeCount(active)
        .maintenanceCount(maintenance)
        .archivedCount(archived)
        .totalCount(total)
        .totalOperationalCount(totalOperational)
        .build();
  }
}
