# 03. Tài liệu Tham chiếu REST API — E-Library 2.0

> **Base URL:** `http://localhost:8080/api` · **Tổng số Endpoints:** `31` (`26` JSON + `5` Raw Stream/HTML/CSV)  
> **Điều hướng tài liệu:** [Trang chủ README](../README.md) · [01. Kiến trúc](./01-architecture.md) · [02. Cơ sở dữ liệu & ERD](./02-database-erd.md) · **03. API Reference** · [04. Kiểm thử & QA](./04-testing-qa.md) · [05. Cài đặt & Triển khai](./05-deployment.md) · [06. Nhật ký & Lộ trình](./06-changelog-and-roadmap.md)

---

## 1. Thông tin Kết nối Chung & Swagger UI

| Thuộc tính | Giá trị Cấu hình |
| :--- | :--- |
| **Base URL (Local Dev)** | `http://localhost:8080/api` (`server.servlet.context-path=/api`) |
| **Swagger UI (Tương tác trực tiếp)** | http://localhost:8080/api/swagger-ui.html |
| **OpenAPI 3.0 JSON Spec** | http://localhost:8080/api/v3/api-docs |
| **Actuator Health Check** | http://localhost:8080/api/actuator/health |
| **Cơ chế Xác thực** | HTTP Bearer JWT — Header: `Authorization: Bearer <accessToken>` |
| **Kích thước Tệp Tải lên Tối đa** | `100MB` (`spring.servlet.multipart.max-file-size=100MB`) |

> [!TIP]
> **Hướng dẫn thử nghiệm trên Swagger UI:**
> 1. Khởi chạy Backend và mở trình duyệt tại http://localhost:8080/api/swagger-ui.html.
> 2. Thực thi endpoint `POST /api/auth/login` (ví dụ `admin` / `admin123`) để nhận chuỗi `data.accessToken`.
> 3. Bấm nút **Authorize** ở góc phải trên cùng (`bearerAuth`), dán chuỗi `accessToken` vào ô **Value** và bấm **Authorize** để mở khóa toàn bộ các API yêu cầu đăng nhập hoặc quyền `QUAN_TRI_VIEN`.

### Cấp độ Quyền Truy cập

- **`Public`**: Truy cập tự do không cần JWT (`permitAll`).
- **`Authenticated`**: Yêu cầu JWT hợp lệ của tài khoản đang `ACTIVE` (áp dụng cho cả `DOC_GIA` và `QUAN_TRI_VIEN`).
- **`QUAN_TRI_VIEN`**: Chỉ dành cho Quản trị viên (`@PreAuthorize("hasRole('QUAN_TRI_VIEN')")` kết hợp matcher trong `SecurityConfig`).

---

## 2. Chuẩn Phản hồi Thống nhất (`ApiResponse<T>` & Xử lý Lỗi)

### 2.1. Phản hồi Thành công `ApiResponse<T>` (Áp dụng cho 23/28 Endpoints JSON)

Toàn bộ **23 REST API trả dữ liệu JSON** đều được bọc đồng nhất trong lớp `com.example.elibrary.dto.ApiResponse<T>`:

```json
{
  "success": true,
  "message": "Đăng nhập thành công",
  "data": {},
  "timestamp": "2026-12-17T22:00:00",
  "path": null
}
```

> [!NOTE]
> **5/28 Endpoints trả dữ liệu thô (Raw Response — không bọc JSON):**
> - `GET /api/documents/download/{fileName}` → Binary stream (`application/octet-stream`, `Content-Disposition: attachment`)
> - `GET /api/documents/view/{fileName}` → Binary inline stream (`application/pdf`, `image/*`,..., `Accept-Ranges: bytes`)
> - `GET /api/documents/preview/{fileName}` → Trang xem trước `text/html`
> - `GET /api/reports/export/users` → Tệp báo cáo `text/csv; charset=UTF-8` (có BOM `\uFEFF`)
> - `GET /api/reports/export/documents-by-category` → Tệp báo cáo `text/csv; charset=UTF-8` (có BOM `\uFEFF`)

---

### 2.2. Phản hồi Lỗi Nghiệp vụ `ErrorResponse` (`GlobalExceptionHandler`)

Mọi ngoại lệ hệ thống và nghiệp vụ được bắt tập trung tại `GlobalExceptionHandler` và trả về cấu trúc `ErrorResponse`:

```json
{
  "success": false,
  "timestamp": "2026-12-17T22:00:00",
  "status": 409,
  "error": "Conflict",
  "message": "Không thể xóa danh mục đang chứa tài liệu",
  "path": "/api/categories/1"
}
```

