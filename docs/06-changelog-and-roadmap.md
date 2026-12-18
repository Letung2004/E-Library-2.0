# 06. Nhật ký Tái cấu trúc (Changelog) & Lộ trình Phát triển (Roadmap)

> **Trạng thái Hiện tại:** Hoàn thành **Phase 1 — Core System (E-Library 2.0)** · Sẵn sàng kiến trúc cho **Phase 2 — AI / RAG**  
> **Điều hướng tài liệu:** [Trang chủ README](../README.md) · [01. Kiến trúc](./01-architecture.md) · [02. Cơ sở dữ liệu & ERD](./02-database-erd.md) · [03. API Reference](./03-api-reference.md) · [04. Kiểm thử & QA](./04-testing-qa.md) · [05. Cài đặt & Triển khai](./05-deployment.md) · **06. Nhật ký & Lộ trình**

---

## 1. Tổng quan Hành trình Chuyển đổi lên E-Library 2.0

Phiên bản gốc của dự án E-Library là một ứng dụng Desktop JavaFX kết nối tới Backend Spring Boot còn tồn tại nhiều nợ kỹ thuật (lặp tiền tố URL `/api/api/`, phản hồi API thiếu đồng nhất, mật khẩu cấu hình cứng, lỗ hổng kiểm tra trạng thái tài khoản bị khóa và thiếu bộ kiểm thử tự động).

Trong **Phase 1 (Core System)**, toàn bộ hệ thống đã được tái cấu trúc toàn diện theo tiêu chuẩn kiến trúc sạch tại `AGENTS.md`:
- **Backend (`library-backend`):** Chuẩn hóa 100% kiến trúc phân lớp, bảo mật Stateless JWT, bộ nhớ đệm, Swagger UI và 26 bài Unit Test.
- **Frontend (`library-frontend-web`):** Xây dựng mới hoàn toàn ứng dụng Web hiện đại trên **Next.js 15 App Router**, **TypeScript Strict Mode** và **Tailwind CSS v4 + Shadcn/UI**, giữ nguyên thư mục `library-frontend` cũ để bảo toàn lịch sử tham chiếu.

---

## 2. Nhật ký Khắc phục Lỗi Kỹ thuật & Tái cấu trúc (Phase 1 Changelog)

### 2.1. Dọn dẹp Workspace & Chuẩn hóa Cấu hình Hạ tầng

| Hạng mục | Hiện trạng Trước Tái cấu trúc | Giải pháp Đã Triển khai |
| :--- | :--- | :--- |
| **Tên thư mục & Rác biên dịch** | Sai chính tả thư mục `ibrary-backend`, lẫn thư mục `target/`, `logs/`, JVM crash logs (`hs_err_pid*.log`) và tệp test thủ công (`TestController.java`, `test-auth.html`, `test_jwt.sql`). | Đổi tên chuẩn thành `library-backend`, xóa toàn bộ artifact biên dịch/log/file test tạm, thiết lập `.gitignore` chuẩn cho cả Java Maven và Next.js. |
| **Phụ thuộc `pom.xml` & Swagger** | `pom.xml` Backend chứa 3 dependency `org.openjfx` thừa và tắt static mappings khiến Swagger không chạy được. | Loại bỏ hoàn toàn JavaFX khỏi Backend, tích hợp `springdoc-openapi-starter-webmvc-ui:2.5.0` và `OpenApiConfig` (hỗ trợ Bearer Auth tại `/api/swagger-ui.html`). |
| **Bảo mật Biến môi trường & Docker MySQL** | Hardcode mật khẩu DB và JWT secret trong `.properties` & `docker-compose.yml`; mẫu `DB_USERNAME=root` gây lỗi `Exited (1)` trên container `mysql:8.0`. | Ngoại vi hóa toàn bộ cấu hình nhạy cảm sang `.env` (`spring.config.import=optional:file:.env[.properties]`), chuẩn hóa `.env.example` với `DB_USERNAME=elibrary`. |

---

### 2.2. Xử lý Triệt để Các Lỗi Kiến trúc, Bảo mật & Dữ liệu ở Backend (`library-backend`)

1. **Loại bỏ lỗi lặp tiền tố `/api/api/` & Đồng bộ `SecurityConfig`:**
   - Với `server.servlet.context-path=/api`, chuẩn hóa toàn bộ `@RequestMapping` về đường dẫn tương đối (`/auth`, `/documents`, `/categories`, `/users`, `/admin`, `/reports`) và sửa `DocumentMapper` để sinh URL `/api/documents/download/...` chính xác.
   - Đặt quy tắc `GET /documents/stats` (`QUAN_TRI_VIEN`) đứng trước `GET /documents/**` (`permitAll`) trong `SecurityConfig` để không bị lộ endpoint thống kê.
