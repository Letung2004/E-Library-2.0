package com.example.elibrary.document.service;

import com.example.elibrary.common.exception.ResourceNotFoundException;
import com.example.elibrary.document.dto.DocumentDto;
import com.example.elibrary.document.mapper.DocumentMapper;
import com.example.elibrary.document.model.Document;
import com.example.elibrary.document.model.FavoriteDocument;
import com.example.elibrary.document.repository.DocumentRepository;
import com.example.elibrary.document.repository.FavoriteDocumentRepository;
import com.example.elibrary.user.model.User;
import com.example.elibrary.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final FavoriteDocumentRepository favoriteRepository;
    private final UserService userService;
    private final DocumentRepository documentRepository;

    @Transactional
    @CacheEvict(value = "documents", allEntries = true)
    public void addFavorite(Integer documentId) {
        User currentUser = userService.getCurrentUser();
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài liệu với ID: " + documentId));

        if (favoriteRepository.findByUser_UserIdAndDocument_DocumentId(currentUser.getUserId(), documentId)
                .isPresent()) {
            return;
        }

        FavoriteDocument favorite = new FavoriteDocument();
        favorite.setUser(currentUser);
        favorite.setDocument(document);

        favoriteRepository.save(favorite);
    }

    @Transactional
    @CacheEvict(value = "documents", allEntries = true)
    public void removeFavorite(Integer documentId) {
        User currentUser = userService.getCurrentUser();

        FavoriteDocument favorite = favoriteRepository
                .findByUser_UserIdAndDocument_DocumentId(currentUser.getUserId(), documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Tài liệu không có trong danh sách yêu thích"));

        favoriteRepository.delete(favorite);
    }

    @Transactional(readOnly = true)
    public List<Document> getFavoritesForCurrentUser() {
        User currentUser = userService.getCurrentUser();
        return favoriteRepository.findByUserIdWithDocumentAndCategories(currentUser.getUserId())
                .stream()
                .map(FavoriteDocument::getDocument)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DocumentDto> getFavoriteDtosForCurrentUser() {
        List<Document> docs = getFavoritesForCurrentUser();
        List<Integer> docIds = docs.stream()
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

        return docs.stream()
                .map(doc -> DocumentMapper.toDocumentDto(doc, favCounts.getOrDefault(doc.getDocumentId(), 0L)))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public long getFavoriteCount(Integer documentId) {
        return favoriteRepository.countByDocument_DocumentId(documentId);
    }
}
