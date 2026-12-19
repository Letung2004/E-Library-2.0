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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private static final long MAX_UPLOAD_BYTES = 100L * 1024 * 1024; // 100MB

    private final DocumentRepository documentRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final FavoriteDocumentRepository favoriteRepository;
    private final FileStorageService fileStorageService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    @CacheEvict(value = { "documents", "dashboardStats", "reports" }, allEntries = true)
    public Document createDocument(DocumentCreateRequest request, MultipartFile file, MultipartFile coverImage) {
        log.info("Creating document: {}", request.getTitle());

        validateFile(file);
        if (coverImage != null && !coverImage.isEmpty()) {
            validateCoverImage(coverImage);
        }

        // Validate categories BEFORE storing physical files to prevent orphan files on failure
        Set<Category> categories = new HashSet<>();
        if (request.getCategoryIds() != null && !request.getCategoryIds().isEmpty()) {
            categories = new HashSet<>(categoryRepository.findAllById(request.getCategoryIds()));
            if (categories.size() != request.getCategoryIds().size()) {
                throw new ResourceNotFoundException("Một hoặc nhiều danh mục không tồn tại");
            }
        }

        String filePath = fileStorageService.storeFile(file);
        String coverImagePath = (coverImage != null && !coverImage.isEmpty())
                ? fileStorageService.storeFile(coverImage)
                : null;

        Document doc = Document.builder()
                .title(request.getTitle())
                .author(request.getAuthor())
                .publishYear(request.getPublishYear())
                .description(request.getDescription())
                .filePath(filePath)
                .coverImage(coverImagePath)
                .categories(categories)
                .build();

        Document savedDoc = documentRepository.save(doc);
        log.info("Document created successfully with ID: {}", savedDoc.getDocumentId());
        return savedDoc;
    }

    @Transactional
    @CacheEvict(value = { "documents", "dashboardStats", "reports" }, allEntries = true)
    public DocumentDto createDocumentDto(DocumentCreateRequest request, MultipartFile file, MultipartFile coverImage) {
        Document savedDoc = createDocument(request, file, coverImage);
        return DocumentMapper.toDocumentDto(savedDoc, 0L);
    }

    @Transactional(readOnly = true)
    public Page<Document> findAll(String title, Pageable pageable) {
        if (StringUtils.hasText(title)) {
            log.info("Finding documents with title containing: {}", title);
            return documentRepository.findByTitleContainingIgnoreCaseWithCategories(title, pageable);
        }
        log.info("Finding all documents");
        return documentRepository.findAllWithCategories(pageable);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "documents", key = "'dto_page_' + #title + '_' + #pageable.pageNumber + '_' + #pageable.pageSize + '_' + #pageable.sort")
    public Page<DocumentDto> findAllDtos(String title, Pageable pageable) {
        Page<Document> documentPage = findAll(title, pageable);
        return mapPageToDto(documentPage);
    }

    @Transactional(readOnly = true)
    public Document findById(Integer id) {
        log.info("Finding document by ID: {}", id);
        return documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài liệu với ID: " + id));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "documents", key = "'dto_id_' + #id")
    public DocumentDto findDtoById(Integer id) {
        log.info("Finding document DTO by ID: {}", id);
        Document doc = documentRepository.findByIdWithCategories(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài liệu với ID: " + id));
        long favCount = favoriteRepository.countByDocument_DocumentId(id);
        return DocumentMapper.toDocumentDto(doc, favCount);
    }

    @Transactional
    @CacheEvict(value = { "documents", "dashboardStats", "reports" }, allEntries = true)
    public Document updateDocument(Integer documentId, DocumentUpdateRequest request) {
        log.info("Updating document with ID: {}", documentId);

        Document doc = findById(documentId);

        doc.setTitle(request.getTitle());
        doc.setAuthor(request.getAuthor());
        doc.setPublishYear(request.getPublishYear());
        doc.setDescription(request.getDescription());

        if (request.getCategoryIds() != null) {
            if (request.getCategoryIds().isEmpty()) {
                doc.getCategories().clear();
            } else {
                Set<Category> categories = new HashSet<>(categoryRepository.findAllById(request.getCategoryIds()));
                if (categories.size() != request.getCategoryIds().size()) {
                    throw new ResourceNotFoundException("Một hoặc nhiều danh mục không tồn tại");
                }
                doc.setCategories(categories);
            }
        }

        Document updatedDoc = documentRepository.save(doc);
        log.info("Document updated successfully: {}", documentId);
        return updatedDoc;
    }

    @Transactional
    @CacheEvict(value = { "documents", "dashboardStats", "reports" }, allEntries = true)
    public DocumentDto updateDocumentDto(Integer documentId, DocumentUpdateRequest request) {
        Document updatedDoc = updateDocument(documentId, request);
        long favCount = favoriteRepository.countByDocument_DocumentId(documentId);
        return DocumentMapper.toDocumentDto(updatedDoc, favCount);
    }

    @Transactional
    @CacheEvict(value = { "documents", "dashboardStats", "reports" }, allEntries = true)
    public void deleteDocument(Integer id) {
        log.info("Deleting document with ID: {}", id);

        Document doc = findById(id);
        String filePath = doc.getFilePath();
        String coverImage = doc.getCoverImage();

        // Remove dependent favorite records first to avoid FK constraint failure
        favoriteRepository.deleteByDocument_DocumentId(id);
        documentRepository.delete(doc);

        // Delete physical files from storage
        if (StringUtils.hasText(filePath)) {
            fileStorageService.deleteFile(filePath);
        }
        if (StringUtils.hasText(coverImage)) {
            fileStorageService.deleteFile(coverImage);
        }

        if (eventPublisher != null) {
            eventPublisher.publishEvent(new DocumentDeletedEvent(id));
        }

        log.info("Document deleted successfully: {}", id);
    }

    @Transactional(readOnly = true)
    public Page<Document> searchDocuments(String keyword, Pageable pageable) {
        log.info("Searching documents with keyword: {}", keyword);
        return documentRepository.findByTitleContainingIgnoreCaseWithCategories(keyword, pageable);
    }

    @Transactional(readOnly = true)
    public Page<DocumentDto> searchDocumentDtos(String keyword, Pageable pageable) {
        Page<Document> results = searchDocuments(keyword, pageable);
        return mapPageToDto(results);
    }

    private Page<DocumentDto> mapPageToDto(Page<Document> documentPage) {
        List<Integer> docIds = documentPage.getContent().stream()
                .map(Document::getDocumentId)
                .filter(Objects::nonNull)
                .toList();

        Map<Integer, Long> favCounts = new HashMap<>();
        if (!docIds.isEmpty()) {
            List<Object[]> rows = favoriteRepository.countFavoritesByDocumentIds(docIds);
            if (rows != null) {
                for (Object[] row : rows) {
                    if (row != null && row.length >= 2 && row[0] instanceof Integer docId && row[1] instanceof Number cnt) {
                        favCounts.put(docId, cnt.longValue());
                    }
                }
            }
        }

        return documentPage.map(doc ->
                DocumentMapper.toDocumentDto(doc, favCounts.getOrDefault(doc.getDocumentId(), 0L)));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "dashboardStats", key = "'dashboard_stats'")
    public DashboardStatsDto getDashboardStats() {
        log.info("Fetching dashboard statistics");
        long totalUsers = userRepository.count();
        long totalDocuments = documentRepository.count();
        long totalCategories = categoryRepository.count();

        return new DashboardStatsDto(totalUsers, totalDocuments, totalCategories);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File tài liệu không được để trống");
        }

        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new BadRequestException("File không được vượt quá 100MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !isAllowedContentType(contentType)) {
            throw new BadRequestException("Loại file không được hỗ trợ");
        }
    }

    private void validateCoverImage(MultipartFile coverImage) {
        if (coverImage.getSize() > MAX_UPLOAD_BYTES) {
            throw new BadRequestException("Ảnh bìa không được vượt quá 100MB");
        }
        String contentType = coverImage.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BadRequestException("Ảnh bìa phải có định dạng hình ảnh hợp lệ");
        }
    }

    private boolean isAllowedContentType(String contentType) {
        return contentType.startsWith("application/pdf") ||
                contentType.startsWith("image/") ||
                contentType.startsWith("text/") ||
                contentType.contains("msword") ||
                contentType.contains("ms-excel") ||
                contentType.contains("ms-powerpoint") ||
                contentType.contains("document") ||
                contentType.contains("spreadsheet") ||
                contentType.contains("presentation");
    }
}
