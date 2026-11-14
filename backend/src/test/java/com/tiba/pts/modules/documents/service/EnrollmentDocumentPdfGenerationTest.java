package com.tiba.pts.modules.documents.service;

import com.tiba.pts.core.service.PdfGeneratorService;
import com.tiba.pts.modules.documents.dto.response.EnrollmentDocumentResponse;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnrollmentDocumentPdfGenerationTest {

  private PdfGeneratorService pdfGeneratorService;

  @BeforeEach
  void setUp() {
    ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
    resolver.setPrefix("templates/");
    resolver.setSuffix(".html");
    resolver.setTemplateMode(TemplateMode.HTML);
    resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
    resolver.setCacheable(false);

    SpringTemplateEngine templateEngine = new SpringTemplateEngine();
    templateEngine.setTemplateResolver(resolver);

    pdfGeneratorService = new PdfGeneratorService(templateEngine);
  }

  @Test
  void generateArPdf_withMoreThanEightDocuments_shouldRenderAllDocumentsWithoutTruncation()
      throws IOException {
    List<EnrollmentDocumentResponse> documents =
        IntStream.rangeClosed(1, 12)
            .mapToObj(
                i -> buildDocument(100 + i, "وثيقة التسجيل رقم " + i + " " + "DOC-%02d".formatted(i)))
            .toList();

    Map<String, Object> data = new HashMap<>();
    data.put("documents", documents);
    data.put("academicYear", "2025-2026");
    data.put("levelLabel", "BTP Informatique");
    data.put("levelCode", "BTP-INFO");

    byte[] pdfBytes = pdfGeneratorService.generateArPdf("enrollment-documents-ar", data);

    assertTrue(pdfBytes.length > 0);
    assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));

    try (PDDocument pdf = Loader.loadPDF(pdfBytes)) {
      assertTrue(
          pdf.getNumberOfPages() >= 2,
          "With > 8 documents, the two copies should be placed on separate pages without clipping");
      String text = extractVisualText(pdf);
      assertEquals(2, countOccurrences(text, "BTP Informatique"), "Both copies display levelLabel");
      assertEquals(2, countOccurrences(text, "2025-2026"), "Both copies display academicYear");
      for (int i = 1; i <= 12; i++) {
        assertEquals(
            2,
            countOccurrences(text, "DOC-%02d".formatted(i)),
            "Document #" + i + " should appear in both copies without truncation");
        assertTrue(
            text.contains(String.valueOf(100 + i)),
            "Quantity for document #" + i + " should be present in the PDF");
      }
    }
  }

  @Test
  void generateArPdf_withEightDocuments_shouldFitBothCopiesOnOneA4PageAndRenderLevelLabel()
      throws IOException {
    List<EnrollmentDocumentResponse> documents =
        IntStream.rangeClosed(1, 8)
            .mapToObj(i -> buildDocument(i, "وثيقة رقم " + i + " " + "ITEM-%02d".formatted(i)))
            .toList();

    Map<String, Object> data = new HashMap<>();
    data.put("documents", documents);
    data.put("academicYear", "2025-2026");
    data.put("levelLabel", "CAP Comptabilité");
    data.put("levelCode", "CAP-COMP");

    byte[] pdfBytes = pdfGeneratorService.generateArPdf("enrollment-documents-ar", data);

    try (PDDocument pdf = Loader.loadPDF(pdfBytes)) {
      assertEquals(1, pdf.getNumberOfPages(), "Both copies should fit cleanly on 1 A4 page");
      String text = extractVisualText(pdf);
      assertEquals(2, countOccurrences(text, "CAP Comptabilité"), "Both copies display levelLabel");
      assertEquals(2, countOccurrences(text, "2025-2026"), "Both copies display academicYear");
      for (int i = 1; i <= 8; i++) {
        assertEquals(
            2,
            countOccurrences(text, "ITEM-%02d".formatted(i)),
            "Document #" + i + " appears twice");
      }
    }
  }

  @Test
  void generateArPdf_whenLevelLabelIsNull_shouldOmitLevelTitleLine() throws IOException {
    List<EnrollmentDocumentResponse> documents =
        List.of(buildDocument(1, "شهادة الميلاد"), buildDocument(2, "نسخة من البطاقة"));

    Map<String, Object> data = new HashMap<>();
    data.put("documents", documents);
    data.put("academicYear", "2025-2026");
    data.put("levelLabel", null);
    data.put("levelCode", null);

    byte[] pdfBytes = pdfGeneratorService.generateArPdf("enrollment-documents-ar", data);

    try (PDDocument pdf = Loader.loadPDF(pdfBytes)) {
      assertEquals(1, pdf.getNumberOfPages());
      String text = extractVisualText(pdf);
      assertEquals(2, countOccurrences(text, "2025-2026"));
      assertFalse(text.contains(":"));
    }
  }

  /**
   * Extracts rendered text ordered visually top-to-bottom, left-to-right by glyph coordinates,
   * bypassing PDFTextStripper's logical RTL re-ordering pass.
   */
  private String extractVisualText(PDDocument pdf) throws IOException {
    StringBuilder out = new StringBuilder();
    PDFTextStripper collector =
        new PDFTextStripper() {
          private final Map<Integer, List<TextPosition>> lines = new TreeMap<>();

          @Override
          protected void processTextPosition(TextPosition text) {
            int yBucket = Math.round(text.getYDirAdj() / 2.0f);
            lines.computeIfAbsent(yBucket, k -> new ArrayList<>()).add(text);
          }

          @Override
          protected void endPage(PDPage page) throws IOException {
            for (List<TextPosition> line : lines.values()) {
              line.sort(Comparator.comparingDouble(TextPosition::getXDirAdj));
              float prevEndX = Float.NaN;
              for (TextPosition tp : line) {
                if (!Float.isNaN(prevEndX) && (tp.getXDirAdj() - prevEndX) > 2.0f) {
                  out.append(' ');
                }
                out.append(tp.getUnicode());
                prevEndX = tp.getXDirAdj() + tp.getWidthDirAdj();
              }
              out.append('\n');
            }
            lines.clear();
            super.endPage(page);
          }
        };
    collector.getText(pdf);
    return out.toString();
  }

  private EnrollmentDocumentResponse buildDocument(int quantity, String labelAr) {
    return EnrollmentDocumentResponse.builder().quantity(quantity).labelAr(labelAr).build();
  }

  private int countOccurrences(String haystack, String needle) {
    int count = 0;
    int idx = 0;
    while ((idx = haystack.indexOf(needle, idx)) != -1) {
      count++;
      idx += needle.length();
    }
    return count;
  }
}
