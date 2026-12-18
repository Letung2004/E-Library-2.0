# 02. Thiết kế Cơ sở Dữ liệu & Sơ đồ ERD — E-Library 2.0

> **Hệ quản trị CSDL:** MySQL 8.0 (`elibrary_db` — `utf8mb4_unicode_ci`) · **ORM:** Spring Data JPA / Hibernate 6  
> **Điều hướng tài liệu:** [Trang chủ README](../README.md) · [01. Kiến trúc](./01-architecture.md) · **02. Cơ sở dữ liệu & ERD** · [03. API Reference](./03-api-reference.md) · [04. Kiểm thử & QA](./04-testing-qa.md) · [05. Cài đặt & Triển khai](./05-deployment.md) · [06. Nhật ký & Lộ trình](./06-changelog-and-roadmap.md)

---

## 1. Sơ đồ Thực thể - Liên kết (Entity-Relationship Diagram)

Sơ đồ dưới đây được trích xuất chính xác 100% từ **6 JPA Entities** (`User`, `Category`, `Document`, `FavoriteDocument`, `UserAction`, `Report`) và **1 bảng liên kết trung gian** (`document_category`) trong gói `com.example.elibrary.model`:

```mermaid
erDiagram
    users ||--o{ favorite_documents : "yeu_thich"
    documents ||--o{ favorite_documents : "duoc_yeu_thich"
    users ||--o{ user_actions : "thuc_hien"
    documents ||--o{ user_actions : "tac_dong_len"
    documents ||--o{ document_category : "phan_loai_vao"
    categories ||--o{ document_category : "chua_tai_lieu"

    users {
        INT user_id PK "AUTO_INCREMENT"
        VARCHAR username UK "NOT NULL"
        VARCHAR password "NOT NULL (BCrypt strength 12)"
        VARCHAR email UK "NOT NULL"
        VARCHAR role "NOT NULL (QUAN_TRI_VIEN | DOC_GIA)"
        VARCHAR status "NOT NULL (ACTIVE | INACTIVE | BLOCKED)"
        VARCHAR full_name "NULL"
    }

    categories {
        INT category_id PK "AUTO_INCREMENT"
        VARCHAR category_name UK "NOT NULL, length 100"
        TEXT description "NULL"
    }

    documents {
        INT document_id PK "AUTO_INCREMENT"
        VARCHAR title "NOT NULL, length 500"
        VARCHAR author "NULL, length 255"
        INT publish_year "NULL"
        TEXT description "NULL (@Lob)"
        VARCHAR file_path "NOT NULL (UUID_filename)"
        VARCHAR cover_image "NULL (UUID_filename)"
        DATETIME created_at "NOT NULL, updatable=false"
        DATETIME updated_at "NULL"
    }

    document_category {
        INT document_id PK,FK "FK -> documents.document_id"
        INT category_id PK,FK "FK -> categories.category_id"
    }

    favorite_documents {
        INT user_id PK,FK "FK -> users.user_id"
        INT document_id PK,FK "FK -> documents.document_id"
        DATETIME favorited_at "NOT NULL, updatable=false"
    }

    user_actions {
        INT action_id PK "AUTO_INCREMENT"
        INT user_id FK "NOT NULL -> users.user_id"
        INT document_id FK "NOT NULL -> documents.document_id"
        VARCHAR action_type "NOT NULL (DOWNLOAD | VIEW | UPLOAD)"
        DATETIME action_date "NOT NULL, updatable=false"
    }

    reports {
        INT report_id PK "AUTO_INCREMENT"
        VARCHAR report_type "NOT NULL"
        LONGTEXT report_data "NULL (@Lob JSON)"
        DATETIME created_at "NOT NULL, updatable=false"
    }
```

---

## 2. Từ điển Dữ liệu & Đặc tả Các Bảng Vật lý

### 2.1. Tổng quan 7 Bảng trong `elibrary_db`

| STT | Tên Bảng Vật lý | JPA Entity / Mapping | Khóa chính (PK) | Khóa ngoại (FK) & Ràng buộc | Trạng thái Sử dụng Thực tế |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 1 | `users` | `User.java` | `user_id` (`INT`, Identity) | `UNIQUE(username)`, `UNIQUE(email)` | **Đang hoạt động** (`AuthService`, `UserService`, `ReportService`, `DataInitializer`) |
| 2 | `categories` | `Category.java` | `category_id` (`INT`, Identity) | `UNIQUE(category_name)` | **Đang hoạt động** (`CategoryService`, `DocumentService`, `ReportService`) |
| 3 | `documents` | `Document.java` | `document_id` (`INT`, Identity) | Owning side của bảng nối `document_category` | **Đang hoạt động** (`DocumentService`, `FavoriteService`, `ReportService`) |
| 4 | `document_category` | `@JoinTable` trên `Document.categories` | `(document_id, category_id)` | `document_id -> documents`, `category_id -> categories` | **Đang hoạt động** (Lưu liên kết N-N Tài liệu ↔ Danh mục) |
| 5 | `favorite_documents` | `FavoriteDocument.java` (`@IdClass`) | `(user_id, document_id)` | `user_id -> users`, `document_id -> documents` | **Đang hoạt động** (`FavoriteService`, `DocumentService`) |
| 6 | `user_actions` | `UserAction.java` | `action_id` (`INT`, Identity) | `user_id -> users`, `document_id -> documents` | **Dự phòng Phase 2** *(Đã có Entity & `UserActionRepository`, chưa gọi ở Service)* |
| 7 | `reports` | `Report.java` | `report_id` (`INT`, Identity) | Độc lập (lưu snapshot thống kê dạng `@Lob`) | **Dự phòng Phase 2** *(Đã có Entity & `ReportRepository`; `ReportService` hiện truy vấn thống kê trực tiếp)* |

