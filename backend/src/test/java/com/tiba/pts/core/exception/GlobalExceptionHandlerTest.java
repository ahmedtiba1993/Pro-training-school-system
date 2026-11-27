package com.tiba.pts.core.exception;

import com.tiba.pts.core.dto.ApiResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

  private GlobalExceptionHandler exceptionHandler;

  @BeforeEach
  void setUp() {
    exceptionHandler = new GlobalExceptionHandler();
  }

  @Test
  void handleAccessDenied_whenAuthForcePasswordChange_shouldReturn403WithSpecificErrorCode() {
    AccessDeniedException ex = new AccessDeniedException("AUTH_FORCE_PASSWORD_CHANGE");

    ResponseEntity<ApiResponse<Void>> response = exceptionHandler.handleAccessDenied(ex);

    assertNotNull(response);
    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    assertNotNull(response.getBody());
    assertFalse(response.getBody().isSuccess());
    assertEquals("AUTH_FORCE_PASSWORD_CHANGE", response.getBody().getErrorCode());
    assertEquals(
        "Password change is required before accessing any resource",
        response.getBody().getMessage());
  }

  @Test
  void handleAccessDenied_whenGenericAccessDenied_shouldReturn403WithGenericErrorCode() {
    AccessDeniedException ex = new AccessDeniedException("ERR_ACCESS_DENIED");

    ResponseEntity<ApiResponse<Void>> response = exceptionHandler.handleAccessDenied(ex);

    assertNotNull(response);
    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    assertNotNull(response.getBody());
    assertFalse(response.getBody().isSuccess());
    assertEquals("ERR_ACCESS_DENIED", response.getBody().getErrorCode());
    assertEquals(
        "Access denied: Insufficient permissions",
        response.getBody().getMessage());
  }

  @Test
  void handleJpaEntityNotFound_shouldReturn404WithErrNotFound() {
    jakarta.persistence.EntityNotFoundException ex =
        new jakarta.persistence.EntityNotFoundException("ENTITY_NOT_FOUND");

    ResponseEntity<ApiResponse<Void>> response = exceptionHandler.handleJpaEntityNotFound(ex);

    assertNotNull(response);
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    assertNotNull(response.getBody());
    assertFalse(response.getBody().isSuccess());
    assertEquals("ERR_NOT_FOUND", response.getBody().getErrorCode());
    assertEquals("ENTITY_NOT_FOUND", response.getBody().getMessage());
  }

  @Test
  void handleResourceNotFound_shouldReturn404WithErrNotFound() {
    ResourceNotFoundException ex = new ResourceNotFoundException("RESOURCE_NOT_FOUND");

    ResponseEntity<ApiResponse<Void>> response = exceptionHandler.handleResourceNotFound(ex);

    assertNotNull(response);
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    assertNotNull(response.getBody());
    assertFalse(response.getBody().isSuccess());
    assertEquals("ERR_NOT_FOUND", response.getBody().getErrorCode());
    assertEquals("RESOURCE_NOT_FOUND", response.getBody().getMessage());
  }

  @Test
  void handleMaxUploadSizeExceeded_shouldReturn413WithCoreFileTooLarge() {
    MaxUploadSizeExceededException ex = new MaxUploadSizeExceededException(10L * 1024L * 1024L);

    ResponseEntity<ApiResponse<Void>> response = exceptionHandler.handleMaxUploadSizeExceeded(ex);

    assertNotNull(response);
    assertEquals(HttpStatus.CONTENT_TOO_LARGE, response.getStatusCode());
    assertNotNull(response.getBody());
    assertFalse(response.getBody().isSuccess());
    assertEquals("CORE_FILE_TOO_LARGE", response.getBody().getErrorCode());
    assertEquals("CORE_FILE_TOO_LARGE", response.getBody().getMessage());
  }
}