### 2.3. Phản hồi Lỗi Dữ liệu Đầu vào `ValidationErrorResponse` (`400 Bad Request`)

Khi dữ liệu vi phạm các ràng buộc `@Valid` (`@NotBlank`, `@Email`, `@Size`, `@Min`, `@Max`, `@NotEmpty`), hệ thống trả thêm bản đồ chi tiết từng trường lỗi `fieldErrors`:

```json
{
  "success": false,
  "timestamp": "2026-12-17T22:00:00",
  "status": 400,
  "error": "Validation Failed",
  "message": "Dữ liệu đầu vào không hợp lệ",
  "path": "/api/auth/register",
  "fieldErrors": {
    "email": "Email không đúng định dạng",
    "password": "Mật khẩu phải có từ 6 đến 100 ký tự"
  }
}
```

### 2.4. Bảng Mã Trạng thái HTTP Chuẩn hóa

| Mã HTTP | Giá trị `error` | Ngoại lệ Tương ứng ở Backend | Ngữ cảnh Xảy ra |
| :-: | :--- | :--- | :--- |
| `200` | — | — | Truy vấn, cập nhật, xóa JSON (`ApiResponse<Void>`) hoặc tải file/CSV thành công |
| `201` | — | — | Khởi tạo mới thành công (`POST /auth/register`, `POST /documents`, `POST /categories`) |
| `400` | `Validation Failed` / `Bad Request` | `MethodArgumentNotValidException`, `BadRequestException`, `IllegalArgumentException` | Thiếu trường bắt buộc, sai định dạng file upload, sai mật khẩu cũ |
| `401` | `Unauthorized` | `BadCredentialsException`, `AuthenticationException` | Sai tên đăng nhập/email hoặc mật khẩu |
| `403` | `Account Restricted` | `LockedException`, `DisabledException` | Tài khoản có trạng thái `BLOCKED` hoặc `INACTIVE` |
| `403` | `Forbidden` | `AccessDeniedException` | Tài khoản `DOC_GIA` truy cập tài nguyên yêu cầu quyền `QUAN_TRI_VIEN` |
| `404` | `Resource Not Found` / `Not Found` | `ResourceNotFoundException`, `NoResourceFoundException` | Không tìm thấy bản ghi theo ID hoặc sai đường dẫn API |
| `409` | `Conflict` | `ResourceConflictException` | Trùng `username`/`email`/`categoryName` hoặc xóa danh mục đang gắn tài liệu |
| `413` | `File Too Large` | `MaxUploadSizeExceededException` | Tệp tải lên vượt quá giới hạn `100MB` |
| `500` | `File Storage Error` / `Internal Server Error` | `FileStorageException`, `Exception` | Lỗi đọc/ghi ổ đĩa hoặc lỗi hệ thống không mong muốn |

---

## 3. Danh mục Chi tiết 28 Endpoints theo Domain

```mermaid
flowchart TD
    API["E-Library 2.0 REST API (/api - 28 Endpoints)"]
    API --> D1["1. Auth (/api/auth) — 2 Endpoints"]
    API --> D2["2. Documents (/api/documents) — 10 Endpoints"]
    API --> D3["3. Categories (/api/categories) — 4 Endpoints"]
    API --> D4["4. Users & Favorites (/api/users) — 6 Endpoints"]
    API --> D5["5. Admin (/api/admin) — 2 Endpoints"]
    API --> D6["6. Reports (/api/reports) — 4 Endpoints"]
```

---

### 3.1. Domain 1: Xác thực (`AuthController` — `/api/auth`)

| # | Method | Endpoint | Quyền | Mã trả về & Kiểu Phản hồi | Mô tả Nghiệp vụ |
| :-: | :---: | :--- | :---: | :--- | :--- |
| 1 | `POST` | `/api/auth/login` | `Public` | `200` · `ApiResponse<AuthResponse>` | Đăng nhập bằng `username` **hoặc** `email` kèm `password`, nhận JWT Bearer token |
| 2 | `POST` | `/api/auth/register` | `Public` | `201` · `ApiResponse<UserDto>` | Đăng ký tài khoản độc giả mới (`role = DOC_GIA`, `status = ACTIVE`, lưu `fullName`) |

**Mẫu Request & Response — `POST /api/auth/login`:**
```json
// Request Body (@Valid LoginRequest)
{
  "username": "reader@elibrary.com",
  "password": "reader123"
}

// Response 200 OK
{
  "success": true,
  "message": "Đăng nhập thành công",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "tokenType": "Bearer",
    "username": "reader",
    "role": "DOC_GIA",
    "email": "reader@elibrary.com"
  },
  "timestamp": "2026-12-17T22:00:00",
  "path": null
}
```

