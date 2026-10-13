package com.tiba.pts.modules.room.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.modules.room.domain.enums.RoomStatus;
import com.tiba.pts.modules.room.dto.request.RoomRequest;
import com.tiba.pts.modules.room.dto.request.RoomUpdateRequest;
import com.tiba.pts.modules.room.dto.response.RoomResponse;
import com.tiba.pts.modules.room.dto.response.RoomSimpleResponse;
import com.tiba.pts.modules.room.dto.response.RoomStatusStatsResponse;
import com.tiba.pts.modules.room.service.RoomService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/rooms")
@RequiredArgsConstructor
@Validated
public class RoomController {

  private final RoomService roomService;

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> createRoom(@Valid @RequestBody RoomRequest request) {
    Long createdId = roomService.createRoom(request);
    ApiResponse<Long> response = ApiResponse.success("ROOM_ROOM_CREATED_SUCCESSFULLY", createdId);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
  public ResponseEntity<ApiResponse<RoomResponse>> getRoomById(@PathVariable Long id) {
    RoomResponse room = roomService.getRoomById(id);
    ApiResponse<RoomResponse> response = ApiResponse.success("ROOM_ROOM_RETRIEVED_SUCCESSFULLY", room);
    return ResponseEntity.ok(response);
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
  public ResponseEntity<ApiResponse<PageResponse<RoomResponse>>> getAllRooms(Pageable pageable) {
    PageResponse<RoomResponse> page = roomService.getAllRooms(pageable);
    ApiResponse<PageResponse<RoomResponse>> response =
        ApiResponse.success("ROOM_ROOM_LIST_RETRIEVED_SUCCESSFULLY", page);
    return ResponseEntity.ok(response);
  }

  @GetMapping("/active")
  @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
  public ResponseEntity<ApiResponse<List<RoomResponse>>> getActiveRooms() {
    List<RoomResponse> rooms = roomService.getActiveRooms();
    ApiResponse<List<RoomResponse>> response =
        ApiResponse.success("ROOM_ROOM_ACTIVE_LIST_RETRIEVED_SUCCESSFULLY", rooms);
    return ResponseEntity.ok(response);
  }

  @GetMapping("/simple")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  public ResponseEntity<ApiResponse<List<RoomSimpleResponse>>> getActiveRoomsSimple() {
    List<RoomSimpleResponse> rooms = roomService.getActiveRoomsSimple();
    ApiResponse<List<RoomSimpleResponse>> response =
        ApiResponse.success("ROOM_ROOM_SIMPLE_LIST_RETRIEVED_SUCCESSFULLY", rooms);
    return ResponseEntity.ok(response);
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Long>> updateRoom(
      @PathVariable Long id, @Valid @RequestBody RoomUpdateRequest request) {
    Long updatedId = roomService.updateRoom(id, request);
    ApiResponse<Long> response = ApiResponse.success("ROOM_ROOM_UPDATED_SUCCESSFULLY", updatedId);
    return ResponseEntity.ok(response);
  }

  @PatchMapping("/{id}/status")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<Void>> changeRoomStatus(
      @PathVariable Long id, @RequestParam RoomStatus newStatus) {
    roomService.changeStatus(id, newStatus);
    return ResponseEntity.ok(ApiResponse.success("ROOM_ROOM_STATUS_CHANGED_SUCCESSFULLY"));
  }

  @GetMapping("/stats")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ApiResponse<RoomStatusStatsResponse>> getRoomStatusStats() {
    RoomStatusStatsResponse stats = roomService.getRoomStatusStats();
    ApiResponse<RoomStatusStatsResponse> response =
        ApiResponse.success("ROOM_ROOM_STATS_RETRIEVED_SUCCESSFULLY", stats);
    return ResponseEntity.ok(response);
  }
}
