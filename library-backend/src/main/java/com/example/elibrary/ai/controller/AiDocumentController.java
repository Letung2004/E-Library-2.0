package com.example.elibrary.ai.controller;

import com.example.elibrary.ai.dto.ChatRequest;
import com.example.elibrary.ai.dto.ChatResponse;
import com.example.elibrary.ai.dto.IndexStatusResponse;
import com.example.elibrary.ai.dto.IngestResponse;
import com.example.elibrary.ai.service.RagChatService;
import com.example.elibrary.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai/documents")
@RequiredArgsConstructor
@Validated
@Slf4j
@Tag(name = "AI RAG Chat", description = "Lập chỉ mục vector và hỏi đáp trực tiếp trên tài liệu PDF với Gemini AI")
public class AiDocumentController {

    private final RagChatService ragChatService;

    @GetMapping("/{documentId}/status")
    @Operation(summary = "Kiểm tra trạng thái lập chỉ mục AI của tài liệu")
    public ResponseEntity<ApiResponse<IndexStatusResponse>> getDocumentIndexStatus(
            @PathVariable @NotNull Integer documentId) {
        log.debug("Checking AI index status for document id: {}", documentId);
        IndexStatusResponse status = ragChatService.getIndexStatus(documentId);
        return ResponseEntity.ok(ApiResponse.success(status));
    }

    @PostMapping("/{documentId}/ingest")
    @PreAuthorize("hasRole('QUAN_TRI_VIEN')")
    @Operation(summary = "Trích xuất PDF, sinh embedding Gemini và lưu chỉ mục Vector Store (Chỉ Quản trị viên)")
    public ResponseEntity<ApiResponse<IngestResponse>> ingestDocument(
            @PathVariable @NotNull Integer documentId) {
        log.info("Admin triggered AI ingestion for document id: {}", documentId);
        IngestResponse response = ragChatService.ingestDocument(documentId);
        return ResponseEntity.ok(ApiResponse.success(response, "Lập chỉ mục AI cho tài liệu thành công"));
    }

    @PostMapping("/{documentId}/chat")
    @Operation(summary = "Đặt câu hỏi và nhận câu trả lời kèm trích dẫn số trang từ tài liệu PDF")
    public ResponseEntity<ApiResponse<ChatResponse>> chatWithDocument(
            @PathVariable @NotNull Integer documentId,
            @Valid @RequestBody ChatRequest request) {
        log.info("User submitted AI RAG question for document id: {}", documentId);
        ChatResponse response = ragChatService.chatWithDocument(documentId, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
