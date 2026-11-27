package com.tiba.pts.core.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
public class FileStorageService {

  private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".png", ".jpg", ".jpeg");

  private final Path baseStorageLocation;

  public FileStorageService(@Value("${app.storage.upload-dir:uploads/}") String uploadDir) {
    this.baseStorageLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
    try {
      Files.createDirectories(this.baseStorageLocation);
    } catch (Exception ex) {
      log.error("Error creating the root upload directory.", ex);
      throw new RuntimeException("COULD_NOT_CREATE_UPLOAD_DIRECTORY", ex);
    }
  }

  /**
   * STORE A FILE WITH A RANDOM NAME (UUID)
   *
   * @param file The Multipart file from the Controller
   * @param subDirectory The subfolder (e.g., "users/avatars")
   * @return The relative path to save in the database
   */
  public String storeFile(MultipartFile file, String subDirectory) {
    return storeFile(file, subDirectory, null, null);
  }

  /**
   * STORE A FILE WITH A CUSTOM NAME (Overload)
   *
   * @param file The Multipart file from the Controller
   * @param subDirectory The subfolder (e.g., "subjects")
   * @param customFilename The desired name without extension (e.g., "MATH-101")
   * @return The relative path to save in the database (e.g., "subjects/MATH-101.pdf")
   */
  public String storeFile(MultipartFile file, String subDirectory, String customFilename) {
    return storeFile(file, subDirectory, customFilename, null);
  }

  /**
   * STORE A FILE WITH AN OPTIONAL CUSTOM NAME AND AN OPTIONAL CALLER-ENFORCED EXTENSION.
   *
   * @param file The Multipart file from the Controller
   * @param subDirectory The subfolder (e.g., "subjects")
   * @param customFilename The desired name without extension (e.g., "MATH-101"), or null for UUID
   * @param forcedExtension Canonical extension enforced by caller (e.g., ".pdf"), ignoring client
   *     filename extension
   * @return The relative path to save in the database (e.g., "subjects/MATH-101.pdf")
   */
  public String storeFile(
      MultipartFile file, String subDirectory, String customFilename, String forcedExtension) {
    if (file == null || file.isEmpty()) {
      throw new BusinessValidationException("CORE_FILE_EMPTY");
    }

    String originalFilename = extractCleanFilename(file.getOriginalFilename());
    String fileExtension = resolveValidatedExtension(originalFilename, forcedExtension);
    String baseName = resolveBaseFilename(customFilename);
    String finalFilename = baseName + fileExtension;

    try {
      Path targetLocation = resolveSubDirectory(subDirectory);
      Files.createDirectories(targetLocation);

      Path targetFile = resolveTargetFile(targetLocation, finalFilename);
      try (InputStream inputStream = file.getInputStream()) {
        Files.copy(inputStream, targetFile, StandardCopyOption.REPLACE_EXISTING);
      }

      return this.baseStorageLocation.relativize(targetFile).toString().replace("\\", "/");
    } catch (IOException ex) {
      log.error("Could not save file: {}", finalFilename, ex);
      throw new RuntimeException("CORE_FILE_STORAGE_ERROR", ex);
    }
  }

  /**
   * STORE PRE-VALIDATED BYTES WITH AN OPTIONAL CUSTOM NAME AND A REQUIRED CALLER-ENFORCED
   * EXTENSION.
   */
  public String storeFile(
      byte[] content, String subDirectory, String customFilename, String forcedExtension) {
    if (content == null || content.length == 0) {
      throw new BusinessValidationException("CORE_FILE_EMPTY");
    }

    String fileExtension = resolveValidatedExtension("", forcedExtension);
    String baseName = resolveBaseFilename(customFilename);
    String finalFilename = baseName + fileExtension;

    try {
      Path targetLocation = resolveSubDirectory(subDirectory);
      Files.createDirectories(targetLocation);

      Path targetFile = resolveTargetFile(targetLocation, finalFilename);
      Files.write(targetFile, content);

      return this.baseStorageLocation.relativize(targetFile).toString().replace("\\", "/");
    } catch (IOException ex) {
      log.error("Could not save file: {}", finalFilename, ex);
      throw new RuntimeException("CORE_FILE_STORAGE_ERROR", ex);
    }
  }

  /**
   * RETRIEVE A FILE (For download or display in frontend)
   *
   * @param filePath The path stored in the database (e.g., "subjects/123-abc.pdf")
   * @return The resource ready to be returned via ResponseEntity
   */
  public Resource loadFileAsResource(String filePath) {
    if (filePath == null || filePath.isBlank()) {
      throw new ResourceNotFoundException("CORE_FILE_NOT_FOUND");
    }
    try {
      Path file = resolvePathInsideBase(filePath);
      Resource resource = new UrlResource(file.toUri());
      if (resource.exists() && resource.isReadable()) {
        return resource;
      } else {
        throw new ResourceNotFoundException("CORE_FILE_NOT_FOUND");
      }
    } catch (MalformedURLException ex) {
      throw new ResourceNotFoundException("CORE_FILE_NOT_FOUND");
    }
  }

  /**
   * PHYSICALLY DELETE A FILE
   *
   * @param filePath The path stored in the database
   */
  public void deleteFile(String filePath) {
    if (filePath == null || filePath.isBlank()) {
      return;
    }
    Path file = resolvePathInsideBase(filePath);
    try {
      Files.deleteIfExists(file);
      log.info("File successfully deleted: {}", filePath);
    } catch (IOException ex) {
      log.warn("Could not delete old file: {}", filePath, ex);
    }
  }

  private String extractCleanFilename(String rawFilename) {
    if (rawFilename == null) {
      return "";
    }
    String cleaned = StringUtils.cleanPath(rawFilename);
    if (cleaned.contains("..")) {
      throw new BusinessValidationException("CORE_FILE_INVALID_PATH");
    }
    return cleaned;
  }

  private String resolveValidatedExtension(String originalFilename, String forcedExtension) {
    String candidate;
    if (forcedExtension != null && !forcedExtension.isBlank()) {
      String normalized = forcedExtension.trim().toLowerCase(Locale.ROOT);
      candidate = normalized.startsWith(".") ? normalized : "." + normalized;
    } else {
      int lastDot = originalFilename.lastIndexOf('.');
      if (lastDot < 0 || lastDot == originalFilename.length() - 1) {
        throw new BusinessValidationException("CORE_FILE_EXTENSION_NOT_ALLOWED");
      }
      candidate = originalFilename.substring(lastDot).trim().toLowerCase(Locale.ROOT);
    }

    if (!ALLOWED_EXTENSIONS.contains(candidate)) {
      throw new BusinessValidationException("CORE_FILE_EXTENSION_NOT_ALLOWED");
    }
    return candidate;
  }

  private String resolveBaseFilename(String customFilename) {
    if (customFilename == null || customFilename.isBlank()) {
      return UUID.randomUUID().toString();
    }
    String sanitized = customFilename.trim().replaceAll("[^a-zA-Z0-9\\-_]", "");
    if (sanitized.isEmpty()) {
      throw new BusinessValidationException("CORE_FILE_INVALID_FILENAME");
    }
    return sanitized;
  }

  private Path resolveSubDirectory(String subDirectory) {
    if (subDirectory == null || subDirectory.isBlank() || Paths.get(subDirectory).isAbsolute()) {
      throw new BusinessValidationException("CORE_FILE_INVALID_PATH");
    }
    Path resolved = this.baseStorageLocation.resolve(subDirectory).normalize();
    if (!resolved.startsWith(this.baseStorageLocation)) {
      throw new BusinessValidationException("CORE_FILE_INVALID_PATH");
    }
    return resolved;
  }

  private Path resolveTargetFile(Path targetLocation, String finalFilename) {
    Path resolved = targetLocation.resolve(finalFilename).normalize();
    if (!resolved.startsWith(targetLocation)) {
      throw new BusinessValidationException("CORE_FILE_INVALID_PATH");
    }
    return resolved;
  }

  private Path resolvePathInsideBase(String relativePath) {
    Path candidate = Paths.get(relativePath);
    if (candidate.isAbsolute()) {
      throw new BusinessValidationException("CORE_FILE_INVALID_PATH");
    }
    Path resolved = this.baseStorageLocation.resolve(candidate).normalize();
    if (!resolved.startsWith(this.baseStorageLocation) || resolved.equals(this.baseStorageLocation)) {
      throw new BusinessValidationException("CORE_FILE_INVALID_PATH");
    }
    return resolved;
  }
}
