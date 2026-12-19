package com.example.elibrary.document.service;

import com.example.elibrary.category.model.Category;
import com.example.elibrary.category.repository.CategoryRepository;
import com.example.elibrary.common.exception.BadRequestException;
import com.example.elibrary.common.exception.ResourceNotFoundException;
import com.example.elibrary.common.storage.FileStorageService;
import com.example.elibrary.document.dto.DocumentCreateRequest;
import com.example.elibrary.document.dto.DocumentDto;
import com.example.elibrary.document.dto.DocumentUpdateRequest;
import com.example.elibrary.document.event.DocumentDeletedEvent;
import com.example.elibrary.document.mapper.DocumentMapper;
import com.example.elibrary.document.model.Document;
import com.example.elibrary.document.repository.DocumentRepository;
import com.example.elibrary.document.repository.FavoriteDocumentRepository;
import com.example.elibrary.report.dto.DashboardStatsDto;
import com.example.elibrary.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FavoriteDocumentRepository favoriteRepository;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DocumentService documentService;

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("Tạo tài liệu thành công lưu cả file gốc và ảnh bìa, gắn đúng danh mục")
    void createDocument_ValidInputs_StoresFilesAndSavesDocument() {
        Category cat = Category.builder().categoryId(1).categoryName("CNTT").build();
        DocumentCreateRequest request = new DocumentCreateRequest(
                "Spring Boot Thực Chiến",
                "Nguyễn Văn B",
                2025,
                "Sách hướng dẫn Spring Boot 3",
                Set.of(1),
                "spring.pdf");

        MockMultipartFile pdfFile = new MockMultipartFile(
                "file", "spring.pdf", "application/pdf", "dummy-pdf-bytes".getBytes());
        MockMultipartFile coverFile = new MockMultipartFile(
                "coverImage", "cover.png", "image/png", "dummy-image-bytes".getBytes());

        when(categoryRepository.findAllById(Set.of(1))).thenReturn(List.of(cat));
        when(fileStorageService.storeFile(pdfFile)).thenReturn("uuid_spring.pdf");
        when(fileStorageService.storeFile(coverFile)).thenReturn("uuid_cover.png");
        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setDocumentId(100);
            return d;
        });

        Document created = documentService.createDocument(request, pdfFile, coverFile);

        assertNotNull(created);
        assertEquals(100, created.getDocumentId());
        assertEquals("uuid_spring.pdf", created.getFilePath());
        assertEquals("uuid_cover.png", created.getCoverImage());
        assertEquals(1, created.getCategories().size());
    }

    @Test
    @DisplayName("Tạo tài liệu với categoryId không tồn tại ném ResourceNotFoundException trước khi lưu file vật lý")
    void createDocument_InvalidCategory_ThrowsNotFoundWithoutStoringFile() {
        DocumentCreateRequest request = new DocumentCreateRequest(
                "Java Core", "Tác giả", 2024, "Mô tả", Set.of(999), null);
        MockMultipartFile pdfFile = new MockMultipartFile(
                "file", "java.pdf", "application/pdf", "pdf-content".getBytes());

        when(categoryRepository.findAllById(Set.of(999))).thenReturn(List.of());

        assertThrows(ResourceNotFoundException.class,
                () -> documentService.createDocument(request, pdfFile, null));

        verify(fileStorageService, never()).storeFile(any());
        verify(documentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Tạo tài liệu với file rỗng ném BadRequestException")
    void createDocument_EmptyFile_ThrowsBadRequestException() {
        DocumentCreateRequest request = new DocumentCreateRequest(
                "Java Core", "Tác giả", 2024, "Mô tả", Set.of(1), null);
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file", "empty.pdf", "application/pdf", new byte[0]);

        assertThrows(BadRequestException.class,
                () -> documentService.createDocument(request, emptyFile, null));
    }

    @Test
    @DisplayName("Xóa tài liệu xóa bản ghi yêu thích và xóa cả filePath lẫn coverImage trên ổ đĩa")
    void deleteDocument_WithCoverImage_DeletesDbRecordAndBothPhysicalFiles() {
        Document doc = Document.builder()
                .documentId(5)
                .title("Clean Architecture")
                .filePath("uuid_clean_arch.pdf")
                .coverImage("uuid_clean_arch_cover.jpg")
                .build();

        when(documentRepository.findById(5)).thenReturn(Optional.of(doc));

        documentService.deleteDocument(5);

        verify(favoriteRepository).deleteByDocument_DocumentId(5);
        verify(documentRepository).delete(doc);
        verify(fileStorageService).deleteFile("uuid_clean_arch.pdf");
        verify(fileStorageService).deleteFile("uuid_clean_arch_cover.jpg");
        verify(eventPublisher).publishEvent(new DocumentDeletedEvent(5));
    }

    @Test
    @DisplayName("Xóa tài liệu không có coverImage chỉ xóa file gốc")
    void deleteDocument_WithoutCoverImage_DeletesOnlyDocumentFile() {
        Document doc = Document.builder()
                .documentId(6)
                .title("No Cover Doc")
                .filePath("uuid_nocover.pdf")
                .coverImage(null)
                .build();

        when(documentRepository.findById(6)).thenReturn(Optional.of(doc));

        documentService.deleteDocument(6);

        verify(documentRepository).delete(doc);
        verify(fileStorageService).deleteFile("uuid_nocover.pdf");
        verify(eventPublisher).publishEvent(new DocumentDeletedEvent(6));
    }

    @Test
    @DisplayName("Cập nhật tài liệu cập nhật đúng thông tin metadata và danh sách danh mục")
    void updateDocument_ValidRequest_UpdatesFieldsAndCategories() {
        Category oldCat = Category.builder().categoryId(1).categoryName("Cũ").build();
        Category newCat = Category.builder().categoryId(2).categoryName("Mới").build();
        Document existing = Document.builder()
                .documentId(10)
                .title("Tiêu đề cũ")
                .author("Tác giả cũ")
                .publishYear(2020)
                .categories(new HashSet<>(Set.of(oldCat)))
                .filePath("uuid_file.pdf")
                .build();

        DocumentUpdateRequest updateRequest = new DocumentUpdateRequest(
                "Tiêu đề mới", "Tác giả mới", 2026, "Mô tả mới", Set.of(2));

        when(documentRepository.findById(10)).thenReturn(Optional.of(existing));
        when(categoryRepository.findAllById(Set.of(2))).thenReturn(List.of(newCat));
        when(documentRepository.save(existing)).thenReturn(existing);

        Document updated = documentService.updateDocument(10, updateRequest);

        assertEquals("Tiêu đề mới", updated.getTitle());
        assertEquals("Tác giả mới", updated.getAuthor());
        assertEquals(2026, updated.getPublishYear());
        assertEquals(Set.of(newCat), updated.getCategories());
    }

    @Test
    @DisplayName("getDashboardStats trả về đúng thứ tự (totalUsers, totalDocuments, totalCategories)")
    void getDashboardStats_ReturnsAccurateOrderOfCounts() {
        when(userRepository.count()).thenReturn(15L);
        when(documentRepository.count()).thenReturn(120L);
        when(categoryRepository.count()).thenReturn(8L);

        DashboardStatsDto stats = documentService.getDashboardStats();

        assertEquals(15L, stats.getTotalUsers());
        assertEquals(120L, stats.getTotalDocuments());
        assertEquals(8L, stats.getTotalCategories());
    }

    @Test
    @DisplayName("DocumentMapper sinh fileUrl và coverImageUrl chuẩn /api/documents/download/... không lặp /api/api/")
    void documentMapper_WithContextPathApi_DoesNotDuplicateApiPrefix() {
        MockHttpServletRequest servletRequest = new MockHttpServletRequest();
        servletRequest.setScheme("http");
        servletRequest.setServerName("localhost");
        servletRequest.setServerPort(8080);
        servletRequest.setContextPath("/api");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(servletRequest));

        Document doc = Document.builder()
                .documentId(1)
                .title("Test URL")
                .filePath("uuid_book.pdf")
                .coverImage("uuid_cover.png")
                .build();

        DocumentDto dto = DocumentMapper.toDocumentDto(doc, 7L);

        assertEquals("http://localhost:8080/api/documents/download/uuid_book.pdf", dto.getFileUrl());
        assertEquals("http://localhost:8080/api/documents/download/uuid_cover.png", dto.getCoverImageUrl());
        assertFalse(dto.getFileUrl().contains("/api/api/"));
    }

    @Test
    @DisplayName("findAllDtos và findDtoById giữ nguyên đầy đủ danh mục (categories) kể cả khi có liên kết hai chiều Document <-> Category")
    void findDtos_BidirectionalDocumentCategory_PreservesCategoriesAndFavoriteCounts() {
        Category cat = Category.builder()
                .categoryId(1)
                .categoryName("Công nghệ thông tin")
                .description("Tài liệu CNTT")
                .build();

        Document doc = Document.builder()
                .documentId(1)
                .title("Tài liệu kiểm thử E-Library 2.0")
                .author("Admin E2E")
                .publishYear(2026)
                .filePath("uuid_doc.pdf")
                .build();

        // Thiết lập liên kết hai chiều để đảm bảo equals/hashCode không gây vòng lặp hoặc mất phần tử
        doc.getCategories().add(cat);
        cat.getDocuments().add(doc);

        PageRequest pageable = PageRequest.of(0, 12);
        when(documentRepository.findAllWithCategories(pageable))
                .thenReturn(new PageImpl<>(List.of(doc), pageable, 1));
        when(favoriteRepository.countFavoritesByDocumentIds(List.of(1)))
                .thenReturn(List.<Object[]>of(new Object[]{ 1, 5L }));
        when(documentRepository.findByIdWithCategories(1))
                .thenReturn(Optional.of(doc));
        when(favoriteRepository.countByDocument_DocumentId(1)).thenReturn(5L);

        Page<DocumentDto> pageResult = documentService.findAllDtos(null, pageable);
        DocumentDto singleResult = documentService.findDtoById(1);

        assertEquals(1, pageResult.getTotalElements());
        DocumentDto pageItem = pageResult.getContent().get(0);
        assertEquals(5L, pageItem.getFavoriteCount());
        assertNotNull(pageItem.getCategories());
        assertEquals(1, pageItem.getCategories().size());
        assertTrue(pageItem.getCategories().stream()
                .anyMatch(c -> c.getCategoryId().equals(1) && "Công nghệ thông tin".equals(c.getCategoryName())));

        assertNotNull(singleResult.getCategories());
        assertEquals(1, singleResult.getCategories().size());
        assertEquals(5L, singleResult.getFavoriteCount());
    }
}
