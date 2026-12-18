# Product Requirements Document (PRD) — Hệ thống E-Library (Hiện trạng Backend Chuẩn hóa & Đặc tả Nghiệp vụ Core)

> **Nguồn rút trích:** 100% mã nguồn đã chuẩn hóa trong `library-backend` (`model`, `dto`, `controller`, `service`, `mapper`, `repository`, `security`, `exception`, `config`).  
> **Mục đích:** Tài liệu đặc tả nghiệp vụ chuẩn (Source of Truth) phục vụ Giai đoạn 1 (Phase 1 — Backend Spring Boot chuẩn hóa & xây dựng Frontend Next.js theo `AGENTS.md`).

---

## 1. Tổng quan Hệ thống & Kiến trúc Hiện tại

- **Nền tảng Backend:** Java 17, Spring Boot 3.2.12, Spring Security (Stateless JWT — HS256), Spring Data JPA (Hibernate), MySQL 8 (`elibrary_db`), Spring Cache (`simple`), OpenCSV, Apache PDFBox, SpringDoc OpenAPI 3 (`2.5.0`).
- **Cấu hình Server & Tài liệu API:** `port = 8080`, `server.servlet.context-path = /api`, `max-file-size = 100MB`, lưu trữ file vật lý tại thư mục `uploads/` (prefix `UUID_`), cấu hình bảo mật qua biến môi trường (`.env`), tài liệu tương tác Swagger UI tại `http://localhost:8080/api/swagger-ui.html` (`/api/v3/api-docs`).
- **Tài khoản khởi tạo mặc định (`DataInitializer` — bật ở môi trường dev):**
  - Admin: `admin` / `${APP_INIT_ADMIN_PASSWORD:admin123}` (`admin@elibrary.com`, `QUAN_TRI_VIEN`, `ACTIVE`)
  - Reader: `reader` / `${APP_INIT_READER_PASSWORD:reader123}` (`reader@elibrary.com`, `DOC_GIA`, `ACTIVE`)
- **Phân quyền (`Role`):**
  - `QUAN_TRI_VIEN`: Toàn quyền quản trị tài liệu, danh mục, người dùng, xem thống kê & xuất báo cáo CSV.
  - `DOC_GIA`: Xem/tìm kiếm/tải/preview tài liệu, quản lý hồ sơ cá nhân, đổi mật khẩu, quản lý danh sách tài liệu yêu thích.

---

## 2. (a) Sơ đồ các Bảng Dữ liệu & Quan hệ

### 2.1. Sơ đồ Entity-Relationship (ERD)