2. **Đồng bộ hợp đồng phản hồi `ApiResponse<T>` & `GlobalExceptionHandler`:**
   - Bọc `ApiResponse<T>` nhất quán cho toàn bộ **23 REST API JSON** (đổi 3 endpoint `DELETE` JSON từ `204` sang `200 OK` kèm `ApiResponse<Void>`) và giữ nguyên định dạng gốc cho **5 endpoint tải/xem/preview tệp & xuất CSV**.
   - Bổ sung `@Valid` trên mọi Request DTO và chuẩn hóa `ErrorResponse` / `ValidationErrorResponse` (`fieldErrors`) cho các mã `400`, `401`, `403`, `404`, `409`, `413`, `500`.
3. **Hỗ trợ đăng nhập bằng Email & Thu hồi tức thì quyền truy cập của tài khoản `BLOCKED` / `INACTIVE`:**
   - Bổ sung `UserRepository.findByUsernameOrEmail(...)` ở cả `CustomUserDetailsService` và `AuthService`, đồng bộ trường `fullName` xuyên suốt từ lúc đăng ký tới `UserDto`.
   - Ném `LockedException` (`BLOCKED`) và `DisabledException` (`INACTIVE`) trả mã `403 Account Restricted`; đồng thời kiểm tra lại `isEnabled() && isAccountNonLocked()` trong `JwtAuthenticationFilter` để vô hiệu hóa ngay lập tức JWT cũ khi Admin khóa tài khoản.
4. **Đảm bảo Toàn vẹn Tệp Vật lý, Ràng buộc Danh mục & Số liệu Thống kê:**
   - Kiểm tra sự tồn tại của `categoryIds` **trước** khi lưu tệp lên đĩa để không sinh tệp mồ côi khi request lỗi.
   - Khi xóa `Document`: dọn bản ghi `favorite_documents` liên quan và xóa cả tệp tài liệu gốc lẫn ảnh bìa trong `uploads/`.
   - Khi xóa `Category`: kiểm tra `existsByCategories_CategoryId(id)` và chặn xóa bằng `409 Conflict` nếu danh mục đang gắn với tài liệu.
   - Khắc phục lỗi đảo thứ tự số liệu thống kê trong `DocumentService.getDashboardStats()` và bổ sung vùng cache `"reports"` bị thiếu trong `CacheConfig` để tránh lỗi runtime khi `@Cacheable("reports")` kích hoạt.
5. **Khắc phục lỗi Mất mảng Danh mục (`"categories": []`) trên Quan hệ `@ManyToMany`:**
   - **Nguyên nhân gốc:** `@Data` của Lombok trên `Document` và `Category` đưa `Set<Category>` và `Set<Document>` (`FetchType.LAZY`) vào `equals()`/`hashCode()`, gây xung đột vòng lặp băm trên `PersistentSet` của Hibernate 6; cộng thêm việc lưu trực tiếp JPA Entity vào Spring Cache và ánh xạ DTO bên ngoài `@Transactional`.
   - **Giải pháp:** Thay `@Data` bằng `@Getter`, `@Setter`, `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` chỉ tính trên khóa chính (`documentId`, `categoryId`) + `@ToString(exclude = ...)`; bổ sung `LEFT JOIN FETCH d.categories` cho cả truy vấn chi tiết và danh sách yêu thích; chuyển toàn bộ bước ánh xạ `DocumentDto` (kèm đếm gộp `countFavoritesByDocumentIds` chống N+1 query) vào bên trong `@Transactional(readOnly = true)` trước khi `@Cacheable` và thêm `@CacheEvict("documents")` khi thay đổi yêu thích.

---

### 2.3. Xây dựng & Tinh chỉnh Frontend Web (`library-frontend-web`)

1. **Hoàn thiện Trọn bộ Giao diện Tiếng Việt cho 3 Nhóm Vai trò:**
   - **Public (`/`, `/documents/[id]`, `/login`, `/register`):** Tìm kiếm tiêu đề, lọc theo chip danh mục, phân trang, xem chi tiết & đọc trực tiếp tài liệu.
   - **Authenticated User (`/favorites`, `/profile`):** Lưu/bỏ yêu thích với cập nhật tức thì (Optimistic UI), sửa hồ sơ cá nhân & đổi mật khẩu.
   - **Admin Dashboard (`/admin`, `/admin/documents`, `/admin/categories`, `/admin/users`):** Thẻ thống kê, biểu đồ cột `Recharts` lọc theo thời gian, xuất 2 tệp CSV UTF-8 BOM, CRUD tài liệu (upload multipart), CRUD danh mục và quản trị vai trò/trạng thái người dùng.
