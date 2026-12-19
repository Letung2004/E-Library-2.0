package com.example.elibrary.ai.service;

import com.example.elibrary.common.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class PdfTextExtractorService {

    public record PageContent(int pageNumber, String text) {
    }

    public List<PageContent> extractPages(Resource pdfResource) {
        if (pdfResource == null) {
            throw new BadRequestException("Không tìm thấy dữ liệu tệp PDF để trích xuất văn bản");
        }

        try (InputStream inputStream = pdfResource.getInputStream();
             PDDocument document = PDDocument.load(inputStream)) {

            int totalPages = document.getNumberOfPages();
            if (totalPages <= 0) {
                throw new BadRequestException("Tệp PDF không có trang nội dung nào");
            }

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);

            List<PageContent> pages = new ArrayList<>(totalPages);
            boolean hasAnyText = false;

            for (int page = 1; page <= totalPages; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);

                String rawPageText = stripper.getText(document);
                String normalizedText = normalizePageText(rawPageText);
                if (StringUtils.hasText(normalizedText)) {
                    hasAnyText = true;
                }
                pages.add(new PageContent(page, normalizedText));
            }

            if (!hasAnyText) {
                throw new BadRequestException(
                        "Không thể trích xuất văn bản từ tệp PDF (tài liệu có thể là bản scan ảnh chưa OCR hoặc không chứa nội dung chữ)");
            }

            log.info("Extracted text from PDF successfully: {} pages", totalPages);
            return pages;
        } catch (InvalidPasswordException ex) {
            log.warn("Encrypted PDF rejected during extraction: {}", ex.getMessage());
            throw new BadRequestException("Tệp PDF được đặt mật khẩu bảo vệ nên không thể trích xuất văn bản");
        } catch (IOException ex) {
            log.error("Failed to parse PDF stream", ex);
            throw new BadRequestException("Tệp PDF bị lỗi hoặc không đúng định dạng nên không thể đọc nội dung");
        }
    }

    String normalizePageText(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }

        String cleaned = raw
                .replace("\u0000", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[\\p{Cntrl}&&[^\n\t]]", "")
                .replaceAll("[ \\t\\u00A0]+", " ");

        String[] lines = cleaned.split("\n");
        StringBuilder sb = new StringBuilder(cleaned.length());
        int consecutiveBlankLines = 0;

        for (String line : lines) {
            String trimmedLine = line.trim();
            if (trimmedLine.isEmpty()) {
                consecutiveBlankLines++;
                if (consecutiveBlankLines <= 1 && sb.length() > 0) {
                    sb.append('\n');
                }
            } else {
                consecutiveBlankLines = 0;
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') {
                    sb.append('\n');
                } else if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\n'
                        && (sb.length() < 2 || sb.charAt(sb.length() - 2) != '\n')) {
                    sb.append('\n');
                }
                sb.append(trimmedLine);
            }
        }

        return sb.toString().trim();
    }
}
