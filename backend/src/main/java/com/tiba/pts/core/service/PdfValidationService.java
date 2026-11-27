package com.tiba.pts.core.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;

@Service
public class PdfValidationService {

  private static final long MAX_PDF_SIZE_BYTES = 10L * 1024L * 1024L;
  private static final byte[] PDF_MAGIC_BYTES = new byte[] {'%', 'P', 'D', 'F', '-'};

  /**
   * Validates and reads an uploaded PDF using the default {@code CORE} error key prefix.
   */
  public byte[] validateAndReadPdf(MultipartFile file) {
    return validateAndReadPdf(file, "CORE");
  }

  /**
   * Validates and reads an uploaded PDF using {@code modulePrefix} for error keys
   * ({@code <PREFIX>_PDF_EMPTY}, {@code <PREFIX>_PDF_TOO_LARGE}, {@code <PREFIX>_PDF_INVALID_FORMAT}).
   */
  public byte[] validateAndReadPdf(MultipartFile file, String modulePrefix) {
    String prefix =
        (modulePrefix != null && !modulePrefix.isBlank())
            ? modulePrefix.trim().toUpperCase(Locale.ROOT)
            : "CORE";

    if (file == null || file.isEmpty()) {
      throw new BusinessValidationException(prefix + "_PDF_EMPTY");
    }

    if (file.getSize() > MAX_PDF_SIZE_BYTES) {
      throw new BusinessValidationException(prefix + "_PDF_TOO_LARGE");
    }

    if (!isPdfContentType(file.getContentType())) {
      throw new BusinessValidationException(prefix + "_PDF_INVALID_FORMAT");
    }

    byte[] content = readBoundedBytes(file, prefix);
    if (!startsWithPdfMagicBytes(content) || !isValidPdfStructure(content)) {
      throw new BusinessValidationException(prefix + "_PDF_INVALID_FORMAT");
    }

    return content;
  }

  private boolean isPdfContentType(String contentType) {
    if (contentType == null || contentType.isBlank()) {
      return false;
    }
    try {
      MediaType mediaType = MediaType.parseMediaType(contentType);
      return MediaType.APPLICATION_PDF.equalsTypeAndSubtype(mediaType)
          || MediaType.APPLICATION_OCTET_STREAM.equalsTypeAndSubtype(mediaType);
    } catch (InvalidMediaTypeException ex) {
      return false;
    }
  }

  private byte[] readBoundedBytes(MultipartFile file, String prefix) {
    try (InputStream inputStream = file.getInputStream()) {
      byte[] buffer = inputStream.readNBytes((int) MAX_PDF_SIZE_BYTES + 1);
      if (buffer.length == 0) {
        throw new BusinessValidationException(prefix + "_PDF_EMPTY");
      }
      if (buffer.length > MAX_PDF_SIZE_BYTES) {
        throw new BusinessValidationException(prefix + "_PDF_TOO_LARGE");
      }
      return buffer;
    } catch (IOException ex) {
      throw new BusinessValidationException(prefix + "_PDF_INVALID_FORMAT");
    }
  }

  private boolean startsWithPdfMagicBytes(byte[] content) {
    return content.length >= PDF_MAGIC_BYTES.length
        && Arrays.equals(
            content, 0, PDF_MAGIC_BYTES.length, PDF_MAGIC_BYTES, 0, PDF_MAGIC_BYTES.length);
  }

  private boolean isValidPdfStructure(byte[] content) {
    try (PDDocument document = Loader.loadPDF(content)) {
      return document.getNumberOfPages() > 0;
    } catch (IOException | RuntimeException ex) {
      return false;
    }
  }
}
