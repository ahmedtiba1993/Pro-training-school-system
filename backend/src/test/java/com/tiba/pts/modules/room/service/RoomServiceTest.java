package com.tiba.pts.modules.room.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.room.domain.entity.Room;
import com.tiba.pts.modules.room.domain.enums.RoomStatus;
import com.tiba.pts.modules.room.domain.enums.RoomType;
import com.tiba.pts.modules.room.dto.request.RoomRequest;
import com.tiba.pts.modules.room.dto.request.RoomUpdateRequest;
import com.tiba.pts.modules.room.dto.response.RoomResponse;
import com.tiba.pts.modules.room.dto.response.RoomSimpleResponse;
import com.tiba.pts.modules.room.dto.response.RoomStatusStatsResponse;
import com.tiba.pts.modules.room.mapper.RoomMapper;
import com.tiba.pts.modules.room.repository.RoomRepository;
import com.tiba.pts.modules.room.repository.projection.RoomStatusCountProjection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

  @Mock private RoomRepository roomRepository;

  @Mock private RoomMapper roomMapper;

  @InjectMocks private RoomService roomService;

  @Test
  void createRoom_success_shouldSaveAndReturnId() {
    RoomRequest request =
        new RoomRequest("A101", "Salle Informatique 1", "Batiment A, 1er etage", 30, RoomType.COMPUTER_LAB);

    Room room =
        Room.builder()
            .id(1L)
            .code("A101")
            .name("Salle Informatique 1")
            .emplacement("Batiment A, 1er etage")
            .capacity(30)
            .type(RoomType.COMPUTER_LAB)
            .status(RoomStatus.DRAFT)
            .build();

    when(roomRepository.existsByCodeIgnoreCase("A101")).thenReturn(false);
    when(roomRepository.existsByNameIgnoreCase("Salle Informatique 1")).thenReturn(false);
    when(roomMapper.toEntity(request)).thenReturn(room);
    when(roomRepository.save(room)).thenReturn(room);

    Long id = roomService.createRoom(request);

    assertNotNull(id);
    assertEquals(1L, id);
    assertEquals(RoomStatus.DRAFT, room.getStatus());
    verify(roomRepository).existsByCodeIgnoreCase("A101");
    verify(roomRepository).existsByNameIgnoreCase("Salle Informatique 1");
    verify(roomRepository).save(room);
  }

  @Test
  void createRoom_whenCodeAlreadyExists_shouldThrowEntityAlreadyExistsException() {
    RoomRequest request =
        new RoomRequest("A101", "Salle 1", "Batiment A", 25, RoomType.CLASSROOM);

    when(roomRepository.existsByCodeIgnoreCase("A101")).thenReturn(true);

    EntityAlreadyExistsException exception =
        assertThrows(EntityAlreadyExistsException.class, () -> roomService.createRoom(request));

    assertEquals("ROOM_CODE_ALREADY_EXISTS", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void createRoom_whenNameAlreadyExists_shouldThrowEntityAlreadyExistsException() {
    RoomRequest request =
        new RoomRequest("A101", "Salle 1", "Batiment A", 25, RoomType.CLASSROOM);

    when(roomRepository.existsByCodeIgnoreCase("A101")).thenReturn(false);
    when(roomRepository.existsByNameIgnoreCase("Salle 1")).thenReturn(true);

    EntityAlreadyExistsException exception =
        assertThrows(EntityAlreadyExistsException.class, () -> roomService.createRoom(request));

    assertEquals("ROOM_NAME_ALREADY_EXISTS", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void getRoomById_whenFound_shouldReturnRoomResponse() {
    Room room =
        Room.builder()
            .id(1L)
            .code("A101")
            .name("Salle 1")
            .emplacement("Batiment A")
            .capacity(25)
            .type(RoomType.CLASSROOM)
            .status(RoomStatus.ACTIVE)
            .build();

    RoomResponse response =
        RoomResponse.builder()
            .id(1L)
            .code("A101")
            .name("Salle 1")
            .emplacement("Batiment A")
            .capacity(25)
            .type(RoomType.CLASSROOM)
            .status(RoomStatus.ACTIVE)
            .build();

    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
    when(roomMapper.toResponse(room)).thenReturn(response);

    RoomResponse result = roomService.getRoomById(1L);

    assertNotNull(result);
    assertEquals("A101", result.getCode());
    verify(roomRepository).findById(1L);
  }

  @Test
  void getRoomById_whenNotFound_shouldThrowResourceNotFoundException() {
    when(roomRepository.findById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> roomService.getRoomById(999L));

    assertEquals("ROOM_NOT_FOUND", exception.getMessage());
  }

  @Test
  void getAllRooms_shouldReturnListResponse() {
    Room room = Room.builder().id(1L).code("A101").name("Salle 1").build();
    RoomResponse response = RoomResponse.builder().id(1L).code("A101").name("Salle 1").build();

    when(roomRepository.findAllByOrderByIdAsc()).thenReturn(List.of(room));
    when(roomMapper.toResponse(room)).thenReturn(response);

    List<RoomResponse> result = roomService.getAllRooms();

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("A101", result.get(0).getCode());
  }

  @Test
  void getActiveRooms_shouldReturnOnlyActiveRooms() {
    Room room = Room.builder().id(1L).code("A101").status(RoomStatus.ACTIVE).build();
    RoomResponse response = RoomResponse.builder().id(1L).code("A101").status(RoomStatus.ACTIVE).build();

    when(roomRepository.findAllByStatusOrderByIdAsc(RoomStatus.ACTIVE)).thenReturn(List.of(room));
    when(roomMapper.toResponse(room)).thenReturn(response);

    List<RoomResponse> result = roomService.getActiveRooms();

    assertNotNull(result);
    assertEquals(1, result.size());
    verify(roomRepository).findAllByStatusOrderByIdAsc(RoomStatus.ACTIVE);
  }

  @Test
  void getActiveRoomsSimple_shouldReturnOnlyActiveRoomsMappedToRoomSimpleResponse() {
    Room room = Room.builder().id(1L).code("A101").status(RoomStatus.ACTIVE).build();
    RoomSimpleResponse simpleResponse =
        RoomSimpleResponse.builder()
            .id(1L)
            .code("A101")
            .name("Salle 1")
            .emplacement("Batiment A")
            .capacity(30)
            .type(RoomType.CLASSROOM)
            .build();

    when(roomRepository.findAllByStatusOrderByIdAsc(RoomStatus.ACTIVE)).thenReturn(List.of(room));
    when(roomMapper.toSimpleResponse(room)).thenReturn(simpleResponse);

    List<RoomSimpleResponse> result = roomService.getActiveRoomsSimple();

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("A101", result.get(0).getCode());
    verify(roomRepository).findAllByStatusOrderByIdAsc(RoomStatus.ACTIVE);
    verify(roomMapper).toSimpleResponse(room);
  }

  @Test
  void updateRoom_success_shouldSaveAndReturnId() {
    Room room =
        Room.builder()
            .id(1L)
            .code("A101")
            .name("Ancien Nom")
            .capacity(20)
            .type(RoomType.CLASSROOM)
            .emplacement("Batiment A")
            .status(RoomStatus.ACTIVE)
            .build();

    RoomUpdateRequest request =
        new RoomUpdateRequest("Nouveau Nom", 35, RoomType.COMPUTER_LAB, "Batiment B");

    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
    when(roomRepository.existsByNameIgnoreCaseAndIdNot("Nouveau Nom", 1L)).thenReturn(false);

    Long updatedId = roomService.updateRoom(1L, request);

    assertNotNull(updatedId);
    assertEquals(1L, updatedId);
    verify(roomMapper).updateEntityFromRequest(request, room);
  }

  @Test
  void updateRoom_whenArchived_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.ARCHIVED).build();
    RoomUpdateRequest request =
        new RoomUpdateRequest("Nouveau Nom", 35, RoomType.COMPUTER_LAB, "Batiment B");

    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.updateRoom(1L, request));

    assertEquals("ROOM_CANNOT_MODIFY_ARCHIVED", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void updateRoom_whenNameAlreadyExists_shouldThrowEntityAlreadyExistsException() {
    Room room = Room.builder().id(1L).name("Nom 1").status(RoomStatus.ACTIVE).build();
    RoomUpdateRequest request =
        new RoomUpdateRequest("Nom 2", 35, RoomType.COMPUTER_LAB, "Batiment B");

    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
    when(roomRepository.existsByNameIgnoreCaseAndIdNot("Nom 2", 1L)).thenReturn(true);

    EntityAlreadyExistsException exception =
        assertThrows(EntityAlreadyExistsException.class, () -> roomService.updateRoom(1L, request));

    assertEquals("ROOM_NAME_ALREADY_EXISTS", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  private RoomStatusCountProjection createProjection(RoomStatus status, Long count) {
    RoomStatusCountProjection projection = mock(RoomStatusCountProjection.class);
    when(projection.getStatus()).thenReturn(status);
    when(projection.getCount()).thenReturn(count);
    return projection;
  }

  @Test
  void getRoomStatusStats_shouldAggregateCountsCorrectly() {
    List<RoomStatusCountProjection> rows =
        List.of(
            createProjection(RoomStatus.ACTIVE, 5L),
            createProjection(RoomStatus.MAINTENANCE, 2L),
            createProjection(RoomStatus.DRAFT, 1L),
            createProjection(RoomStatus.ARCHIVED, 3L));

    when(roomRepository.countGroupByStatus()).thenReturn(rows);

    RoomStatusStatsResponse stats = roomService.getRoomStatusStats();

    assertNotNull(stats);
    assertEquals(1L, stats.getDraftCount());
    assertEquals(5L, stats.getActiveCount());
    assertEquals(2L, stats.getMaintenanceCount());
    assertEquals(3L, stats.getArchivedCount());
    assertEquals(11L, stats.getTotalCount());
    assertEquals(7L, stats.getTotalOperationalCount());
  }

  @Test
  void deleteRoom_success_whenStatusIsDraft_shouldDeleteRoom() {
    Room room = Room.builder().id(1L).status(RoomStatus.DRAFT).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    roomService.deleteRoom(1L);

    verify(roomRepository).findById(1L);
    verify(roomRepository).delete(room);
  }

  @Test
  void deleteRoom_whenNotFound_shouldThrowResourceNotFoundException() {
    when(roomRepository.findById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> roomService.deleteRoom(999L));

    assertEquals("ROOM_NOT_FOUND", exception.getMessage());
    verify(roomRepository, never()).delete(any());
  }

  @Test
  void deleteRoom_whenStatusIsActive_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.ACTIVE).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.deleteRoom(1L));

    assertEquals("ROOM_CANNOT_DELETE_NON_DRAFT", exception.getMessage());
    verify(roomRepository, never()).delete(any());
  }

  @Test
  void deleteRoom_whenStatusIsMaintenance_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.MAINTENANCE).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.deleteRoom(1L));

    assertEquals("ROOM_CANNOT_DELETE_NON_DRAFT", exception.getMessage());
    verify(roomRepository, never()).delete(any());
  }

  @Test
  void deleteRoom_whenStatusIsArchived_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.ARCHIVED).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.deleteRoom(1L));

    assertEquals("ROOM_CANNOT_DELETE_NON_DRAFT", exception.getMessage());
    verify(roomRepository, never()).delete(any());
  }

  @Test
  void activateRoom_success_whenDraftAndCapacityPositive_shouldSetStatusActive() {
    Room room = Room.builder().id(1L).capacity(30).status(RoomStatus.DRAFT).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    roomService.activateRoom(1L);

    assertEquals(RoomStatus.ACTIVE, room.getStatus());
  }

  @Test
  void activateRoom_success_whenMaintenanceAndCapacityPositive_shouldSetStatusActive() {
    Room room = Room.builder().id(1L).capacity(25).status(RoomStatus.MAINTENANCE).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    roomService.activateRoom(1L);

    assertEquals(RoomStatus.ACTIVE, room.getStatus());
  }

  @Test
  void activateRoom_whenNotFound_shouldThrowResourceNotFoundException() {
    when(roomRepository.findById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> roomService.activateRoom(999L));

    assertEquals("ROOM_NOT_FOUND", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void activateRoom_whenArchived_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).capacity(30).status(RoomStatus.ARCHIVED).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.activateRoom(1L));

    assertEquals("ROOM_CANNOT_ACTIVATE_ARCHIVED", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void activateRoom_whenAlreadyActive_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).capacity(30).status(RoomStatus.ACTIVE).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.activateRoom(1L));

    assertEquals("ROOM_ALREADY_ACTIVE", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void activateRoom_whenCapacityZeroOrNegative_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).capacity(0).status(RoomStatus.DRAFT).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.activateRoom(1L));

    assertEquals("ROOM_CAPACITY_MUST_BE_GREATER_THAN_ZERO", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void activateRoom_whenCapacityNull_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).capacity(null).status(RoomStatus.DRAFT).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.activateRoom(1L));

    assertEquals("ROOM_CAPACITY_MUST_BE_GREATER_THAN_ZERO", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void putRoomInMaintenance_success_whenActive_shouldSetStatusMaintenance() {
    Room room = Room.builder().id(1L).status(RoomStatus.ACTIVE).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    roomService.putRoomInMaintenance(1L);

    assertEquals(RoomStatus.MAINTENANCE, room.getStatus());
  }

  @Test
  void putRoomInMaintenance_whenNotFound_shouldThrowResourceNotFoundException() {
    when(roomRepository.findById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> roomService.putRoomInMaintenance(999L));

    assertEquals("ROOM_NOT_FOUND", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void putRoomInMaintenance_whenStatusIsDraft_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.DRAFT).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.putRoomInMaintenance(1L));

    assertEquals("ROOM_CANNOT_SET_MAINTENANCE_NON_ACTIVE", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void putRoomInMaintenance_whenStatusIsMaintenance_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.MAINTENANCE).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.putRoomInMaintenance(1L));

    assertEquals("ROOM_CANNOT_SET_MAINTENANCE_NON_ACTIVE", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void putRoomInMaintenance_whenStatusIsArchived_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.ARCHIVED).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.putRoomInMaintenance(1L));

    assertEquals("ROOM_CANNOT_SET_MAINTENANCE_NON_ACTIVE", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void archiveRoom_success_whenActive_shouldSetStatusArchived() {
    Room room = Room.builder().id(1L).status(RoomStatus.ACTIVE).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    roomService.archiveRoom(1L);

    assertEquals(RoomStatus.ARCHIVED, room.getStatus());
  }

  @Test
  void archiveRoom_success_whenMaintenance_shouldSetStatusArchived() {
    Room room = Room.builder().id(1L).status(RoomStatus.MAINTENANCE).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    roomService.archiveRoom(1L);

    assertEquals(RoomStatus.ARCHIVED, room.getStatus());
  }

  @Test
  void archiveRoom_whenNotFound_shouldThrowResourceNotFoundException() {
    when(roomRepository.findById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException exception =
        assertThrows(ResourceNotFoundException.class, () -> roomService.archiveRoom(999L));

    assertEquals("ROOM_NOT_FOUND", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void archiveRoom_whenStatusIsDraft_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.DRAFT).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.archiveRoom(1L));

    assertEquals("ROOM_CANNOT_ARCHIVE_INVALID_STATUS", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void archiveRoom_whenStatusIsAlreadyArchived_shouldThrowBusinessValidationException() {
    Room room = Room.builder().id(1L).status(RoomStatus.ARCHIVED).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    BusinessValidationException exception =
        assertThrows(BusinessValidationException.class, () -> roomService.archiveRoom(1L));

    assertEquals("ROOM_CANNOT_ARCHIVE_INVALID_STATUS", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }
}
