# Kế hoạch Khắc phục Lỗi Mất `categories` khi Truy vấn Tài liệu (Backend) & Lỗi 404 Favicon (Frontend)

> **Tham chiếu:** `AGENTS.md`, `PRD.md` và kết quả kiểm thử End-to-End trên Microsoft Edge.

---

## 1. Mục tiêu (Goal)

Khắc phục triệt để 2 vấn đề phát hiện qua kiểm thử End-to-End để toàn bộ 6/6 luồng nghiệp vụ đạt **PASS** và Console trình duyệt sạch lỗi:

1. **Backend (`library-backend`):** Khắc phục lỗi `GET /api/documents` và `GET /api/documents/{id}` trả về `"categories": []` dù bản ghi liên kết đã tồn tại trong bảng `document_category` (bằng cách loại bỏ `@Data` gây xung đột `equals`/`hashCode` vòng lặp trên quan hệ `@ManyToMany` giữa `Document` và `Category`, nạp kèm `LEFT JOIN FETCH d.categories`, chuyển bước ánh xạ sang `DocumentDto` vào bên trong `@Transactional(readOnly = true)` **trước** khi lưu `@Cacheable`, đồng bộ `@CacheEvict` khi thay đổi yêu thích, và bổ sung Unit Test trong `DocumentServiceTest`).
2. **Frontend (`library-frontend-web`):** Bổ sung biểu tượng ứng dụng `src/app/icon.svg` để Next.js App Router tự động sinh thẻ `<link rel="icon">`, triệt tiêu lỗi `404 (Not Found)` khi trình duyệt tải favicon.

---

## 2. Phân tích Nguyên nhân Gốc rễ (Root Cause Analysis)

1. **`@Data` của Lombok trên quan hệ `@ManyToMany` hai chiều (`Document` <-> `Category`):**
   - Cả `Document.java` và `Category.java` đều dùng `@Data`, khiến Lombok sinh `equals()` và `hashCode()` dựa trên **toàn bộ field**, bao gồm cả `Set<Category> categories` và `Set<Document> documents` (`FetchType.LAZY`).
   - Khi Hibernate 6 nạp `LEFT JOIN FETCH d.categories` vào `PersistentSet` / `HashSet`, lời gọi `Category.hashCode()` kích hoạt `documents.hashCode()` trên proxy/collection liên kết ngược, làm sai lệch bucket của `Set` hoặc làm rỗng tập `categories` khi hydrate/serialize.
2. **Lưu trực tiếp JPA Entity vào Spring Cache & Ánh xạ DTO ngoài `@Transactional`:**
   - `DocumentService.findAll()` và `DocumentService.findById()` hiện đặt `@Cacheable(value = "documents", ...)` trực tiếp trên entity `Page<Document>` / `Document`, còn `DocumentController` mới gọi `DocumentMapper.toDocumentDto(...)` bên ngoài transaction của service.
   - Riêng `DocumentService.findById(id)` gọi `documentRepository.findById(id)` (không `JOIN FETCH categories`), nên khi entity được lấy lại từ cache ở các request sau (đã tách khỏi Hibernate `Session`), tập `categories` không thể nạp lazy hoặc bị rỗng.

---

## 3. Danh sách file thay đổi (Target Files)

