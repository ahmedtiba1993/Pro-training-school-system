package com.tiba.pts.modules.room.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.GlobalExceptionHandler;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.room.domain.enums.RoomStatus;
import com.tiba.pts.modules.room.domain.enums.RoomType;
import com.tiba.pts.modules.room.dto.request.RoomRequest;
import com.tiba.pts.modules.room.dto.request.RoomUpdateRequest;
import com.tiba.pts.modules.room.dto.response.RoomResponse;
import com.tiba.pts.modules.room.dto.response.RoomSimpleResponse;
import com.tiba.pts.modules.room.dto.response.RoomStatusStatsResponse;
import com.tiba.pts.modules.room.service.RoomService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RoomControllerTest {

  private MockMvc mockMvc;

  @Mock private RoomService roomService;

  @InjectMocks private RoomController roomController;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(roomController)
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
  }

  @Test
  void createRoom_success_shouldReturn201() throws Exception {
    RoomRequest request =
        new RoomRequest("A101", "Amphi A", "Batiment A", 100, RoomType.CLASSROOM);

    when(roomService.createRoom(any(RoomRequest.class))).thenReturn(1L);

    mockMvc
        .perform(
            post("/api/v1/rooms")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("ROOM_ROOM_CREATED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data").value(1L));
  }

  @Test
  void createRoom_whenCodeBlank_shouldReturn400() throws Exception {
    RoomRequest request =
        new RoomRequest("", "Amphi A", "Batiment A", 100, RoomType.CLASSROOM);

    mockMvc
        .perform(
            post("/api/v1/rooms")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void createRoom_whenCapacityZero_shouldReturn400() throws Exception {
    RoomRequest request =
        new RoomRequest("A101", "Amphi A", "Batiment A", 0, RoomType.CLASSROOM);

    mockMvc
        .perform(
            post("/api/v1/rooms")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void getRoomById_success_shouldReturn200() throws Exception {
    RoomResponse response =
        RoomResponse.builder()
            .id(1L)
            .code("A101")
            .name("Amphi A")
            .emplacement("Batiment A")
            .capacity(100)
            .type(RoomType.CLASSROOM)
            .status(RoomStatus.ACTIVE)
            .build();

    when(roomService.getRoomById(1L)).thenReturn(response);

    mockMvc
        .perform(get("/api/v1/rooms/1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("ROOM_ROOM_RETRIEVED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data.code").value("A101"))
        .andExpect(jsonPath("$.data.name").value("Amphi A"));
  }

  @Test
  void getRoomById_whenNotFound_shouldReturn404() throws Exception {
    when(roomService.getRoomById(999L))
        .thenThrow(new ResourceNotFoundException("ROOM_NOT_FOUND"));

    mockMvc
        .perform(get("/api/v1/rooms/999"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("ROOM_NOT_FOUND"));
  }

  @Test
  void getAllRooms_success_shouldReturn200AndPageResponse() throws Exception {
    RoomResponse response =
        RoomResponse.builder().id(1L).code("A101").name("Amphi A").build();
    PageResponse<RoomResponse> page =
        PageResponse.of(new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1), r -> r);

    when(roomService.getAllRooms(any())).thenReturn(page);

    mockMvc
        .perform(get("/api/v1/rooms?page=0&size=10"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("ROOM_ROOM_LIST_RETRIEVED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data.totalElements").value(1))
        .andExpect(jsonPath("$.data.content[0].code").value("A101"));
  }

  @Test
  void getActiveRooms_success_shouldReturn200AndList() throws Exception {
    RoomResponse response =
        RoomResponse.builder().id(1L).code("A101").status(RoomStatus.ACTIVE).build();

    when(roomService.getActiveRooms()).thenReturn(List.of(response));

    mockMvc
        .perform(get("/api/v1/rooms/active"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("ROOM_ROOM_ACTIVE_LIST_RETRIEVED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data[0].code").value("A101"));
  }

  @Test
  void getActiveRoomsSimple_success_shouldReturn200AndSimplifiedList() throws Exception {
    RoomSimpleResponse response =
        RoomSimpleResponse.builder()
            .id(1L)
            .code("A101")
            .name("Amphi A")
            .emplacement("Batiment A")
            .capacity(100)
            .type(RoomType.CLASSROOM)
            .build();

    when(roomService.getActiveRoomsSimple()).thenReturn(List.of(response));

    mockMvc
        .perform(get("/api/v1/rooms/simple"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("ROOM_ROOM_SIMPLE_LIST_RETRIEVED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data[0].id").value(1L))
        .andExpect(jsonPath("$.data[0].code").value("A101"))
        .andExpect(jsonPath("$.data[0].status").doesNotExist())
        .andExpect(jsonPath("$.data[0].createdAt").doesNotExist());
  }

  @Test
  void updateRoom_success_shouldReturn200() throws Exception {
    RoomUpdateRequest request =
        new RoomUpdateRequest("Amphi Principal", 120, RoomType.CLASSROOM, "Batiment Central");

    when(roomService.updateRoom(eq(1L), any(RoomUpdateRequest.class))).thenReturn(1L);

    mockMvc
        .perform(
            put("/api/v1/rooms/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("ROOM_ROOM_UPDATED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data").value(1L));
  }

  @Test
  void changeRoomStatus_success_shouldReturn200() throws Exception {
    doNothing().when(roomService).changeStatus(1L, RoomStatus.MAINTENANCE);

    mockMvc
        .perform(patch("/api/v1/rooms/1/status?newStatus=MAINTENANCE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("ROOM_ROOM_STATUS_CHANGED_SUCCESSFULLY"));

    verify(roomService).changeStatus(1L, RoomStatus.MAINTENANCE);
  }

  @Test
  void getRoomStatusStats_success_shouldReturn200() throws Exception {
    RoomStatusStatsResponse stats =
        RoomStatusStatsResponse.builder()
            .draftCount(1L)
            .activeCount(4L)
            .maintenanceCount(1L)
            .archivedCount(2L)
            .totalCount(8L)
            .totalOperationalCount(5L)
            .build();

    when(roomService.getRoomStatusStats()).thenReturn(stats);

    mockMvc
        .perform(get("/api/v1/rooms/stats"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("ROOM_ROOM_STATS_RETRIEVED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data.activeCount").value(4))
        .andExpect(jsonPath("$.data.totalCount").value(8));
  }
}