> [!NOTE]
> Hệ thống hiện tại **không có bảng báo cáo vi phạm nội dung**. Bảng `reports` và các lớp `ReportController` / `ReportService` phục vụ chức năng **Báo cáo thống kê quản trị & Xuất tệp CSV**.

---

### 2.2. Đặc tả Chi tiết Từng Thực thể

#### Bảng `users` (`User.java`)
Lưu thông tin tài khoản, thông tin xác thực, phân quyền và trạng thái hoạt động của người dùng.
- `user_id` (`Integer`, `@Id`, `GenerationType.IDENTITY`): Định danh duy nhất người dùng.
- `username` (`String`, `nullable = false`, `unique = true`): Tên đăng nhập.
- `password` (`String`, `nullable = false`): Mật khẩu đã băm bằng `BCryptPasswordEncoder(12)`.
- `email` (`String`, `nullable = false`, `unique = true`): Địa chỉ email (hỗ trợ dùng để đăng nhập tương đương `username`).
- `role` (`Role`, `@Enumerated(EnumType.STRING)`, `nullable = false`): Vai trò phân quyền (`QUAN_TRI_VIEN` hoặc `DOC_GIA`).
- `status` (`UserStatus`, `@Enumerated(EnumType.STRING)`, `nullable = false`, mặc định `ACTIVE`): Trạng thái tài khoản (`ACTIVE`, `INACTIVE`, `BLOCKED`).
- `full_name` (`String`, nullable): Họ và tên hiển thị.

#### Bảng `documents` (`Document.java`)
Lưu metadata của tài liệu số và tên tệp vật lý đã chuẩn hóa kèm tiền tố `UUID_` trong thư mục `uploads/`.
- `document_id` (`Integer`, `@Id`, `GenerationType.IDENTITY`): Định danh tài liệu.
- `title` (`String`, `nullable = false`, `length = 500`): Tiêu đề tài liệu.
- `author` (`String`, `length = 255`): Tên tác giả.
- `publish_year` (`Integer`): Năm xuất bản (kiểm tra `@Min(1900)` – `@Max(2030)` ở tầng DTO).
- `description` (`String`, `@Lob`, `columnDefinition = "TEXT"`): Mô tả tóm tắt nội dung tài liệu.
- `file_path` (`String`, `nullable = false`): Tên tệp tài liệu lưu trong `uploads/` (ví dụ: `10bb5771-..._document.pdf`).
- `cover_image` (`String`, nullable): Tên tệp ảnh bìa tùy chọn lưu trong `uploads/`.
- `created_at` (`LocalDateTime`, `@CreationTimestamp`, `nullable = false`, `updatable = false`): Thời điểm tải lên (dùng cho cả bộ lọc thống kê theo khoảng thời gian).
- `updated_at` (`LocalDateTime`, `@UpdateTimestamp`): Thời điểm cập nhật metadata gần nhất.

#### Bảng `categories` (`Category.java`) & Bảng nối `document_category`
- `category_id` (`Integer`, `@Id`, `GenerationType.IDENTITY`): Định danh danh mục.
- `category_name` (`String`, `nullable = false`, `unique = true`, `length = 100`): Tên danh mục duy nhất.
- `description` (`String`, `columnDefinition = "TEXT"`): Mô tả danh mục.
- **Ràng buộc toàn vẹn ở tầng Service:** Khi gọi `DELETE /api/categories/{id}`, `CategoryService` kiểm tra `documentRepository.existsByCategories_CategoryId(id)`. Nếu danh mục đang gắn với ít nhất một tài liệu, hệ thống chặn xóa và trả mã `409 Conflict` (`ResourceConflictException`).

#### Bảng `favorite_documents` (`FavoriteDocument.java` + `FavoriteDocumentId.java`)
Biểu diễn quan hệ "Độc giả lưu tài liệu yêu thích" kèm dấu thời gian `favorited_at`:
- Sử dụng **`@IdClass(FavoriteDocumentId.class)`** với hai thuộc tính khóa tổ hợp khớp tên trường trong Entity:
  - `user` (`Integer` → ánh xạ `@ManyToOne(fetch = FetchType.LAZY)` trên cột `user_id`).
  - `document` (`Integer` → ánh xạ `@ManyToOne(fetch = FetchType.LAZY)` trên cột `document_id`).