### Backend (`library-backend`)
- `[MODIFY]` `library-backend/src/main/java/com/example/elibrary/model/Document.java` — Thay `@Data` bằng `@Getter`, `@Setter`, `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` (chỉ include `documentId`) và `@ToString(exclude = "categories")`.
- `[MODIFY]` `library-backend/src/main/java/com/example/elibrary/model/Category.java` — Thay `@Data` bằng `@Getter`, `@Setter`, `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` (chỉ include `categoryId`) và `@ToString(exclude = "documents")`.
- `[MODIFY]` `library-backend/src/main/java/com/example/elibrary/repository/DocumentRepository.java` — Bổ sung truy vấn `findByIdWithCategories(@Param("id") Integer id)` dùng `LEFT JOIN FETCH d.categories`.
- `[MODIFY]` `library-backend/src/main/java/com/example/elibrary/repository/FavoriteDocumentRepository.java` — Cập nhật/bổ sung truy vấn lấy danh sách yêu thích của user có `JOIN FETCH f.document d LEFT JOIN FETCH d.categories` để trang `/favorites` cũng luôn có đủ danh mục.
- `[MODIFY]` `library-backend/src/main/java/com/example/elibrary/service/DocumentService.java` — Bỏ `@Cacheable` trên các hàm trả về JPA Entity; bổ sung các hàm trả về DTO (`findAllDtos`, `findDtoById`, `searchDocumentDtos`, `createDocumentDto`, `updateDocumentDto`) thực hiện ánh xạ `DocumentMapper.toDocumentDto(...)` ngay bên trong `@Transactional` trước khi trả về và cache (`@Cacheable` trên `findAllDtos` & `findDtoById`).
- `[MODIFY]` `library-backend/src/main/java/com/example/elibrary/service/FavoriteService.java` — Bổ sung `getFavoriteDtosForCurrentUser()` map sang `DocumentDto` bên trong `@Transactional(readOnly = true)` và gắn `@CacheEvict(value = "documents", allEntries = true)` cho `addFavorite` / `removeFavorite` để `favoriteCount` trong cache DTO luôn đồng bộ tức thì.
- `[MODIFY]` `library-backend/src/main/java/com/example/elibrary/controller/DocumentController.java` — Chuyển sang gọi các phương thức trả về `DocumentDto` / `Page<DocumentDto>` từ `DocumentService` (tuân thủ nghiêm ngặt kiến trúc phân lớp `Controller -> Service -> Repository`).
- `[MODIFY]` `library-backend/src/main/java/com/example/elibrary/controller/UserController.java` — Gọi `favoriteService.getFavoriteDtosForCurrentUser()` cho `GET /api/users/me/favorites`.
- `[MODIFY]` `library-backend/src/test/java/com/example/elibrary/service/DocumentServiceTest.java` — Bổ sung Unit Test xác nhận `findAllDtos` / `findDtoById` ánh xạ đầy đủ `categories` (`CategoryDto`) và `favoriteCount`, đồng thời kiểm tra `equals`/`hashCode` hai chiều giữa `Document` và `Category` không gây lỗi vòng lặp hay làm mất phần tử trong `Set<Category>`.

### Frontend (`library-frontend-web`)
- `[NEW]` `library-frontend-web/src/app/icon.svg` — Biểu tượng SVG chủ đề sách E-Library 2.0 (nền Indigo `#4f46e5`), được Next.js App Router tự động gắn vào `<head>` để triệt tiêu lỗi `404` favicon trên Console.

---

## 4. Các bước thực hiện chi tiết (Step-by-Step Changes)

### Bước 1: Chuẩn hóa Lombok Annotations trên JPA Entities (`Model` Layer)
1. Trong `Document.java`:
   - Gỡ `@Data`, thay bằng:
     ```java
     @Getter
     @Setter
     @EqualsAndHashCode(onlyExplicitlyIncluded = true)
     @ToString(exclude = "categories")
     ```
   - Đánh dấu `@EqualsAndHashCode.Include` trên trường `documentId`.
2. Trong `Category.java`:
   - Gỡ `@Data`, thay bằng:
     ```java
     @Getter
     @Setter
     @EqualsAndHashCode(onlyExplicitlyIncluded = true)
     @ToString(exclude = "documents")
     ```
   - Đánh dấu `@EqualsAndHashCode.Include` trên trường `categoryId`.

### Bước 2: Bổ sung truy vấn `JOIN FETCH` ở tầng `Repository`
1. Trong `DocumentRepository.java`, thêm:
   ```java
   @Query("SELECT d FROM Document d LEFT JOIN FETCH d.categories WHERE d.documentId = :id")
   Optional<Document> findByIdWithCategories(@Param("id") Integer id);
   ```
2. Trong `FavoriteDocumentRepository.java`, thêm:
   ```java
   @Query("SELECT DISTINCT f FROM FavoriteDocument f JOIN FETCH f.document d LEFT JOIN FETCH d.categories WHERE f.user.userId = :userId")
   List<FavoriteDocument> findByUserIdWithDocumentAndCategories(@Param("userId") Integer userId);
   ```

