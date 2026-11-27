package com.tiba.pts.core.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

  @TempDir Path tempDir;

  private FileStorageService fileStorageService;

  @BeforeEach
  void setUp() {
    fileStorageService = new FileStorageService(tempDir.toString());
  }

  @Test
  void storeFile_withForcedPdfExtension_shouldIgnoreClientHtmlExtension() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile(
            "file",
            "xss.html",
            "application/pdf",
            "%PDF-1.4\n%content".getBytes(StandardCharsets.UTF_8));

    String storedPath = fileStorageService.storeFile(file, "subjects/", "MATH-101", ".pdf");

    assertEquals("subjects/MATH-101.pdf", storedPath);
    assertTrue(Files.exists(tempDir.resolve("subjects/MATH-101.pdf")));
    assertFalse(Files.exists(tempDir.resolve("subjects/MATH-101.html")));
  }

  @Test
  void storeFile_withForcedExtensionAndNullOriginalFilename_shouldSucceed() {
    MockMultipartFile file =
        new MockMultipartFile(
            "file",
            null,
            "application/pdf",
            "%PDF-1.4\n%content".getBytes(StandardCharsets.UTF_8));

    String storedPath = fileStorageService.storeFile(file, "subjects/", "INFO_101", ".pdf");

    assertEquals("subjects/INFO_101.pdf", storedPath);
    assertTrue(Files.exists(tempDir.resolve("subjects/INFO_101.pdf")));
  }

  @Test
  void storeFile_withoutForcedExtension_whenDisallowedExtension_shouldThrow() {
    MockMultipartFile htmlFile =
        new MockMultipartFile(
            "file",
            "xss.html",
            "text/html",
            "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.storeFile(htmlFile, "subjects/", "MATH-101"));

    assertEquals("CORE_FILE_EXTENSION_NOT_ALLOWED", ex.getMessage());
    assertFalse(Files.exists(tempDir.resolve("subjects/MATH-101.html")));
  }

  @Test
  void storeFile_withoutForcedExtension_whenMissingExtension_shouldThrow() {
    MockMultipartFile noExtFile =
        new MockMultipartFile("file", "README", "application/pdf", "data".getBytes());

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.storeFile(noExtFile, "subjects/"));

    assertEquals("CORE_FILE_EXTENSION_NOT_ALLOWED", ex.getMessage());
  }

  @Test
  void storeFile_withoutForcedExtension_whenAllowedImageUppercase_shouldNormalizeToLowercase() {
    MockMultipartFile pngFile =
        new MockMultipartFile("file", "avatar.PNG", "image/png", new byte[] {1, 2, 3, 4});

    String storedPath = fileStorageService.storeFile(pngFile, "avatars", "user_1");

    assertEquals("avatars/user_1.png", storedPath);
    assertTrue(Files.exists(tempDir.resolve("avatars/user_1.png")));
  }

  @Test
  void storeFile_whenEmpty_shouldThrow() {
    MockMultipartFile emptyFile =
        new MockMultipartFile("file", "doc.pdf", "application/pdf", new byte[0]);

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.storeFile(emptyFile, "subjects/", "MATH-101", ".pdf"));

    assertEquals("CORE_FILE_EMPTY", ex.getMessage());
  }

  @Test
  void storeFile_whenPathTraversalInOriginalFilename_shouldThrow() {
    MockMultipartFile traversalFile =
        new MockMultipartFile(
            "file",
            "../../evil.pdf",
            "application/pdf",
            "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.storeFile(traversalFile, "subjects/", "MATH-101", ".pdf"));

    assertEquals("CORE_FILE_INVALID_PATH", ex.getMessage());
  }

  @Test
  void storeFile_whenPathTraversalInSubDirectory_shouldThrow() {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "doc.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.storeFile(file, "../../outside", "MATH-101", ".pdf"));

    assertEquals("CORE_FILE_INVALID_PATH", ex.getMessage());
  }

  @Test
  void storeFile_whenCustomFilenameSanitizesToEmpty_shouldThrow() {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "doc.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.storeFile(file, "subjects/", "///", ".pdf"));

    assertEquals("CORE_FILE_INVALID_FILENAME", ex.getMessage());
  }

  @Test
  void loadFileAsResource_whenValid_shouldReturnReadableResource() throws Exception {
    Path file = tempDir.resolve("subjects/MATH-101.pdf");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "%PDF-1.4");

    Resource resource = fileStorageService.loadFileAsResource("subjects/MATH-101.pdf");

    assertTrue(resource.exists());
    assertTrue(resource.isReadable());
    assertEquals("MATH-101.pdf", resource.getFilename());
  }

  @Test
  void loadFileAsResource_whenPathTraversal_shouldThrow() {
    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.loadFileAsResource("../secret.txt"));

    assertEquals("CORE_FILE_INVALID_PATH", ex.getMessage());
  }

  @Test
  void loadFileAsResource_whenMissing_shouldThrowResourceNotFound() {
    ResourceNotFoundException ex =
        assertThrows(
            ResourceNotFoundException.class,
            () -> fileStorageService.loadFileAsResource("subjects/missing.pdf"));

    assertEquals("CORE_FILE_NOT_FOUND", ex.getMessage());
  }

  @Test
  void deleteFile_whenPathTraversal_shouldThrow() {
    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.deleteFile("../secret.txt"));

    assertEquals("CORE_FILE_INVALID_PATH", ex.getMessage());
  }

  @Test
  void storeFile_bytes_whenValid_shouldWriteBytesAndReturnRelativePath() throws Exception {
    byte[] content = "%PDF-1.4\n%content".getBytes(StandardCharsets.UTF_8);

    String storedPath = fileStorageService.storeFile(content, "subjects/", "MATH-101", ".pdf");

    assertEquals("subjects/MATH-101.pdf", storedPath);
    Path writtenFile = tempDir.resolve("subjects/MATH-101.pdf");
    assertTrue(Files.exists(writtenFile));
    assertArrayEquals(content, Files.readAllBytes(writtenFile));
  }

  @Test
  void storeFile_bytes_whenNullOrEmpty_shouldThrowCoreFileEmpty() {
    for (byte[] invalidContent : new byte[][] {null, new byte[0]}) {
      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> fileStorageService.storeFile(invalidContent, "subjects/", "MATH-101", ".pdf"));
      assertEquals("CORE_FILE_EMPTY", ex.getMessage());
    }
  }

  @Test
  void storeFile_bytes_whenExtensionMissingOrDisallowed_shouldThrow() {
    byte[] content = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
    for (String badExtension : new String[] {null, "", ".html"}) {
      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> fileStorageService.storeFile(content, "subjects/", "MATH-101", badExtension));
      assertEquals("CORE_FILE_EXTENSION_NOT_ALLOWED", ex.getMessage());
    }
  }

  @Test
  void storeFile_bytes_whenPathTraversalInSubDirectory_shouldThrow() {
    byte[] content = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> fileStorageService.storeFile(content, "../../outside", "MATH-101", ".pdf"));

    assertEquals("CORE_FILE_INVALID_PATH", ex.getMessage());
  }
}