- `favorited_at` (`LocalDateTime`, `@CreationTimestamp`, `nullable = false`, `updatable = false`).
- **Cơ chế dọn khóa ngoại khi xóa tài liệu:** Trước khi xóa bản ghi `Document`, `DocumentService.deleteDocument(id)` gọi `favoriteRepository.deleteByDocument_DocumentId(id)` bên trong cùng một `@Transactional` để đảm bảo không vi phạm ràng buộc khóa ngoại trên `favorite_documents`.

### 2.3. Danh mục Kiểu Liệt kê (`com.example.elibrary.model.enums`)

| Enum | Các Giá trị Hợp lệ | Quy tắc Ánh xạ & Nghiệp vụ |
| :--- | :--- | :--- |
| **`Role`** | `QUAN_TRI_VIEN`, `DOC_GIA` | Lưu chuỗi vào cột `users.role`; khi nạp vào Spring Security được gắn tiền tố `ROLE_QUAN_TRI_VIEN` hoặc `ROLE_DOC_GIA`. |
| **`UserStatus`** | `ACTIVE`, `INACTIVE`, `BLOCKED` | Lưu chuỗi vào cột `users.status`; chỉ tài khoản `ACTIVE` được phép đăng nhập và vượt qua `JwtAuthenticationFilter`. |
| **`ActionType`** | `DOWNLOAD`, `VIEW`, `UPLOAD` | Định nghĩa sẵn cho thực thể `UserAction` phục vụ mở rộng theo dõi hành vi đọc/tải tài liệu. |

---

## 3. Quan hệ `@ManyToMany` & Kỹ thuật Xử lý `@EqualsAndHashCode` An toàn

### 3.1. Cấu hình Hai chiều giữa `Document` và `Category`

Quan hệ nhiều-nhiều giữa tài liệu và danh mục được thiết lập hai chiều với `FetchType.LAZY`:

- **Owning Side (`Document.java`):** Chịu trách nhiệm cập nhật bảng trung gian `document_category`:
  ```java
  @ManyToMany(fetch = FetchType.LAZY, cascade = { CascadeType.PERSIST, CascadeType.MERGE })
  @JoinTable(
      name = "document_category",
      joinColumns = @JoinColumn(name = "document_id"),
      inverseJoinColumns = @JoinColumn(name = "category_id")
  )
  @Builder.Default
  private Set<Category> categories = new HashSet<>();
  ```
- **Inverse Side (`Category.java`):** Tham chiếu ngược qua `mappedBy = "categories"` và không dùng `CascadeType.REMOVE` nhằm tránh rủi ro xóa dây chuyền tài liệu khi thao tác trên danh mục:
  ```java
  @ManyToMany(mappedBy = "categories", fetch = FetchType.LAZY)
  @Builder.Default
  private Set<Document> documents = new HashSet<>();
  ```

### 3.2. Tại sao không dùng `@Data` và Cách xử lý `@EqualsAndHashCode` An toàn

Trong JPA / Hibernate 6, việc đặt `@Data` của Lombok trực tiếp lên hai thực thể có quan hệ `@ManyToMany` hai chiều (`Document` ↔ `Category`) gây ra lỗi nghiêm trọng trên `Set`:

1. **Nguyên nhân kỹ thuật:** `@Data` tự động sinh `equals()`, `hashCode()` và `toString()` bao gồm **tất cả các trường** của class, kể cả tập hợp quan hệ `Set<Category> categories` và `Set<Document> documents`. Khi Hibernate nạp dữ liệu bằng `LEFT JOIN FETCH d.categories` vào `PersistentSet` / `HashSet`, phép tính `Category.hashCode()` kích hoạt ngược sang `documents.hashCode()` trên proxy chưa khởi tạo hoặc tạo vòng lặp đệ quy, làm sai lệch mã băm (hash bucket) và có thể khiến mảng `categories` trả về bị rỗng `[]` hoặc ném `StackOverflowError` / `LazyInitializationException`.
2. **Giải pháp chuẩn đang áp dụng trong `Document.java` và `Category.java`:**
   - Thay thế `@Data` bằng tổ hợp tường minh:
     ```java
     @Getter
     @Setter
     @EqualsAndHashCode(onlyExplicitlyIncluded = true)
     @ToString(exclude = "categories") // và exclude = "documents" ở Category
     ```
   - Chỉ đánh dấu `@EqualsAndHashCode.Include` duy nhất trên trường định danh khóa chính (`documentId` ở `Document` và `categoryId` ở `Category`).
   - Kết hợp với truy vấn `LEFT JOIN FETCH d.categories` ở tầng `DocumentRepository` (`findAllWithCategories`, `findByIdWithCategories`) và chuyển đổi hoàn tất sang `DocumentDto` ngay bên trong phạm vi `@Transactional(readOnly = true)` của `DocumentService` trước khi lưu vào Spring Cache.
