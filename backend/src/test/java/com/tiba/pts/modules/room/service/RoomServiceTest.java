package com.tiba.pts.modules.room.service;

import com.tiba.pts.core.dto.PageResponse;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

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

    when(roomRepository.existsByCode("A101")).thenReturn(false);
    when(roomRepository.existsByNameIgnoreCase("Salle Informatique 1")).thenReturn(false);
    when(roomMapper.toEntity(request)).thenReturn(room);
    when(roomRepository.save(room)).thenReturn(room);

    Long id = roomService.createRoom(request);

    assertNotNull(id);
    assertEquals(1L, id);
    assertEquals(RoomStatus.DRAFT, room.getStatus());
    verify(roomRepository).existsByCode("A101");
    verify(roomRepository).existsByNameIgnoreCase("Salle Informatique 1");
    verify(roomRepository).save(room);
  }

  @Test
  void createRoom_whenCodeAlreadyExists_shouldThrowEntityAlreadyExistsException() {
    RoomRequest request =
        new RoomRequest("A101", "Salle 1", "Batiment A", 25, RoomType.CLASSROOM);

    when(roomRepository.existsByCode("A101")).thenReturn(true);

    EntityAlreadyExistsException exception =
        assertThrows(EntityAlreadyExistsException.class, () -> roomService.createRoom(request));

    assertEquals("ROOM_CODE_ALREADY_EXISTS", exception.getMessage());
    verify(roomRepository, never()).save(any());
  }

  @Test
  void createRoom_whenNameAlreadyExists_shouldThrowEntityAlreadyExistsException() {
    RoomRequest request =
        new RoomRequest("A101", "Salle 1", "Batiment A", 25, RoomType.CLASSROOM);

    when(roomRepository.existsByCode("A101")).thenReturn(false);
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
  void getAllRooms_shouldReturnPagedResponse() {
    Pageable pageable = PageRequest.of(0, 10);
    Room room = Room.builder().id(1L).code("A101").name("Salle 1").build();
    RoomResponse response = RoomResponse.builder().id(1L).code("A101").name("Salle 1").build();

    when(roomRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(room), pageable, 1));
    when(roomMapper.toResponse(room)).thenReturn(response);

    PageResponse<RoomResponse> result = roomService.getAllRooms(pageable);

    assertNotNull(result);
    assertEquals(1, result.getTotalElements());
    assertEquals(1, result.getContent().size());
  }

  @Test
  void getActiveRooms_shouldReturnOnlyActiveRooms() {
    Room room = Room.builder().id(1L).code("A101").status(RoomStatus.ACTIVE).build();
    RoomResponse response = RoomResponse.builder().id(1L).code("A101").status(RoomStatus.ACTIVE).build();

    when(roomRepository.findAllByStatus(RoomStatus.ACTIVE)).thenReturn(List.of(room));
    when(roomMapper.toResponse(room)).thenReturn(response);

    List<RoomResponse> result = roomService.getActiveRooms();

    assertNotNull(result);
    assertEquals(1, result.size());
    verify(roomRepository).findAllByStatus(RoomStatus.ACTIVE);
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

    when(roomRepository.findAllByStatus(RoomStatus.ACTIVE)).thenReturn(List.of(room));
    when(roomMapper.toSimpleResponse(room)).thenReturn(simpleResponse);

    List<RoomSimpleResponse> result = roomService.getActiveRoomsSimple();

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("A101", result.get(0).getCode());
    verify(roomRepository).findAllByStatus(RoomStatus.ACTIVE);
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
    when(roomRepository.save(room)).thenReturn(room);

    Long updatedId = roomService.updateRoom(1L, request);

    assertNotNull(updatedId);
    assertEquals(1L, updatedId);
    verify(roomMapper).updateEntityFromRequest(request, room);
    verify(roomRepository).save(room);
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

  @Test
  void changeStatus_fromArchivedToActive_shouldSucceed() {
    Room room = Room.builder().id(1L).status(RoomStatus.ARCHIVED).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    roomService.changeStatus(1L, RoomStatus.ACTIVE);

    assertEquals(RoomStatus.ACTIVE, room.getStatus());
    verify(roomRepository).save(room);
  }

  @Test
  void changeStatus_fromDraftToMaintenance_shouldSucceed() {
    Room room = Room.builder().id(1L).status(RoomStatus.DRAFT).build();
    when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

    roomService.changeStatus(1L, RoomStatus.MAINTENANCE);

    assertEquals(RoomStatus.MAINTENANCE, room.getStatus());
    verify(roomRepository).save(room);
  }

  @Test
  void getRoomStatusStats_shouldAggregateCountsCorrectly() {
    List<Object[]> rows = new ArrayList<>();
    rows.add(new Object[] {RoomStatus.ACTIVE, 5L});
    rows.add(new Object[] {RoomStatus.MAINTENANCE, 2L});
    rows.add(new Object[] {RoomStatus.DRAFT, 1L});
    rows.add(new Object[] {RoomStatus.ARCHIVED, 3L});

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
}