2. **Giải quyết `X-Frame-Options: DENY` và Hiển thị Ảnh bìa bằng Same-Origin Streaming Proxy:**
   - Triển khai Route Handler `src/app/api/documents/view/[fileName]/route.ts` và tiện ích `src/lib/document-url.ts` giúp phát trực tiếp PDF (`200` / `206 Partial Content`) và hiển thị đúng MIME `image/*` cho ảnh bìa ngay trên cùng origin `:3000` mà không làm suy yếu bảo mật Backend.
3. **Triệt tiêu Lỗi `404` Favicon trên Trình duyệt:**
   - Bổ sung biểu tượng vector `src/app/icon.svg` chủ đề sách E-Library 2.0 (nền Indigo `#4F46E5`) để Next.js App Router tự động sinh thẻ `<link rel="icon">`, giúp Console trình duyệt sạch hoàn toàn lỗi `404`.

---

## 3. Lộ trình Mở rộng Tiếp theo (Phase 2 — AI / RAG & Cloud-Native)

Kiến trúc phân lớp sạch của Phase 1 (tách biệt rõ `DocumentService`, `FileStorageService`, sẵn thư viện `Apache PDFBox 2.0.32` ở Backend và tầng `src/services/*.api.ts` ở Frontend) đã được chuẩn bị sẵn để tích hợp các năng lực **Trí tuệ Nhân tạo (Spring AI / RAG)** và mở rộng quy mô ở **Phase 2**:

```mermaid
flowchart LR
    subgraph Phase1["Nền tảng Hiện có (Phase 1)"]
        Upload["DocumentService & FileStorageService"]
        PDFBox["Apache PDFBox 2.0.32"]
        Viewer["Next.js DocumentViewer"]
    end

    subgraph Phase2AI["Mở rộng AI / RAG (Phase 2)"]
        Extract["Trích xuất Văn bản & Chunking (Async Pipeline)"]
        Embed["Spring AI Embedding Model"]
        VecDB[("Vector Store (pgvector / MySQL Vector / Qdrant)")]
        ChatAPI["AI Assistant Service (Auto-Summary & Chat with PDF)"]
    end

    Upload --> PDFBox --> Extract --> Embed --> VecDB
    Viewer <--> ChatAPI
    ChatAPI <--> VecDB
```

### Các Hạng mục Trọng tâm Dự kiến trong Phase 2

1. **Tích hợp Trợ lý Đọc thông minh (Spring AI + RAG — Retrieval-Augmented Generation):**
   - **Tóm tắt tự động (Auto-Summarization):** Bóc tách văn bản bằng `Apache PDFBox` ngay sau khi Admin tải lên PDF để sinh bản tóm tắt nội dung và gợi ý danh mục tự động.
   - **Hỏi đáp trực tiếp trên Tài liệu (Chat with PDF):** Mở khung hội thoại AI cạnh `DocumentViewer` tại `/documents/[id]`, truy xuất đúng đoạn văn bản liên quan (kèm trích dẫn số trang) để trả lời câu hỏi của độc giả.
   - **Tìm kiếm Ngữ nghĩa (Semantic Search):** Kết hợp tìm kiếm từ khóa JPQL hiện tại với Vector Similarity Search để tìm đúng tài liệu theo chủ đề/ý nghĩa câu hỏi.
2. **Kích hoạt Nhật ký Hành vi & Nghiệp vụ Báo cáo Vi phạm:**
   - Đưa thực thể có sẵn `UserAction` (`user_actions`: `VIEW`, `DOWNLOAD`, `UPLOAD`) và `Report` (`reports`) vào luồng ghi nhận bất đồng bộ (`@Async`) để thống kê tài liệu đọc/tải nhiều nhất theo tuần/tháng.
   - Bổ sung bảng `violation_reports` cho phép độc giả báo cáo tài liệu lỗi tệp / vi phạm bản quyền và luồng xét duyệt cho Quản trị viên.
3. **Nâng cấp Hiệu năng & Hạ tầng Lưu trữ:**
   - Bổ sung bộ lọc `?categoryId=` trực tiếp trong truy vấn phân trang JPQL tại `DocumentRepository` khi kho tài liệu vượt mốc hàng chục nghìn bản ghi.
   - Hỗ trợ Refresh Token xoay vòng, chuyển `ConcurrentMapCacheManager` sang **Redis Cache** và tách lưu trữ tệp `uploads/` sang **S3-compatible Object Storage (MinIO / AWS S3 / Cloudflare R2)**.
