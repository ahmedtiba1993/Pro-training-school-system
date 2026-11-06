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

  /**
   * Creates a new room in DRAFT status after verifying that both code and name are unique.
   *
   * @param request the room creation request containing code, name, emplacement, capacity, and type
   * @return the ID of the created room
   */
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

  /**
   * Retrieves the full details of a specific room by its identifier.
   *
   * @param id the unique identifier of the room
   * @return the complete room response DTO
   */
  @Transactional(readOnly = true)
  public RoomResponse getRoomById(Long id) {
    return roomMapper.toResponse(findRoomOrThrow(id));
  }

  /**
   * Retrieves all rooms ordered by ID ascending, regardless of their status.
   *
   * @return list of all rooms
   */
  @Transactional(readOnly = true)
  public List<RoomResponse> getAllRooms() {
    return roomRepository.findAllByOrderByIdAsc().stream()
        .map(roomMapper::toResponse)
        .toList();
  }

  /**
   * Retrieves all rooms with ACTIVE status, ordered by ID ascending.
   *
   * @return list of active rooms with full details
   */
  @Transactional(readOnly = true)
  public List<RoomResponse> getActiveRooms() {
    return roomRepository.findAllByStatusOrderByIdAsc(RoomStatus.ACTIVE).stream()
        .map(roomMapper::toResponse)
        .toList();
  }

  /**
   * Retrieves a lightweight list of active rooms for display and dropdown selectors (e.g. for teachers).
   *
   * @return list of active rooms in simplified response format
   */
  @Transactional(readOnly = true)
  public List<RoomSimpleResponse> getActiveRoomsSimple() {
    return roomRepository.findAllByStatusOrderByIdAsc(RoomStatus.ACTIVE).stream()
        .map(roomMapper::toSimpleResponse)
        .toList();
  }

  /**
   * Updates an existing room's details, verifying it is not archived and that the new name is unique.
   *
   * @param id the unique identifier of the room to update
   * @param request the update data
   * @return the ID of the updated room
   */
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

  /**
   * Activates a room from DRAFT or MAINTENANCE status, ensuring its capacity is greater than zero.
   *
   * @param id the unique identifier of the room to activate
   */
  @Transactional
  public void activateRoom(Long id) {
    Room room = findRoomOrThrow(id);

    switch (room.getStatus()) {
      case DRAFT, MAINTENANCE -> {
        if (room.getCapacity() == null || room.getCapacity() <= 0) {
          throw new BusinessValidationException("ROOM_CAPACITY_MUST_BE_GREATER_THAN_ZERO");
        }
        room.setStatus(RoomStatus.ACTIVE);
      }
      case ACTIVE -> throw new BusinessValidationException("ROOM_ALREADY_ACTIVE");
      case ARCHIVED -> throw new BusinessValidationException("ROOM_CANNOT_ACTIVATE_ARCHIVED");
    }
  }

  /**
   * Sets an active room into MAINTENANCE status.
   *
   * @param id the unique identifier of the room to place in maintenance
   */
  @Transactional
  public void putRoomInMaintenance(Long id) {
    Room room = findRoomOrThrow(id);

    if (room.getStatus() != RoomStatus.ACTIVE) {
      throw new BusinessValidationException("ROOM_CANNOT_SET_MAINTENANCE_NON_ACTIVE");
    }

    room.setStatus(RoomStatus.MAINTENANCE);
  }

  /**
   * Permanently archives a room that is currently in ACTIVE or MAINTENANCE status.
   *
   * @param id the unique identifier of the room to archive
   */
  @Transactional
  public void archiveRoom(Long id) {
    Room room = findRoomOrThrow(id);

    if (room.getStatus() != RoomStatus.ACTIVE && room.getStatus() != RoomStatus.MAINTENANCE) {
      throw new BusinessValidationException("ROOM_CANNOT_ARCHIVE_INVALID_STATUS");
    }

    room.setStatus(RoomStatus.ARCHIVED);
  }

  /**
   * Deletes a room permanently from the database; only allowed for rooms in DRAFT status.
   *
   * @param id the unique identifier of the room to delete
   */
  @Transactional
  public void deleteRoom(Long id) {
    Room room = findRoomOrThrow(id);

    if (room.getStatus() != RoomStatus.DRAFT) {
      throw new BusinessValidationException("ROOM_CANNOT_DELETE_NON_DRAFT");
    }

    roomRepository.delete(room);
  }

  /**
   * Helper method to look up a room by ID or throw a ResourceNotFoundException if it does not exist.
   *
   * @param id the unique identifier of the room
   * @return the matching Room entity
   */
  private Room findRoomOrThrow(Long id) {
    return roomRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND"));
  }

  /**
   * Computes status counts and operational totals for all rooms in the system.
   *
   * @return aggregated room status statistics
   */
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
