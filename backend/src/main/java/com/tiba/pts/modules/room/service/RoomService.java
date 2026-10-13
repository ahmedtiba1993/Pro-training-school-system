package com.tiba.pts.modules.room.service;

import com.tiba.pts.core.dto.PageResponse;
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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
    if (roomRepository.existsByCode(request.code())) {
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
    Room room =
        roomRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND"));
    return roomMapper.toResponse(room);
  }

  @Transactional(readOnly = true)
  public PageResponse<RoomResponse> getAllRooms(Pageable pageable) {
    Page<Room> page = roomRepository.findAll(pageable);
    return PageResponse.of(page, roomMapper::toResponse);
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
    Room room =
        roomRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND"));

    if (room.getStatus() == RoomStatus.ARCHIVED) {
      throw new BusinessValidationException("ROOM_CANNOT_MODIFY_ARCHIVED");
    }

    if (roomRepository.existsByNameIgnoreCaseAndIdNot(request.name(), id)) {
      throw new EntityAlreadyExistsException("ROOM_NAME_ALREADY_EXISTS");
    }

    roomMapper.updateEntityFromRequest(request, room);
    return roomRepository.save(room).getId();
  }

  @Transactional
  public void changeStatus(Long id, RoomStatus newStatus) {
    Room room =
        roomRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("ROOM_NOT_FOUND"));

    room.setStatus(newStatus);
    roomRepository.save(room);
  }

  @Transactional(readOnly = true)
  public RoomStatusStatsResponse getRoomStatusStats() {
    List<Object[]> rows = roomRepository.countGroupByStatus();
    Map<RoomStatus, Long> counts = new EnumMap<>(RoomStatus.class);

    for (Object[] row : rows) {
      if (row[0] instanceof RoomStatus status && row[1] instanceof Number count) {
        counts.put(status, count.longValue());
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
