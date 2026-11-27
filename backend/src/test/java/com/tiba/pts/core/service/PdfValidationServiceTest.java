package com.tiba.pts.core.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PdfValidationServiceTest {

  private PdfValidationService pdfValidationService;

  @BeforeEach
  void setUp() {
    pdfValidationService = new PdfValidationService();
  }

  private byte[] createValidPdfBytes() throws IOException {
    try (PDDocument document = new PDDocument();
        ByteArrayOutputStream output = new ByteArrayOutputStream()) {
      document.addPage(new PDPage());
      document.save(output);
      return output.toByteArray();
    }
  }

  @Test
  void validateAndReadPdf_whenValidPdf_shouldReturnBytes() throws Exception {
    byte[] validPdf = createValidPdfBytes();
    MockMultipartFile file =
        new MockMultipartFile("file", "syllabus.pdf", "application/pdf", validPdf);

    byte[] result = pdfValidationService.validateAndReadPdf(file, "SUBJECT");

    assertArrayEquals(validPdf, result);
  }

  @Test
  void validateAndReadPdf_whenOctetStreamWithValidPdf_shouldAllowWindowsFallback()
      throws Exception {
    byte[] validPdf = createValidPdfBytes();
    MockMultipartFile file =
        new MockMultipartFile("file", "syllabus.pdf", "application/octet-stream", validPdf);

    byte[] result = pdfValidationService.validateAndReadPdf(file, "SUBJECT");

    assertArrayEquals(validPdf, result);
  }

  @Test
  void validateAndReadPdf_whenXssHtmlWithSpoofedPdfContentType_shouldReject() {
    MockMultipartFile spoofedHtml =
        new MockMultipartFile(
            "file",
            "xss.html",
            "application/pdf",
            "<script>alert('XSS')</script>".getBytes(StandardCharsets.UTF_8));

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> pdfValidationService.validateAndReadPdf(spoofedHtml, "SUBJECT"));

    assertEquals("SUBJECT_PDF_INVALID_FORMAT", ex.getMessage());
  }

  @Test
  void validateAndReadPdf_whenFakePdfHeaderWithHtmlPayload_shouldReject() {
    MockMultipartFile fakePdf =
        new MockMultipartFile(
            "file",
            "fake.pdf",
            "application/pdf",
            "%PDF-1.4\n<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8));

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> pdfValidationService.validateAndReadPdf(fakePdf, "SUBJECT"));

    assertEquals("SUBJECT_PDF_INVALID_FORMAT", ex.getMessage());
  }

  @Test
  void validateAndReadPdf_whenHtmlPrefixBeforeValidPdf_shouldRejectPolyglot() throws Exception {
    byte[] htmlPrefix = "<html>".getBytes(StandardCharsets.UTF_8);
    byte[] validPdf = createValidPdfBytes();
    byte[] polyglot = new byte[htmlPrefix.length + validPdf.length];
    System.arraycopy(htmlPrefix, 0, polyglot, 0, htmlPrefix.length);
    System.arraycopy(validPdf, 0, polyglot, htmlPrefix.length, validPdf.length);

    MockMultipartFile polyglotFile =
        new MockMultipartFile("file", "polyglot.pdf", "application/pdf", polyglot);

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> pdfValidationService.validateAndReadPdf(polyglotFile, "SUBJECT"));

    assertEquals("SUBJECT_PDF_INVALID_FORMAT", ex.getMessage());
  }

  @Test
  void validateAndReadPdf_whenDisallowedOrMissingContentType_shouldReject() throws Exception {
    byte[] validPdf = createValidPdfBytes();
    for (String contentType : new String[] {"text/html", "image/png", null, "   "}) {
      MockMultipartFile file =
          new MockMultipartFile("file", "syllabus.pdf", contentType, validPdf);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> pdfValidationService.validateAndReadPdf(file, "SUBJECT"));

      assertEquals("SUBJECT_PDF_INVALID_FORMAT", ex.getMessage());
    }
  }

  @Test
  void validateAndReadPdf_whenFileEmpty_shouldThrowPrefixPdfEmpty() {
    MockMultipartFile emptyFile =
        new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> pdfValidationService.validateAndReadPdf(emptyFile, "SUBJECT"));

    assertEquals("SUBJECT_PDF_EMPTY", ex.getMessage());
  }

  @Test
  void validateAndReadPdf_whenFileTooLarge_shouldThrowPrefixPdfTooLarge() {
    MultipartFile oversizedFile = mock(MultipartFile.class);
    when(oversizedFile.isEmpty()).thenReturn(false);
    when(oversizedFile.getSize()).thenReturn(11L * 1024L * 1024L);

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> pdfValidationService.validateAndReadPdf(oversizedFile, "SUBJECT"));

    assertEquals("SUBJECT_PDF_TOO_LARGE", ex.getMessage());
  }

  @Test
  void validateAndReadPdf_withoutPrefix_shouldUseCorePrefix() {
    MockMultipartFile emptyFile =
        new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class,
            () -> pdfValidationService.validateAndReadPdf(emptyFile));

    assertEquals("CORE_PDF_EMPTY", ex.getMessage());
  }
}
