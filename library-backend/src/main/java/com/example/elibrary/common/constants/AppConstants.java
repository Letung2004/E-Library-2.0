package com.example.elibrary.common.constants;

public final class AppConstants {

    // API Messages
    public static final String SUCCESS = "Thành công";
    public static final String DOCUMENT_CREATED = "Tài liệu đã được tạo thành công";
    public static final String DOCUMENT_UPDATED = "Tài liệu đã được cập nhật thành công";
    public static final String DOCUMENT_DELETED = "Tài liệu đã được xóa thành công";
    public static final String DOCUMENT_NOT_FOUND = "Không tìm thấy tài liệu";

    // File Constants
    public static final long MAX_FILE_SIZE = 100L * 1024 * 1024; // 100MB
    public static final String[] ALLOWED_FILE_TYPES = {
            "application/pdf",
            "image/jpeg",
            "image/png",
            "image/gif",
            "text/plain",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    };

    // Cache Names
    public static final String CACHE_DOCUMENTS = "documents";
    public static final String CACHE_CATEGORIES = "categories";
    public static final String CACHE_USERS = "users";
    public static final String CACHE_DASHBOARD_STATS = "dashboardStats";
    public static final String CACHE_REPORTS = "reports";

    // Security
    public static final String ROLE_ADMIN = "QUAN_TRI_VIEN";
    public static final String ROLE_USER = "DOC_GIA";

    // Pagination
    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 100;

    private AppConstants() {
        // Private constructor to prevent instantiation
    }
}
