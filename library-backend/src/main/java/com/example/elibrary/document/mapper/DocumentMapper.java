package com.example.elibrary.document.mapper;

import com.example.elibrary.category.mapper.CategoryMapper;
import com.example.elibrary.document.dto.DocumentDto;
import com.example.elibrary.document.model.Document;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.stream.Collectors;

public class DocumentMapper {

    private static final String DOWNLOAD_PATH = "/documents/download/";

    private DocumentMapper() {
    }

    public static DocumentDto toDocumentDto(Document doc, long favoriteCount) {
        if (doc == null) {
            return null;
        }
        DocumentDto dto = new DocumentDto();
        dto.setDocumentId(doc.getDocumentId());
        dto.setTitle(doc.getTitle());
        dto.setAuthor(doc.getAuthor());
        dto.setPublishYear(doc.getPublishYear());
        dto.setDescription(doc.getDescription());
        dto.setFavoriteCount(favoriteCount);

        if (StringUtils.hasText(doc.getFilePath())) {
            dto.setFileUrl(buildDownloadUrl(doc.getFilePath()));
        }

        if (StringUtils.hasText(doc.getCoverImage())) {
            dto.setCoverImageUrl(buildDownloadUrl(doc.getCoverImage()));
        }

        if (doc.getCategories() != null) {
            dto.setCategories(doc.getCategories().stream()
                    .map(CategoryMapper::toCategoryDto)
                    .collect(Collectors.toSet()));
        }

        return dto;
    }

    private static String buildDownloadUrl(String fileName) {
        if (RequestContextHolder.getRequestAttributes() != null) {
            return ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path(DOWNLOAD_PATH)
                    .path(fileName)
                    .toUriString();
        }
        return "/api" + DOWNLOAD_PATH + fileName;
    }
}