```mermaid
erDiagram
    users ||--o{ favorite_documents : "yeu thich"
    documents ||--o{ favorite_documents : "duoc yeu thich"
    users ||--o{ user_actions : "thuc hien"
    documents ||--o{ user_actions : "doi tuong"
    documents ||--o{ document_category : "thuoc"
    categories ||--o{ document_category : "chua"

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
        VARCHAR category_name UK "NOT NULL, max 100"
        TEXT description "NULL"
    }

    documents {
        INT document_id PK "AUTO_INCREMENT"
        VARCHAR title "NOT NULL, max 500"
        VARCHAR author "NULL, max 255"
        INT publish_year "NULL"
        TEXT description "NULL (@Lob)"
        VARCHAR file_path "NOT NULL (UUID_filename)"
        VARCHAR cover_image "NULL (UUID_filename)"
        DATETIME created_at "NOT NULL, updatable=false"
        DATETIME updated_at "NULL"
    }

    document_category {
        INT document_id PK,FK "-> documents.document_id"
        INT category_id PK,FK "-> categories.category_id"
    }

    favorite_documents {
        INT user_id PK,FK "-> users.user_id"
        INT document_id PK,FK "-> documents.document_id"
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

### 2.2. Từ điển Dữ liệu (Data Dictionary)

| Bảng | Entity Class | Khóa chính | Quan hệ & Ràng buộc chính | Trạng thái sử dụng thực tế |
| :--- | :--- | :--- | :--- | :--- |
| `users` | `User` | `user_id` (`Integer`) | `UNIQUE(username)`, `UNIQUE(email)`; `role` (`Role`), `status` (`UserStatus`, mặc định `ACTIVE`) | Đang sử dụng (`AuthService`, `UserService`, `ReportService`) |
| `categories` | `Category` | `category_id` (`Integer`) | `UNIQUE(category_name)`; N-N với `Document` (`mappedBy = "categories"`) | Đang sử dụng (`CategoryService`, `DocumentService`, `ReportService`) |
| `documents` | `Document` | `document_id` (`Integer`) | N-N với `Category` qua bảng `document_category` (`cascade = PERSIST, MERGE`) | Đang sử dụng (`DocumentService`, `FavoriteService`, `ReportService`) |
| `document_category` | *(Join Table)* | `(document_id, category_id)` | FK tới `documents(document_id)` và `categories(category_id)` | Đang sử dụng qua `Document.categories` |
| `favorite_documents` | `FavoriteDocument` | Composite Key `FavoriteDocumentId(user, document)` | N-1 tới `User(user_id)` và `Document(document_id)`; `@CreationTimestamp favorited_at` | Đang sử dụng (`FavoriteService`, `DocumentService`) |
| `user_actions` | `UserAction` | `action_id` (`Integer`) | N-1 tới `User(user_id)` và `Document(document_id)`; `action_type` (`ActionType`) | **Chưa sử dụng** (chỉ có Entity & `UserActionRepository`) |
| `reports` | `Report` | `report_id` (`Integer`) | Độc lập, lưu `report_type` + `report_data` (`@Lob`) | **Chưa sử dụng** (chỉ có Entity & `ReportRepository`) |

### 2.3. Danh sách Enum

| Enum | Các giá trị | Ý nghĩa |
| :--- | :--- | :--- |
| `Role` | `QUAN_TRI_VIEN`, `DOC_GIA` | Vai trò người dùng (Spring Security gắn prefix `ROLE_`) |
| `UserStatus` | `ACTIVE`, `INACTIVE`, `BLOCKED` | Trạng thái tài khoản (chỉ `ACTIVE` được đăng nhập & xác thực JWT) |
| `ActionType` | `DOWNLOAD`, `VIEW`, `UPLOAD` | Loại hành động người dùng trên tài liệu |

---

## 3. (b) Danh sách Toàn bộ API Endpoint Hiện có (28 Endpoints)

### 3.1. Quy ước Header, Cấu trúc `ApiResponse<T>` & Cấu trúc Lỗi chung

- **Base Context Path:** `/api` (mọi Controller khai báo route tương đối như `/auth`, `/documents`, `/categories`, `/users`, `/admin`, `/reports` → URL đầy đủ luôn có đúng một tiền tố `/api/...`).
- **Authentication Header:** `Authorization: Bearer <accessToken>`
- **Chuẩn phản hồi thành công `ApiResponse<T>`** *(áp dụng cho toàn bộ **23 REST API JSON**; riêng **5 endpoint** tải/xem/preview file và xuất CSV giữ nguyên định dạng gốc binary/HTML/CSV)*:
```json
{
  "success": true,
  "message": "Thành công",
  "data": {},
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```
- **ErrorResponse (`GlobalExceptionHandler` — 400 / 401 / 403 / 404 / 409 / 413 / 500):**
```json
{
  "success": false,
  "timestamp": "2026-12-16T22:30:00",
  "status": 404,
  "error": "Resource Not Found",
  "message": "Không tìm thấy tài liệu với ID: 99",
  "path": "/api/documents/99"
}
```
- **ValidationErrorResponse (`MethodArgumentNotValidException` — 400):**
```json
{
  "success": false,
  "timestamp": "2026-12-16T22:30:00",
  "status": 400,
  "error": "Validation Failed",
  "message": "Dữ liệu đầu vào không hợp lệ",
  "path": "/api/documents",
  "fieldErrors": {
    "title": "Tiêu đề không được để trống",
    "categoryIds": "Phải chọn ít nhất một danh mục"
  }
}
```

---

### 3.2. Nhóm Auth (`AuthController` — `@RequestMapping("/auth")`)

| # | Method | URL thực tế | Quyền | Kiểu trả về | Mô tả |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 1 | `POST` | `/api/auth/login` | Public (`permitAll`) | `ApiResponse<AuthResponse>` (`200`) | Đăng nhập bằng `username` hoặc `email` & `password`, cấp JWT |
| 2 | `POST` | `/api/auth/register` | Public (`permitAll`) | `ApiResponse<UserDto>` (`201`) | Đăng ký tài khoản mới (`DOC_GIA`, `ACTIVE`), lưu đầy đủ `fullName` |

#### `POST /api/auth/login`
- **Request (`LoginRequest`, có `@Valid`):**
```json
{
  "username": "reader@elibrary.com",
  "password": "reader123"
}
```
- **Response `200 OK` (`ApiResponse<AuthResponse>`):**
```json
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
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```
- **Errors:** `401 Unauthorized` (sai thông tin đăng nhập), `403 Forbidden` (tài khoản `BLOCKED` hoặc `INACTIVE`).

#### `POST /api/auth/register`
- **Request (`RegisterRequest`, có `@Valid`):**
```json
{
  "username": "nguyenvana",
  "password": "password123",
  "email": "vana@example.com",
  "fullName": "Nguyễn Văn A"
}
```
- **Response `201 Created` (`ApiResponse<UserDto>`):**
```json
{
  "success": true,
  "message": "Đăng ký tài khoản thành công",
  "data": {
    "userId": 3,
    "username": "nguyenvana",
    "email": "vana@example.com",
    "fullName": "Nguyễn Văn A",
    "role": "DOC_GIA",
    "status": "ACTIVE"
  },
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```
- **Errors:** `400 Bad Request` (dữ liệu không hợp lệ), `409 Conflict` (trùng `username` hoặc `email`).

---

### 3.3. Nhóm Tài liệu (`DocumentController` — `@RequestMapping("/documents")`)

| # | Method | URL thực tế | Quyền | Kiểu trả về | Mô tả |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 3 | `GET` | `/api/documents` | Public | `ApiResponse<Page<DocumentDto>>` (`200`) | Lấy danh sách tài liệu phân trang (`Pageable`), tùy chọn lọc `?title=` |
| 4 | `GET` | `/api/documents/{id}` | Public | `ApiResponse<DocumentDto>` (`200`) | Lấy chi tiết tài liệu theo `id` kèm danh mục & `favoriteCount` |
| 5 | `GET` | `/api/documents/search` | Public | `ApiResponse<Page<DocumentDto>>` (`200`) | Tìm kiếm tài liệu theo tiêu đề (`?keyword=...`) có phân trang |
| 6 | `GET` | `/api/documents/download/{fileName}` | Public | `Resource` (`application/octet-stream`) | **Raw file:** Tải file đính kèm (`Content-Disposition: attachment`) |
| 7 | `GET` | `/api/documents/view/{fileName}` | Public | `Resource` (inline MIME type) | **Raw file:** Xem trực tiếp file (`Accept-Ranges: bytes`, PDF/ảnh/Office) |
| 8 | `GET` | `/api/documents/preview/{fileName}` | Public | `String` (`text/html`) | **Raw HTML:** Trang HTML nhúng `<iframe>` / `<img>` trỏ tới `/api/documents/view/{fileName}` |
| 9 | `GET` | `/api/documents/stats` | `QUAN_TRI_VIEN` | `ApiResponse<DashboardStatsDto>` (`200`) | Lấy thống kê tổng quan `(totalUsers, totalDocuments, totalCategories)` |
| 10 | `POST` | `/api/documents` | `QUAN_TRI_VIEN` | `ApiResponse<DocumentDto>` (`201`) | Tạo tài liệu mới (`multipart/form-data`: `docInfo`, `file`, tùy chọn `coverImage`) |
| 11 | `PUT` | `/api/documents/{id}` | `QUAN_TRI_VIEN` | `ApiResponse<DocumentDto>` (`200`) | Cập nhật thông tin metadata & danh mục của tài liệu |
| 12 | `DELETE` | `/api/documents/{id}` | `QUAN_TRI_VIEN` | `ApiResponse<Void>` (`200`) | Xóa tài liệu khỏi DB kèm bản ghi yêu thích và file vật lý trên ổ đĩa |

#### `GET /api/documents?title=java&page=0&size=10` & `GET /api/documents/search?keyword=java&page=0&size=10`
- **Response `200 OK` (`ApiResponse<Page<DocumentDto>>`):**
```json
{
  "success": true,
  "message": null,
  "data": {
    "content": [
      {
        "documentId": 1,
        "title": "Lập trình Java nâng cao",
        "author": "Nguyễn Văn B",
        "publishYear": 2024,
        "description": "Tài liệu hướng dẫn Spring Boot và JPA",
        "fileUrl": "http://localhost:8080/api/documents/download/uuid_java.pdf",
        "coverImageUrl": "http://localhost:8080/api/documents/download/uuid_cover.png",
        "categories": [
          {
            "categoryId": 1,
            "categoryName": "Công nghệ thông tin",
            "description": "Tài liệu CNTT"
          }
        ],
        "favoriteCount": 12
      }
    ],
    "pageable": { "pageNumber": 0, "pageSize": 10 },
    "totalElements": 1,
    "totalPages": 1,
    "last": true
  },
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```

#### `POST /api/documents` (`Content-Type: multipart/form-data`)
- **Parts:**
  - `docInfo` (`application/json` — `DocumentCreateRequest`, có `@Valid`):
    ```json
    {
      "title": "Lập trình Java nâng cao",
      "author": "Nguyễn Văn B",
      "publishYear": 2024,
      "description": "Tài liệu hướng dẫn Spring Boot",
      "categoryIds": [1, 2],
      "fileName": "java_advanced.pdf"
    }
    ```
  - `file` (Binary, bắt buộc, tối đa 100MB, định dạng PDF / ảnh / text / Word / Excel / PowerPoint)
  - `coverImage` (Binary, tùy chọn, định dạng `image/*`)
- **Response `201 Created` (`ApiResponse<DocumentDto>`):** `message = "Tài liệu đã được tạo thành công"`, `data = DocumentDto` (`favoriteCount: 0`).

#### `PUT /api/documents/{id}`
- **Request (`DocumentUpdateRequest`, có `@Valid`):**
```json
{
  "title": "Lập trình Java nâng cao (Bản 2)",
  "author": "Nguyễn Văn B",
  "publishYear": 2025,
  "description": "Cập nhật nội dung Spring Boot 3",
  "categoryIds": [1]
}
```
- **Response `200 OK` (`ApiResponse<DocumentDto>`):** `message = "Tài liệu đã được cập nhật thành công"`, `data = DocumentDto`.

#### `DELETE /api/documents/{id}`
- **Response `200 OK` (`ApiResponse<Void>`):**
```json
{
  "success": true,
  "message": "Tài liệu đã được xóa thành công",
  "data": null,
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```

#### `GET /api/documents/stats`
- **Response `200 OK` (`ApiResponse<DashboardStatsDto>`):**
```json
{
  "success": true,
  "message": null,
  "data": {
    "totalUsers": 15,
    "totalDocuments": 120,
    "totalCategories": 8
  },
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```

---

### 3.4. Nhóm Danh mục (`CategoryController` — `@RequestMapping("/categories")`)

| # | Method | URL thực tế | Quyền | Kiểu trả về | Mô tả |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 13 | `GET` | `/api/categories` | Public (`permitAll`) | `ApiResponse<List<CategoryDto>>` (`200`) | Lấy danh sách toàn bộ danh mục |
| 14 | `POST` | `/api/categories` | `QUAN_TRI_VIEN` | `ApiResponse<CategoryDto>` (`201`) | Tạo danh mục mới (có `@Valid`) |
| 15 | `PUT` | `/api/categories/{id}` | `QUAN_TRI_VIEN` | `ApiResponse<CategoryDto>` (`200`) | Cập nhật tên & mô tả danh mục (có `@Valid`) |
| 16 | `DELETE` | `/api/categories/{id}` | `QUAN_TRI_VIEN` | `ApiResponse<Void>` (`200`) | Xóa danh mục theo `id` (chặn `409 Conflict` nếu đang có tài liệu) |

#### `POST /api/categories` & `PUT /api/categories/{id}`
- **Request (`CategoryCreateUpdateRequest`, có `@Valid`):**
```json
{
  "categoryName": "Khoa học máy tính",
  "description": "Tài liệu về thuật toán, cấu trúc dữ liệu và hệ thống"
}
```
- **Response `201 Created` (POST) / `200 OK` (PUT) (`ApiResponse<CategoryDto>`):**
```json
{
  "success": true,
  "message": "Tạo danh mục thành công",
  "data": {
    "categoryId": 1,
    "categoryName": "Khoa học máy tính",
    "description": "Tài liệu về thuật toán, cấu trúc dữ liệu và hệ thống"
  },
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```
- `GET /api/categories` trả về `200 OK` (`ApiResponse<List<CategoryDto>>`).
- `DELETE /api/categories/{id}` trả về `200 OK` (`ApiResponse<Void>`, `message = "Xóa danh mục thành công"`); trả `409 Conflict` nếu danh mục đang gắn với ít nhất một tài liệu.

---

### 3.5. Nhóm Người dùng & Yêu thích (`UserController` — `@RequestMapping("/users")`)

| # | Method | URL thực tế | Quyền | Kiểu trả về | Mô tả |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 17 | `GET` | `/api/users/me` | Authenticated | `ApiResponse<UserDto>` (`200`) | Lấy thông tin hồ sơ người dùng hiện tại (gồm cả `fullName`) |
| 18 | `PUT` | `/api/users/me` | Authenticated | `ApiResponse<UserDto>` (`200`) | Cập nhật `email` & `fullName` của người dùng hiện tại |
| 19 | `PUT` | `/api/users/me/password` | Authenticated | `ApiResponse<Void>` (`200`) | Đổi mật khẩu của người dùng hiện tại |
| 20 | `GET` | `/api/users/me/favorites` | Authenticated | `ApiResponse<List<DocumentDto>>` (`200`) | Lấy danh sách tài liệu yêu thích của tôi |
| 21 | `POST` | `/api/users/me/favorites/{documentId}` | Authenticated | `ApiResponse<Void>` (`200`) | Thêm tài liệu vào danh sách yêu thích (idempotent) |
| 22 | `DELETE` | `/api/users/me/favorites/{documentId}` | Authenticated | `ApiResponse<Void>` (`200`) | Bỏ tài liệu khỏi danh sách yêu thích |

#### `PUT /api/users/me`
- **Request (`UserProfileUpdateRequest`, có `@Valid`):**
```json
{
  "email": "newmail@example.com",
  "fullName": "Nguyễn Văn A"
}
```
- **Response `200 OK` (`ApiResponse<UserDto>`):** `message = "Cập nhật hồ sơ thành công"`, `data = UserDto` (có `fullName`).

#### `PUT /api/users/me/password`
- **Request (`PasswordChangeRequest`, có `@Valid`):**
```json
{
  "oldPassword": "reader123",
  "newPassword": "newStrongPassword456"
}
```
- **Response `200 OK` (`ApiResponse<Void>`):** `message = "Đổi mật khẩu thành công"`, `data = null`.

#### `GET /api/users/me/favorites`
- **Response `200 OK` (`ApiResponse<List<DocumentDto>>`):** Danh sách tài liệu yêu thích (mỗi phần tử kèm `favoriteCount`).

#### `POST /api/users/me/favorites/{documentId}` & `DELETE /api/users/me/favorites/{documentId}`
- **Response `200 OK` (`ApiResponse<Void>`):**
  - Khi thêm: `message = "Đã thêm vào danh sách yêu thích"`, `data = null` (`404 Not Found` nếu `documentId` không tồn tại).
  - Khi xóa: `message = "Đã xóa khỏi danh sách yêu thích"`, `data = null` (`404 Not Found` nếu chưa có trong danh sách yêu thích).

---

### 3.6. Nhóm Quản trị Người dùng (`AdminController` — `@RequestMapping("/admin")`)

| # | Method | URL thực tế | Quyền | Kiểu trả về | Mô tả |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 23 | `GET` | `/api/admin/users` | `QUAN_TRI_VIEN` | `ApiResponse<List<UserDto>>` (`200`) | Lấy toàn bộ danh sách người dùng |
| 24 | `PUT` | `/api/admin/users/{userId}` | `QUAN_TRI_VIEN` | `ApiResponse<UserDto>` (`200`) | Cập nhật `role`, `status`, `fullName` cho người dùng (có `@Valid`) |

#### `PUT /api/admin/users/{userId}`
- **Request (`AdminUserUpdateRequest`, có `@Valid`):**
```json
{
  "role": "DOC_GIA",
  "status": "BLOCKED",
  "fullName": "Nguyễn Văn A"
}
```
- **Response `200 OK` (`ApiResponse<UserDto>`):** `message = "Cập nhật thông tin người dùng thành công"`, `data = UserDto`.

---

### 3.7. Nhóm Thống kê & Báo cáo Admin (`ReportController` — `@RequestMapping("/reports")`)

| # | Method | URL thực tế | Quyền | Kiểu trả về | Mô tả |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 25 | `GET` | `/api/reports/dashboard` | `QUAN_TRI_VIEN` | `ApiResponse<DashboardStatsDto>` (`200`) | Thống kê tổng số Users, Documents, Categories |
| 26 | `GET` | `/api/reports/documents-by-category` | `QUAN_TRI_VIEN` | `ApiResponse<List<CategoryDocumentCountDto>>` (`200`) | Số lượng tài liệu theo từng danh mục (tùy chọn `startDate`, `endDate` ISO-8601) |
| 27 | `GET` | `/api/reports/export/users` | `QUAN_TRI_VIEN` | `text/csv; charset=UTF-8` | **Raw CSV:** Xuất danh sách toàn bộ người dùng (`users_report_yyyy-MM-dd_HH-mm-ss.csv`, UTF-8 + BOM) |
| 28 | `GET` | `/api/reports/export/documents-by-category` | `QUAN_TRI_VIEN` | `text/csv; charset=UTF-8` | **Raw CSV:** Xuất số tài liệu theo danh mục (`report_docs_by_category_yyyy-MM-dd_HH-mm-ss.csv`, UTF-8 + BOM) |

#### `GET /api/reports/dashboard`
- **Response `200 OK` (`ApiResponse<DashboardStatsDto>`):**
```json
{
  "success": true,
  "message": null,
  "data": {
    "totalUsers": 25,
    "totalDocuments": 140,
    "totalCategories": 10
  },
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```

#### `GET /api/reports/documents-by-category?startDate=2026-01-01T00:00:00&endDate=2026-12-31T23:59:59`
- **Response `200 OK` (`ApiResponse<List<CategoryDocumentCountDto>>`):**
```json
{
  "success": true,
  "message": null,
  "data": [
    { "categoryName": "Công nghệ thông tin", "documentCount": 45 },
    { "categoryName": "Kinh tế", "documentCount": 22 }
  ],
  "timestamp": "2026-12-16T22:30:00",
  "path": null
}
```

#### `GET /api/reports/export/users`
- **Response `200 OK` (`text/csv; charset=UTF-8`, có ký tự BOM `\uFEFF`, không bọc JSON):**
```csv
"ID","Username","Email","Role","Status","Full Name"
"1","admin","admin@elibrary.com","QUAN_TRI_VIEN","ACTIVE","System Administrator"
```

#### `GET /api/reports/export/documents-by-category`
- **Response `200 OK` (`text/csv; charset=UTF-8`, có ký tự BOM `\uFEFF`, không bọc JSON):**
```csv
Ten Danh Muc,So Luong Tai Lieu
"Công nghệ thông tin",45
```

---

## 4. (c) Các Luồng Nghiệp vụ Chính

### 4.1. Luồng Đăng ký, Đăng nhập & Quản lý Tài khoản

```mermaid
sequenceDiagram
    actor Client
    participant AuthCtrl as AuthController
    participant AuthSvc as AuthService
    participant Sec as AuthenticationManager / CustomUserDetailsService
    participant JWT as JwtTokenProvider
    participant DB as MySQL (users)

    Note over Client,DB: 1. Đăng ký tài khoản
    Client->>AuthCtrl: POST /api/auth/register (@Valid RegisterRequest)
    AuthCtrl->>AuthSvc: registerUser(request)
    AuthSvc->>DB: Kiểm tra trùng username & email
    alt Trùng lặp (409) hoặc không hợp lệ (400)
        AuthCtrl-->>Client: ErrorResponse / ValidationErrorResponse
    else Hợp lệ
        AuthSvc->>DB: Lưu User (fullName, BCrypt strength 12, role=DOC_GIA, status=ACTIVE)
        AuthCtrl-->>Client: 201 Created ApiResponse<UserDto>
    end

    Note over Client,DB: 2. Đăng nhập & cấp JWT
    Client->>AuthCtrl: POST /api/auth/login (@Valid LoginRequest: username/email, password)
    AuthCtrl->>AuthSvc: authenticateUser(request)
    AuthSvc->>Sec: authenticate(identifier, password)
    Sec->>DB: findByUsernameOrEmail; từ chối nếu status == BLOCKED (403) hoặc INACTIVE (403)
    Sec-->>AuthSvc: Authentication (GrantedAuthority: ROLE_<role>)
    AuthSvc->>JWT: generateToken(authentication) (HS256, TTL 24h)
    AuthSvc->>DB: findByUsernameOrEmail(identifier, identifier)
    AuthCtrl-->>Client: 200 OK ApiResponse<AuthResponse>
```

- **Xác thực các request kế tiếp (`JwtAuthenticationFilter`):** Đọc header `Authorization: Bearer <token>`, xác thực chữ ký & hạn dùng qua `JwtTokenProvider`, nạp `UserDetails` từ `CustomUserDetailsService` (từ chối ngay nếu tài khoản đã chuyển sang `BLOCKED` hoặc `INACTIVE`) và gắn vào `SecurityContextHolder`.
- **Cập nhật hồ sơ (`PUT /api/users/me`):** Lấy `currentUser` từ `SecurityContextHolder`, kiểm tra trùng `email` nếu thay đổi (`409 Conflict`), cập nhật `email` và `fullName`, xóa cache `users`.
- **Đổi mật khẩu (`PUT /api/users/me/password`):** Kiểm tra `oldPassword` bằng `passwordEncoder.matches()`, mã hóa `newPassword` bằng BCrypt và lưu DB.

---

### 4.2. Luồng Quản lý Tài liệu & Danh mục

```mermaid
flowchart TD
    A["Admin gửi POST /api/documents<br/>multipart: docInfo + file + coverImage?"] --> B["Bean Validation @Valid trên docInfo"]
    B --> C["DocumentService.validateFile<br/>Size <= 100MB & Content-Type hợp lệ"]
    C --> D{"Kiểm tra categoryIds trong DB"}
    D -- "Thiếu ID bất kỳ" --> E["Ném 404 ResourceNotFoundException<br/>(không sinh file rác trên đĩa)"]
    D -- "Hợp lệ" --> F["FileStorageService.storeFile<br/>Sinh UUID_filename + lưu vào uploads/"]
    F --> G["Lưu Document vào DB"]
    G --> H["CacheEvict: documents, dashboardStats, reports"]
    H --> I["Trả về 201 Created ApiResponse<DocumentDto>"]
```

- **Tra cứu & Tìm kiếm (Public):**
  - `GET /api/documents` (tùy chọn `title`) và `GET /api/documents/search?keyword=` dùng JPQL `LEFT JOIN FETCH d.categories` có phân trang (`Pageable`), cache trên vùng `documents`, map sang `DocumentDto` kèm `favoriteCount` và bọc trong `ApiResponse<Page<DocumentDto>>`.
  - `GET /api/documents/download/{fileName}`: tải file dạng attachment (`Resource`).
  - `GET /api/documents/view/{fileName}`: phát file inline theo MIME type (`pdf`, `jpg/png/gif/webp`, `txt`, `html`, `doc/docx`, `xls/xlsx`, `ppt/pptx`) có header `Accept-Ranges: bytes`.
  - `GET /api/documents/preview/{fileName}`: sinh HTML wrapper nhúng `<iframe>` hoặc `<img>` trỏ tới `/api/documents/view/{fileName}`.
- **Cập nhật & Xóa tài liệu (Admin):**
  - `PUT /api/documents/{id}`: cập nhật metadata & tập `categories`, xóa cache `documents`, `dashboardStats`, `reports`.
  - `DELETE /api/documents/{id}`: xóa các bản ghi phụ thuộc trong `favorite_documents`, xóa bản ghi `Document` trong DB, xóa cả file gốc (`filePath`) lẫn ảnh bìa (`coverImage`) trong `uploads/`, và xóa cache `documents`, `dashboardStats`, `reports`.
- **Quản lý Danh mục (`CategoryController` / `CategoryService`):**
  - `GET /api/categories`: trả danh sách toàn bộ danh mục (cache `categories`).
  - `POST /api/categories` / `PUT /api/categories/{id}`: kiểm tra trùng `categoryName` (`409 Conflict`), lưu và xóa đồng bộ các vùng cache liên quan (`categories`, `dashboardStats`, `documents`, `reports`).
  - `DELETE /api/categories/{id}`: kiểm tra `documentRepository.existsByCategories_CategoryId(id)` — nếu đang có tài liệu gắn với danh mục thì chặn xóa và trả `409 Conflict`.

---

### 4.3. Luồng Yêu thích Tài liệu

1. Người dùng đã đăng nhập gọi `POST /api/users/me/favorites/{documentId}`:
   - `FavoriteService` lấy `currentUser` từ `SecurityContextHolder`, tìm `Document` theo `documentId` (ném `404 ResourceNotFoundException` nếu không tồn tại).
   - Kiểm tra cặp `(userId, documentId)` trong bảng `favorite_documents`: nếu đã tồn tại thì giữ nguyên (idempotent); nếu chưa có thì chèn bản ghi mới kèm `favorited_at`, trả `200 OK` (`ApiResponse<Void>`).
2. Người dùng gọi `DELETE /api/users/me/favorites/{documentId}`:
   - Tìm bản ghi `(currentUser.userId, documentId)` trong `favorite_documents`; nếu không tồn tại ném `404 ResourceNotFoundException`, nếu có thì xóa và trả `200 OK` (`ApiResponse<Void>`).
3. Người dùng gọi `GET /api/users/me/favorites`:
   - Truy vấn `favoriteRepository.findByUser_UserId(currentUser.getUserId())`, chuyển sang `ApiResponse<List<DocumentDto>>` kèm tổng `favoriteCount` của từng tài liệu.

---

### 4.4. Luồng Báo cáo Vi phạm (Gap Analysis — Chưa có trong Mã nguồn Hiện tại)

> [!IMPORTANT]
> **Kết quả khảo sát mã nguồn:** Hệ thống hiện tại **KHÔNG có** tính năng **Báo cáo vi phạm** (Violation / Content Report).  
> Toàn bộ `Report.java`, `ReportController.java`, `ReportService.java` hiện phục vụ **Báo cáo thống kê & xuất CSV cho Admin**. Bảng `reports` (`report_id`, `report_type`, `report_data`, `created_at`) được thiết kế để lưu snapshot JSON thống kê và hiện chưa được gọi trong code.

**Đề xuất đặc tả mở rộng (nếu triển khai thêm nghiệp vụ Báo cáo vi phạm):**
- **Bảng mới đề xuất (`violation_reports`):** `id`, `reporter_id` (FK `users`), `document_id` (FK `documents`), `reason` (Enum: `COPYRIGHT`, `INAPPROPRIATE_CONTENT`, `BROKEN_FILE`, `SPAM`, `OTHER`), `description`, `status` (Enum: `PENDING`, `REVIEWING`, `RESOLVED`, `REJECTED`), `admin_note`, `resolved_by` (FK `users`), `created_at`, `resolved_at`.
- **Luồng nghiệp vụ đề xuất:**
  1. `DOC_GIA` gửi `POST /api/documents/{id}/reports` kèm lý do và mô tả → tạo bản ghi `PENDING` (chặn spam trùng lặp cùng user + document đang `PENDING`).
  2. `QUAN_TRI_VIEN` xem danh sách `GET /api/admin/violation-reports?status=PENDING` (phân trang).
  3. `QUAN_TRI_VIEN` xử lý `PATCH /api/admin/violation-reports/{reportId}` (`RESOLVED` / `REJECTED` + `adminNote`) và có thể ẩn/xóa tài liệu vi phạm.

---

### 4.5. Luồng Thống kê, Xuất Báo cáo & Quản trị Admin

- **Thống kê Dashboard (`GET /api/reports/dashboard` & `GET /api/documents/stats`):**
  - Đếm `userRepository.count()`, `documentRepository.count()`, `categoryRepository.count()`, dùng chung vùng cache `dashboardStats` (`key = 'dashboard_stats'`), trả về `ApiResponse<DashboardStatsDto>`.
- **Thống kê tài liệu theo danh mục (`GET /api/reports/documents-by-category`):**
  - Nhận tùy chọn `startDate`, `endDate` (ISO `DATE_TIME`), chạy JPQL `LEFT JOIN` nhóm theo `categoryName` sắp xếp giảm dần theo số lượng tài liệu, cache trên vùng `reports`, trả về `ApiResponse<List<CategoryDocumentCountDto>>`.
- **Xuất báo cáo CSV (`GET /api/reports/export/users` & `GET /api/reports/export/documents-by-category`):**
  - Ghi trực tiếp stream `text/csv; charset=UTF-8` có ký tự UTF-8 BOM (`\uFEFF`) vào `HttpServletResponse` kèm tên file gắn timestamp (`yyyy-MM-dd_HH-mm-ss`) để mở tiếng Việt không lỗi font trên Excel.
- **Quản trị người dùng (`AdminController`):**
  - `GET /api/admin/users`: liệt kê toàn bộ người dùng (cache `users`), trả `ApiResponse<List<UserDto>>`.
  - `PUT /api/admin/users/{userId}`: Admin thay đổi `role` (`QUAN_TRI_VIEN`/`DOC_GIA`), `status` (`ACTIVE`/`INACTIVE`/`BLOCKED`) và `fullName` (có `@Valid`); xóa toàn bộ cache `users` và trả `ApiResponse<UserDto>`.