### Bước 3: Ánh xạ `DocumentDto` bên trong `@Transactional` trước khi Cache (`Service` & `Controller` Layer)
1. Trong `DocumentService.java`:
   - Giữ các hàm `createDocument`, `updateDocument`, `deleteDocument`, `getDashboardStats` để tương thích hoàn toàn với các test hiện hữu, đồng thời bỏ `@Cacheable` trên hàm trả về Entity (`findAll`, `findById`).
   - Sử dụng `documentRepository.findByIdWithCategories(id)` khi cần đọc chi tiết tài liệu kèm danh mục.
   - Bổ sung các phương thức phục vụ `DocumentController` và thực hiện map sang `DocumentDto` (bao gồm tra cứu `favoriteCount` qua `favoriteRepository.countFavoritesByDocumentIds(...)` để tránh N+1 query khi phân trang!) ngay bên trong `@Transactional(readOnly = true)`:
     - `@Cacheable(value = "documents", key = "'dto_page_' + #title + '_' + #pageable.pageNumber + '_' + #pageable.pageSize + '_' + #pageable.sort")` trên `Page<DocumentDto> findAllDtos(String title, Pageable pageable)`
     - `@Cacheable(value = "documents", key = "'dto_id_' + #id")` trên `DocumentDto findDtoById(Integer id)`
     - `Page<DocumentDto> searchDocumentDtos(String keyword, Pageable pageable)`
     - `DocumentDto createDocumentDto(DocumentCreateRequest request, MultipartFile file, MultipartFile coverImage)`
     - `DocumentDto updateDocumentDto(Integer documentId, DocumentUpdateRequest request)`
2. Trong `FavoriteService.java`:
   - Thêm `@CacheEvict(value = "documents", allEntries = true)` trên `addFavorite` và `removeFavorite` để `favoriteCount` trên danh sách/chi tiết tài liệu luôn cập nhật đúng ngay sau khi bấm yêu thích.
   - Thêm `List<DocumentDto> getFavoriteDtosForCurrentUser()` chạy trong `@Transactional(readOnly = true)` dùng `findByUserIdWithDocumentAndCategories`.
3. Cập nhật `DocumentController.java` và `UserController.java` gọi các phương thức DTO mới, giúp Controller mỏng, sạch và không còn truy cập lazy relation ngoài transaction.

### Bước 4: Bổ sung Unit Test (`DocumentServiceTest.java`)
- Thêm test case kiểm chứng:
  1. `Document` và `Category` có liên kết 2 chiều (`doc.getCategories().add(cat)` và `cat.getDocuments().add(doc)`) khi đưa vào `HashSet` và map qua `findAllDtos` / `findDtoById` vẫn giữ nguyên đầy đủ `CategoryDto` (`categories.size() == 1`, đúng `categoryId` & `categoryName`) và `favoriteCount`, không ném `StackOverflowError`.

### Bước 5: Bổ sung Favicon cho Frontend (`library-frontend-web`)
- Tạo `library-frontend-web/src/app/icon.svg` (vector icon cuốn sách E-Library trên nền `#4f46e5` bo góc) để trình duyệt tải icon `200 OK`, xóa bỏ lỗi `404 Not Found` trên Console.

---

## 5. Tiêu chí nghiệm thu (Verification)

1. **Backend Unit Tests:**
   - Chạy `.\mvnw.cmd test` tại `library-backend/` → toàn bộ test suite (bao gồm test mới trong `DocumentServiceTest`) đạt **BUILD SUCCESS** (`0` failures, `0` errors).
2. **Frontend Build Check:**
   - Kiểm tra nhanh `npx tsc --noEmit` tại `library-frontend-web/` đảm bảo không phát sinh lỗi sau khi thêm `icon.svg`.
3. **Khởi động lại Backend & Kiểm thử End-to-End 6/6 trên Microsoft Edge:**
   - Khởi động lại tiến trình Spring Boot `library-backend` trên cổng `8080` để nạp code mới và làm sạch cache.
   - Gọi kiểm tra `GET http://localhost:8080/api/documents` xác nhận tài liệu trả về mảng `categories` đầy đủ (không còn `[]`).
   - Chạy lại trọn bộ kịch bản E2E 6 luồng trên **Microsoft Edge**:
     1. Đăng nhập Admin (`admin` / `admin123`) → **PASS**
     2. Tạo danh mục mới tại `/admin/categories` → **PASS**
     3. Upload PDF + ảnh bìa gắn danh mục tại `/admin/documents` → **PASS**
     4. Trang chủ `/`: hiển thị thẻ có badge danh mục, tìm kiếm theo tiêu đề & **lọc theo danh mục** → **PASS**
     5. Chi tiết `/documents/[id]`: xem trực tiếp PDF qua proxy (`200 OK`, không lỗi iframe/CORS) & Thêm/Bỏ yêu thích → **PASS**
     6. Admin `/admin`: 3 thẻ thống kê, biểu đồ cột & tải 2 file CSV → **PASS**
   - Kiểm tra log Console trình duyệt: **`0` lỗi `404`**, **`0` lỗi JS/CORS**.
