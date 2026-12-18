package com.example.elibrary.document.repository;

import com.example.elibrary.document.model.ActionType;
import com.example.elibrary.document.model.UserAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository để truy cập dữ liệu hành động của người dùng (UserAction).
 */
@Repository
public interface UserActionRepository extends JpaRepository<UserAction, Integer> {

    /**
     * Tìm tất cả các hành động của một người dùng cụ thể.
     * 
     * @param userId ID của người dùng
     * @return Danh sách các hành động
     */
    List<UserAction> findByUser_UserId(Integer userId);

    /**
     * Đếm số lượng hành động của một loại cụ thể trên một tài liệu.
     * Ví dụ: đếm số lượt tải (DOWNLOAD) của một tài liệu.
     * 
     * @param documentId ID của tài liệu
     * @param actionType Loại hành động (VIEW, DOWNLOAD, ...)
     * @return Số lượng hành động
     */
    long countByDocument_DocumentIdAndActionType(Integer documentId, ActionType actionType);
}