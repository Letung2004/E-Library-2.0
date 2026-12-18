package com.example.elibrary.document.controller;

import com.example.elibrary.common.constants.AppConstants;
import com.example.elibrary.common.dto.ApiResponse;
import com.example.elibrary.common.storage.FileStorageService;
import com.example.elibrary.document.dto.DocumentCreateRequest;
import com.example.elibrary.document.dto.DocumentDto;
import com.example.elibrary.document.dto.DocumentUpdateRequest;
import com.example.elibrary.document.service.DocumentService;
import com.example.elibrary.report.dto.DashboardStatsDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/documents")
@RequiredArgsConstructor
@Validated
@Slf4j
public class DocumentController {

    private final DocumentService documentService;
    private final FileStorageService fileStorageService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<DocumentDto>>> getAllDocuments(
            @RequestParam(required = false) String title,
            Pageable pageable) {
        log.info("Fetching documents with title filter: {}", title);
        Page<DocumentDto> dtoPage = documentService.findAllDtos(title, pageable);
        return ResponseEntity.ok(ApiResponse.success(dtoPage));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DocumentDto>> getDocumentById(@PathVariable @NotNull Integer id) {
        log.info("Fetching document with id: {}", id);
        DocumentDto dto = documentService.findDtoById(id);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @GetMapping("/download/{fileName:.+}")
    public ResponseEntity<Resource> downloadFile(@PathVariable String fileName) {
        log.info("Downloading file: {}", fileName);
        Resource resource = fileStorageService.loadFileAsResource(fileName);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }

    @GetMapping("/view/{fileName:.+}")
    public ResponseEntity<Resource> viewFile(@PathVariable String fileName) {
        log.info("Viewing file: {}", fileName);
        Resource resource = fileStorageService.loadFileAsResource(fileName);
        String contentType = determineContentType(fileName);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header("Accept-Ranges", "bytes")
                .header("Access-Control-Allow-Origin", "*")
                .header("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS")
                .header("Access-Control-Allow-Headers", "Content-Type, Range")
                .body(resource);
    }

    @GetMapping("/preview/{fileName:.+}")
    public ResponseEntity<String> previewFile(@PathVariable String fileName) {
        log.info("Previewing file: {}", fileName);
        String html = generatePreviewHtml(fileName);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(html);
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Page<DocumentDto>>> searchDocuments(
            @RequestParam("keyword") String keyword,
            Pageable pageable) {
        log.info("Searching documents with keyword: {}", keyword);
        Page<DocumentDto> dtos = documentService.searchDocumentDtos(keyword, pageable);
        return ResponseEntity.ok(ApiResponse.success(dtos));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('QUAN_TRI_VIEN')")
    public ResponseEntity<ApiResponse<DashboardStatsDto>> getDashboardStats() {
        log.info("Fetching dashboard statistics");
        DashboardStatsDto stats = documentService.getDashboardStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    @PostMapping(consumes = { MediaType.MULTIPART_FORM_DATA_VALUE })
    @PreAuthorize("hasRole('QUAN_TRI_VIEN')")
    public ResponseEntity<ApiResponse<DocumentDto>> createDocument(
            @RequestPart("docInfo") @Valid DocumentCreateRequest createRequest,
            @RequestPart("file") MultipartFile file,
            @RequestPart(value = "coverImage", required = false) MultipartFile coverImage) {
        log.info("Creating new document: {}", createRequest.getTitle());
        DocumentDto createdDto = documentService.createDocumentDto(createRequest, file, coverImage);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(createdDto, AppConstants.DOCUMENT_CREATED));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('QUAN_TRI_VIEN')")
    public ResponseEntity<ApiResponse<DocumentDto>> updateDocument(
            @PathVariable Integer id,
            @RequestBody @Valid DocumentUpdateRequest updateRequest) {
        log.info("Updating document with id: {}", id);
        DocumentDto updatedDto = documentService.updateDocumentDto(id, updateRequest);
        return ResponseEntity.ok(
                ApiResponse.success(updatedDto, AppConstants.DOCUMENT_UPDATED));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('QUAN_TRI_VIEN')")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(@PathVariable Integer id) {
        log.info("Deleting document with id: {}", id);
        documentService.deleteDocument(id);
        return ResponseEntity.ok(ApiResponse.success(null, AppConstants.DOCUMENT_DELETED));
    }

    private String determineContentType(String fileName) {
        int dotIndex = fileName.lastIndexOf(".");
        String extension = dotIndex != -1 ? fileName.substring(dotIndex + 1).toLowerCase() : "";
        return switch (extension) {
            case "pdf" -> "application/pdf";
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "txt" -> "text/plain";
            case "html", "htm" -> "text/html";
            case "doc" -> "application/msword";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xls" -> "application/vnd.ms-excel";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "ppt" -> "application/vnd.ms-powerpoint";
            case "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            default -> "application/octet-stream";
        };
    }

    private String generatePreviewHtml(String fileName) {
        int dotIndex = fileName.lastIndexOf(".");
        String extension = dotIndex != -1 ? fileName.substring(dotIndex + 1).toLowerCase() : "";
        String fileUrl = (RequestContextHolder.getRequestAttributes() != null)
                ? ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path("/documents/view/")
                        .path(fileName)
                        .toUriString()
                : "/api/documents/view/" + fileName;

        String baseStyle = "margin:0; padding:0;";
        String iframeStyle = "border:none; position:absolute; top:0; left:0; width:100vw; height:100vh;";

        return switch (extension) {
            case "jpg", "jpeg", "png", "gif", "webp" -> String.format(
                    "<!DOCTYPE html><html><head><title>Image Viewer</title></head><body style='%s display:flex; justify-content:center; align-items:center; height:100vh; background:#f0f0f0;'>"
                            + "<img src='%s' style='max-width:100%%; max-height:100%%; object-fit:contain;' /></body></html>",
                    baseStyle, fileUrl);
            default -> String.format(
                    "<!DOCTYPE html><html><head><title>Document Viewer</title></head><body style='%s'>"
                            + "<iframe src='%s' width='100%%' height='100%%' style='%s'></iframe></body></html>",
                    baseStyle, fileUrl, iframeStyle);
        };
    }
}