**Mẫu Request — `POST /api/auth/register` (`@Valid RegisterRequest`):**
```json
{
  "username": "nguyenvana",
  "password": "password123",
  "email": "vana@example.com",
  "fullName": "Nguyễn Văn A"
}
```

---

### 3.2. Domain 2: Tài liệu (`DocumentController` — `/api/documents`)

| # | Method | Endpoint | Quyền | Mã trả về & Kiểu Phản hồi | Mô tả Nghiệp vụ |
| :-: | :---: | :--- | :---: | :--- | :--- |
| 3 | `GET` | `/api/documents` | `Public` | `200` · `ApiResponse<Page<DocumentDto>>` | Danh sách tài liệu có phân trang (`page`, `size`, `sort`) và lọc tùy chọn `?title=` |
| 4 | `GET` | `/api/documents/{id}` | `Public` | `200` · `ApiResponse<DocumentDto>` | Xem chi tiết tài liệu theo `id` (kèm mảng `categories` và `favoriteCount`) |
| 5 | `GET` | `/api/documents/search` | `Public` | `200` · `ApiResponse<Page<DocumentDto>>` | Tìm kiếm tài liệu theo tiêu đề bắt buộc tham số `?keyword=...` có phân trang |
| 6 | `GET` | `/api/documents/download/{fileName}` | `Public` | `200` · **Raw `Resource`** (`octet-stream`) | Tải tệp đính kèm về máy (`Content-Disposition: attachment`) |
| 7 | `GET` | `/api/documents/view/{fileName}` | `Public` | `200` · **Raw `Resource`** (MIME theo đuôi tệp) | Phát trực tiếp tệp inline (`Accept-Ranges: bytes`, hỗ trợ PDF, ảnh, văn bản, Office) |
| 8 | `GET` | `/api/documents/preview/{fileName}` | `Public` | `200` · **Raw `text/html`** | Trả trang HTML nhúng `<iframe>` hoặc `<img>` trỏ tới `/api/documents/view/{fileName}` |
| 9 | `GET` | `/api/documents/stats` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<DashboardStatsDto>` | Lấy thống kê tổng hợp `(totalUsers, totalDocuments, totalCategories)` |
| 10 | `POST` | `/api/documents` | `QUAN_TRI_VIEN` | `201` · `ApiResponse<DocumentDto>` | Tạo mới tài liệu (`multipart/form-data`: `docInfo` JSON + `file` + `coverImage` tùy chọn) |
| 11 | `PUT` | `/api/documents/{id}` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<DocumentDto>` | Cập nhật metadata (`title`, `author`, `publishYear`, `description`, `categoryIds`) |
| 12 | `DELETE` | `/api/documents/{id}` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<Void>` | Xóa tài liệu, dọn bản ghi `favorite_documents` và xóa cả tệp gốc lẫn ảnh bìa trên đĩa |

**Cấu trúc Multipart khi Tạo Tài liệu — `POST /api/documents`:**
- Part `docInfo` (`Content-Type: application/json`, `@Valid DocumentCreateRequest`):
  ```json
  {
    "title": "Kiến trúc Phần mềm Hiện đại",
    "author": "Nguyễn Văn B",
    "publishYear": 2025,
    "description": "Tài liệu tham khảo chuyên sâu về Spring Boot và Next.js",
    "categoryIds": [1, 2]
  }
  ```
- Part `file` (Bắt buộc, tối đa `100MB`, hỗ trợ PDF, `jpg/jpeg/png/gif/webp`, `txt`, `doc/docx`, `xls/xlsx`, `ppt/pptx`).
- Part `coverImage` (Tùy chọn, định dạng ảnh `image/*`).

**Cấu trúc `DocumentDto` trả về trong `data` (hoặc `data.content[]` khi phân trang):**
```json
{
  "documentId": 1,
  "title": "Kiến trúc Phần mềm Hiện đại",
  "author": "Nguyễn Văn B",
  "publishYear": 2025,
  "description": "Tài liệu tham khảo chuyên sâu về Spring Boot và Next.js",
  "fileUrl": "http://localhost:8080/api/documents/download/10bb5771-6ac5-4fb0_document.pdf",
  "coverImageUrl": "http://localhost:8080/api/documents/download/017c9b41-4ab7-4bbc_cover.png",
  "categories": [
    {
      "categoryId": 1,
      "categoryName": "Công nghệ thông tin",
      "description": "Tài liệu kỹ thuật phần mềm & hệ thống"
    }
  ],
  "favoriteCount": 5
}
```

---

### 3.3. Domain 3: Danh mục (`CategoryController` — `/api/categories`)

| # | Method | Endpoint | Quyền | Mã trả về & Kiểu Phản hồi | Mô tả Nghiệp vụ |
| :-: | :---: | :--- | :---: | :--- | :--- |
| 13 | `GET` | `/api/categories` | `Public` | `200` · `ApiResponse<List<CategoryDto>>` | Lấy toàn bộ danh sách danh mục |
| 14 | `POST` | `/api/categories` | `QUAN_TRI_VIEN` | `201` · `ApiResponse<CategoryDto>` | Tạo danh mục mới (`@Valid CategoryCreateUpdateRequest`, chặn trùng tên `409`) |
| 15 | `PUT` | `/api/categories/{id}` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<CategoryDto>` | Cập nhật tên và mô tả danh mục (`@Valid CategoryCreateUpdateRequest`) |
| 16 | `DELETE` | `/api/categories/{id}` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<Void>` | Xóa danh mục (trả `409 Conflict` nếu danh mục đang gắn với tài liệu) |

**Mẫu Request Body — `POST /api/categories` & `PUT /api/categories/{id}`:**
```json
{
  "categoryName": "Trí tuệ nhân tạo",
  "description": "Tài liệu về Học máy, Học sâu và Xử lý ngôn ngữ tự nhiên"
}
```

---

### 3.4. Domain 4: Người dùng & Yêu thích (`UserController` — `/api/users`)

| # | Method | Endpoint | Quyền | Mã trả về & Kiểu Phản hồi | Mô tả Nghiệp vụ |
| :-: | :---: | :--- | :---: | :--- | :--- |
| 17 | `GET` | `/api/users/me` | `Authenticated` | `200` · `ApiResponse<UserDto>` | Lấy hồ sơ người dùng hiện tại từ JWT (`userId`, `username`, `email`, `fullName`, `role`, `status`) |
| 18 | `PUT` | `/api/users/me` | `Authenticated` | `200` · `ApiResponse<UserDto>` | Cập nhật `email` và `fullName` cá nhân (`@Valid UserProfileUpdateRequest`, chặn trùng email `409`) |
| 19 | `PUT` | `/api/users/me/password` | `Authenticated` | `200` · `ApiResponse<Void>` | Đổi mật khẩu (`@Valid PasswordChangeRequest`: `oldPassword`, `newPassword` từ 6–100 ký tự) |
| 20 | `GET` | `/api/users/me/favorites` | `Authenticated` | `200` · `ApiResponse<List<DocumentDto>>` | Lấy danh sách tài liệu yêu thích của người dùng hiện tại (kèm đầy đủ `categories` & `favoriteCount`) |
| 21 | `POST` | `/api/users/me/favorites/{documentId}` | `Authenticated` | `200` · `ApiResponse<Void>` | Thêm tài liệu vào danh sách yêu thích (xử lý idempotent nếu đã lưu trước đó) |
| 22 | `DELETE` | `/api/users/me/favorites/{documentId}` | `Authenticated` | `200` · `ApiResponse<Void>` | Xóa tài liệu khỏi danh sách yêu thích (`404` nếu bản ghi yêu thích không tồn tại) |

---

### 3.5. Domain 5: Quản trị Người dùng (`AdminController` — `/api/admin`)

| # | Method | Endpoint | Quyền | Mã trả về & Kiểu Phản hồi | Mô tả Nghiệp vụ |
| :-: | :---: | :--- | :---: | :--- | :--- |
| 23 | `GET` | `/api/admin/users` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<List<UserDto>>` | Lấy danh sách toàn bộ người dùng trong hệ thống |
| 24 | `PUT` | `/api/admin/users/{userId}` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<UserDto>` | Cập nhật vai trò (`role`), trạng thái (`status`) và họ tên (`fullName`) của người dùng |

**Mẫu Request Body — `PUT /api/admin/users/{userId}` (`@Valid AdminUserUpdateRequest`):**
```json
{
  "role": "DOC_GIA",
  "status": "BLOCKED",
  "fullName": "Nguyễn Văn A"
}
```

---

### 3.6. Domain 6: Thống kê & Xuất Báo cáo (`ReportController` — `/api/reports`)

| # | Method | Endpoint | Quyền | Mã trả về & Kiểu Phản hồi | Mô tả Nghiệp vụ |
| :-: | :---: | :--- | :---: | :--- | :--- |
| 25 | `GET` | `/api/reports/dashboard` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<DashboardStatsDto>` | Thống kê tổng số Người dùng, Tài liệu, Danh mục (dùng chung cache `dashboardStats`) |
| 26 | `GET` | `/api/reports/documents-by-category` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<List<CategoryDocumentCountDto>>` | Thống kê số lượng tài liệu theo từng danh mục, hỗ trợ lọc `?startDate=&endDate=` (ISO-8601 `DATE_TIME`) |
| 27 | `GET` | `/api/reports/export/users` | `QUAN_TRI_VIEN` | `200` · **Raw `text/csv; charset=UTF-8`** | Xuất danh sách người dùng ra tệp `users_report_yyyy-MM-dd_HH-mm-ss.csv` (kèm UTF-8 BOM `\uFEFF`) |
| 28 | `GET` | `/api/reports/export/documents-by-category` | `QUAN_TRI_VIEN` | `200` · **Raw `text/csv; charset=UTF-8`** | Xuất thống kê số tài liệu theo danh mục ra tệp `report_docs_by_category_yyyy-MM-dd_HH-mm-ss.csv` (hỗ trợ `startDate`, `endDate`, kèm UTF-8 BOM `\uFEFF`) |

**Mẫu Response — `GET /api/reports/documents-by-category`:**
```json
{
  "success": true,
  "message": null,
  "data": [
    {
      "categoryName": "Công nghệ thông tin",
      "documentCount": 12
    },
    {
      "categoryName": "Kinh tế",
      "documentCount": 5
    }
  ],
  "timestamp": "2026-12-17T22:00:00",
  "path": null
}
```

---

### 3.7. Domain 7 (Phase 2): Trợ lý Hỏi đáp AI RAG (`AiDocumentController` — `/api/ai/documents`)

| # | Method | Endpoint | Quyền | Mã trả về & Kiểu Phản hồi | Mô tả Nghiệp vụ |
| :-: | :---: | :--- | :---: | :--- | :--- |
| 29 | `GET` | `/api/ai/documents/{documentId}/status` | `Authenticated` | `200` · `ApiResponse<IndexStatusResponse>` | Kiểm tra trạng thái sẵn sàng AI của tài liệu (`pdfSupported`, `indexed`, `aiConfigured`, `totalPages`, `totalChunks`, `indexedAt`) |
| 30 | `POST` | `/api/ai/documents/{documentId}/ingest` | `QUAN_TRI_VIEN` | `200` · `ApiResponse<IngestResponse>` | Trích xuất từng trang PDF (`PDFBox`), chia chunk, gọi Gemini Embedding API (`gemini-embedding-001`) và lưu vào Vector Store JSON (`vector-store/doc-{id}.json`). Trả `400` nếu không phải PDF hoặc PDF scan ảnh không chữ; `503` nếu thiếu `GEMINI_API_KEY`. |
| 31 | `POST` | `/api/ai/documents/{documentId}/chat` | `Authenticated` | `200` · `ApiResponse<ChatResponse>` | Nhận `@Valid ChatRequest` (`question` 1–2000 ký tự, `topK` tùy chọn 1–10), tìm Top-K đoạn tương đồng bằng cosine similarity, gọi `gemini-flash-lite-latest` và trả về `answer` kèm `citations` (`pageNumber`, `chunkIndex`, `snippet`, `score`). Trả `409 Conflict` nếu tài liệu chưa được ingest. |

**Mẫu Request Body — `POST /api/ai/documents/{documentId}/chat` (`@Valid ChatRequest`):**
```json
{
  "question": "Kiến trúc phân lớp của hệ thống được tổ chức như thế nào?",
  "topK": 5
}
```

**Mẫu Response — `POST /api/ai/documents/{documentId}/chat`:**
```json
{
  "success": true,
  "message": null,
  "data": {
    "documentId": 1,
    "question": "Kiến trúc phân lớp của hệ thống được tổ chức như thế nào?",
    "answer": "Hệ thống áp dụng kiến trúc phân lớp nghiêm ngặt Controller -> Service -> Repository [Trang 5].",
    "citations": [
      {
        "pageNumber": 5,
        "chunkIndex": 2,
        "snippet": "Kiến trúc phân lớp nghiêm ngặt yêu cầu tách biệt hoàn toàn giữa tầng điều khiển Controller...",
        "score": 0.9123
      }
    ],
    "model": "gemini-2.5-flash",
    "timestamp": "2026-12-18T20:30:00"
  },
  "timestamp": "2026-12-18T20:30:00",
  "path": null
}
```
