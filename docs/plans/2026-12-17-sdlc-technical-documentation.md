# Kế Hoạch Xây Dựng Bộ Tài Liệu Kỹ Thuật SDLC — E-Library 2.0

> **Ngày lập kế hoạch:** 2026-12-17  
> **Vai trò thực hiện:** Technical Writer / Software Architect  
> **Nguồn đối chiếu (Source of Truth):** Mã nguồn thực tế tại `library-backend/` & `library-frontend-web/`, đối chiếu cùng `AGENTS.md`, `PRD.md` và 5 bản kế hoạch lịch sử trong `docs/plans/`.

---

## 1. Mục tiêu (Goal)

Xây dựng bộ tài liệu kỹ thuật hoàn chỉnh bằng tiếng Việt theo chuẩn quy trình **SDLC (Software Development Life Cycle)** cho hệ thống **E-Library 2.0 (Phase 1 — Core System)**, đi kèm các sơ đồ trực quan bằng **Mermaid** và cập nhật trang giới thiệu `README.md` ở thư mục gốc theo chuẩn **Portfolio / CV**.

Nguyên tắc biên soạn bắt buộc:
- **Chính xác 100% theo mã nguồn hiện hữu** (Zero Hallucination): Chỉ mô tả các Entity, DTO, Endpoint, cấu hình, bài kiểm thử và luồng nghiệp vụ đang thực sự tồn tại trong repository; ghi chú minh bạch các bảng/thành phần đã khai báo nhưng chưa gắn luồng nghiệp vụ (`user_actions`, `reports`) và định hướng mở rộng Phase 2 (AI/RAG).
- **Liên kết chặt chẽ**: Toàn bộ 6 tài liệu chuyên sâu trong `docs/` và `README.md` ở thư mục gốc liên kết hai chiều rõ ràng, không đứt gãy đường dẫn.

---

## 2. Danh sách file thay đổi (Target Files)

> [!NOTE]
> Thư mục gốc dự án (`d:\Du_an\E-Library-main\E-Library-main\`) hiện **chưa có** file `README.md` (chỉ có `library-backend/README.md` của bản cũ). Do đó file `README.md` ở thư mục gốc sẽ được tạo mới (`[NEW]`). Không chỉnh sửa bất kỳ file mã nguồn nào trong `library-backend/` hay `library-frontend-web/`.

| STT | Trạng thái | Đường dẫn File | Mục đích |
| :-: | :---: | :--- | :--- |
| 1 | `[NEW]` | `docs/01-architecture.md` | Kiến trúc Monorepo, tổng quan hệ thống, luồng JWT (`401`/`403`) & cơ chế Next.js Proxy xem PDF/ảnh cùng origin |
| 2 | `[NEW]` | `docs/02-database-erd.md` | Sơ đồ ERD (`erDiagram`), đặc tả 7 bảng vật lý từ JPA Entities, quan hệ `@ManyToMany` & kỹ thuật `@EqualsAndHashCode` an toàn |
| 3 | `[NEW]` | `docs/03-api-reference.md` | Đặc tả toàn bộ 28 REST API theo 6 domain, phân quyền, chuẩn `ApiResponse<T>` / `ErrorResponse` / `ValidationErrorResponse` & Swagger UI |
| 4 | `[NEW]` | `docs/04-testing-qa.md` | Chiến lược QA: 26 Unit Tests Backend (JUnit 5 + Mockito), Static Typecheck/Lint/Build Frontend & kịch bản E2E 6/6 luồng |
| 5 | `[NEW]` | `docs/05-deployment.md` | Hướng dẫn cài đặt & vận hành từ đầu (WSL 2, Docker MySQL 8, `.env`, `.env.local`, Maven, Node.js) + Troubleshooting thực tế |
| 6 | `[NEW]` | `docs/06-changelog-and-roadmap.md` | Nhật ký tái cấu trúc Phase 1 (Backend 10 hạng mục + fix `categories` & favicon Frontend) và lộ trình Phase 2 (Spring AI / RAG) |
| 7 | `[NEW]` | `README.md` | Trang tổng quan dự án chuẩn Portfolio/CV tại thư mục gốc: giới thiệu, Tech Stack, Quick Start, tài khoản mẫu & mục lục tới `docs/` |

---

## 3. Các bước thực hiện chi tiết (Step-by-Step Changes)

```mermaid
flowchart LR
    S1["Bước 1<br/>01-architecture.md<br/>02-database-erd.md"] --> S2["Bước 2<br/>03-api-reference.md<br/>04-testing-qa.md"]
    S2 --> S3["Bước 3<br/>05-deployment.md<br/>06-changelog-and-roadmap.md"]
    S3 --> S4["Bước 4<br/>README.md (Root)<br/>& Kiểm tra liên kết"]
```

### Bước 1: Biên soạn Tài liệu Kiến trúc & Cơ sở dữ liệu

#### 3.1. `docs/01-architecture.md` — Kiến trúc Hệ thống & Thiết kế Kỹ thuật
- **1. Tổng quan Kiến trúc Monorepo:**
  - Cấu trúc thư mục gốc: `library-backend/` (Spring Boot `3.2.12`, Java 17), `library-frontend-web/` (Next.js `15.3.3` App Router, React 19, TypeScript `5.8.3` strict, Tailwind CSS v4), `library-frontend/` (ứng dụng JavaFX cũ giữ làm tham chiếu lịch sử), `docs/` (tài liệu SDLC & `docs/plans/`).
  - Sơ đồ Mermaid `flowchart` tổng quan tương tác 3 tầng: **Browser / Next.js App Router (`:3000`) ↔ Spring Boot REST API (`:8080/api`) ↔ MySQL 8 (`:3306/elibrary_db`) + Local File Storage (`uploads/`) + In-Memory Cache (`ConcurrentMapCacheManager`)**.
- **2. Kiến trúc Phân lớp Backend & Frontend:**
  - Backend: `Controller` → `Service` (`@Transactional`, `@Cacheable`/`@CacheEvict` trên 5 vùng cache `documents`, `categories`, `users`, `dashboardStats`, `reports`) → `Repository` (Spring Data JPA / JPQL `JOIN FETCH`) + `Mapper`, `DTO`, `GlobalExceptionHandler`.
  - Frontend: App Router Pages (`src/app/`) → Feature/UI Components (`src/components/`, `AuthGuard`, `AdminGuard`) → State (`AuthContext`) → Domain API Services (`auth.api.ts`, `document.api.ts`, `category.api.ts`, `user.api.ts`, `admin.api.ts`, `report.api.ts`) → Core `apiClient` (`src/lib/api-client.ts`).
- **3. Luồng Xác thực & Phân quyền Stateless JWT (`Bearer Token`):**
  - Sơ đồ Mermaid `sequenceDiagram` chi tiết từ `POST /api/auth/login` (hỗ trợ đăng nhập bằng `username` hoặc `email` qua `findByUsernameOrEmail`), ký token HS256 (`JJWT 0.11.5`, TTL `86400000ms` = 24h), lưu trữ tại `auth-storage.ts`, đính kèm header `Authorization: Bearer <token>`.
  - Cơ chế kiểm soát trạng thái tài khoản hai lớp:
    - Khi đăng nhập: `CustomUserDetailsService` ném `LockedException` (nếu `BLOCKED`) hoặc `DisabledException` (nếu `INACTIVE`) → `GlobalExceptionHandler` trả `403 Forbidden` với `error: "Account Restricted"`; sai mật khẩu trả `401 Unauthorized`.
    - Trên các request có JWT tiếp theo: `JwtAuthenticationFilter` nạp lại `UserDetails` và kiểm tra `isEnabled() && isAccountNonLocked()`; phía Frontend `api-client.ts` phân biệt rạch ròi giữa `403 Forbidden` (thiếu quyền role `DOC_GIA` → chỉ báo lỗi, giữ phiên) với `401` / `403 Account Restricted` / `403` rỗng do filter từ chối token của user vừa bị khóa → phát sự kiện `AUTH_FORCE_LOGOUT`, xóa storage và điều hướng về `/login?reason=...`.
- **4. Cơ chế Next.js Same-Origin Proxy xem PDF & Ảnh bìa (`/api/documents/view/[fileName]`):**
  - Vấn đề kỹ thuật: Spring Security mặc định gắn `X-Frame-Options: DENY` khiến `<iframe src="http://localhost:8080/api/documents/view/...">` khác origin bị trình duyệt chặn, đồng thời `coverImageUrl` gốc trỏ tới `/documents/download/...` (`application/octet-stream`).
  - Sơ đồ Mermaid `sequenceDiagram` minh họa Route Handler `src/app/api/documents/view/[fileName]/route.ts` kết hợp `src/lib/document-url.ts`: kiểm tra chống path traversal (`..`, `/`, `\`), chuyển tiếp header `Range` hỗ trợ streaming `206 Partial Content`, giữ `Content-Type` / `Accept-Ranges` / `Content-Range`, ghi `Content-Disposition: inline` và loại bỏ `X-Frame-Options: DENY` mà không cần nới lỏng bảo mật `SecurityConfig` ở Backend.

#### 3.2. `docs/02-database-erd.md` — Thiết kế Cơ sở Dữ liệu & Sơ đồ ERD
- **1. Sơ đồ Thực thể - Liên kết (`erDiagram` Mermaid):**
  - Rút trích chính xác từ 6 class `@Entity` và 1 bảng trung gian trong `com.example.elibrary.model`: `users`, `categories`, `documents`, `document_category`, `favorite_documents`, `user_actions`, `reports`.
- **2. Đặc tả Chi tiết Các Bảng, Khóa Chính (PK), Khóa Ngoại (FK) & Ràng buộc:**
  - Bảng từ điển dữ liệu cho từng bảng kèm kiểu dữ liệu Java/MySQL, `@Column` constraints (`nullable`, `unique`, `length`, `@Lob`, `@CreationTimestamp`, `@UpdateTimestamp`).
  - Đặc tả Khóa chính tổ hợp `@IdClass(FavoriteDocumentId.class)` trên `favorite_documents` (`user_id`, `document_id`) và cơ chế dọn bản ghi phụ thuộc (`deleteByDocument_DocumentId`) trước khi xóa `Document`.
  - Đặc tả 3 Enum lưu kiểu `EnumType.STRING`: `Role` (`QUAN_TRI_VIEN`, `DOC_GIA`), `UserStatus` (`ACTIVE`, `INACTIVE`, `BLOCKED`), `ActionType` (`DOWNLOAD`, `VIEW`, `UPLOAD`).
  - Ghi chú trung thực trạng thái sử dụng: 5 bảng đang hoạt động trực tiếp và 2 bảng (`user_actions`, `reports`) mới ở mức Entity/Repository dự phòng.
- **3. Quan hệ `@ManyToMany` (`Document` ↔ `Category`) & Xử lý `@EqualsAndHashCode` An toàn:**
  - Phân tích owning side (`Document.categories` với `@JoinTable(name = "document_category")`, `cascade = {PERSIST, MERGE}`, `FetchType.LAZY`) và inverse side (`Category.documents` với `mappedBy = "categories"`).
  - Giải thích ngắn gọn, rõ bản chất lỗi kinh điển khi dùng `@Data` của Lombok trên quan hệ `@ManyToMany` hai chiều với Hibernate `PersistentSet`/`HashSet` và giải pháp đang áp dụng trong code: `@Getter`, `@Setter`, `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` chỉ gắn `@EqualsAndHashCode.Include` trên ID (`documentId`, `categoryId`), `@ToString(exclude = ...)` kết hợp `LEFT JOIN FETCH` và map `DocumentDto` bên trong `@Transactional(readOnly = true)` trước khi đưa vào Spring Cache.

---

### Bước 2: Biên soạn Tài liệu API Reference & Chiến lược Kiểm thử QA

#### 3.3. `docs/03-api-reference.md` — Tài liệu Tham chiếu REST API
- **1. Thông tin Chung & Tài liệu Tương tác Swagger UI:**
  - Base URL: `http://localhost:8080/api` (`server.servlet.context-path=/api`).
  - Dẫn link trực tiếp tới **Swagger UI**: `http://localhost:8080/api/swagger-ui.html` và OpenAPI JSON spec: `http://localhost:8080/api/v3/api-docs` (hướng dẫn bấm nút **Authorize** nhập `Bearer <accessToken>`).
  - Bảng tổng hợp quy ước phân quyền: `Public`, `Authenticated` (`DOC_GIA` & `QUAN_TRI_VIEN`), và `QUAN_TRI_VIEN`.
- **2. Chuẩn Phản hồi Thống nhất (`ApiResponse<T>`, `ErrorResponse`, `ValidationErrorResponse`):**
  - Cấu trúc JSON mẫu cho `ApiResponse<T>` (áp dụng trên **23/28** endpoint JSON) và danh sách **5/28** endpoint trả raw stream/HTML/CSV (`/documents/download/{fileName}`, `/documents/view/{fileName}`, `/documents/preview/{fileName}`, `/reports/export/users`, `/reports/export/documents-by-category`).
  - Cấu trúc `ErrorResponse` và `ValidationErrorResponse` (`fieldErrors`) cùng bảng ánh xạ mã HTTP từ `GlobalExceptionHandler` (`200`, `201`, `400`, `401`, `403 Forbidden`, `403 Account Restricted`, `404`, `409`, `413`, `500`).
- **3. Danh mục Đầy đủ 28 Endpoints theo 6 Domain:**
  1. **Auth (`/api/auth` — 2 endpoints):** `POST /login`, `POST /register` (kèm payload & response mẫu).
  2. **Documents (`/api/documents` — 10 endpoints):** `GET /`, `GET /{id}`, `GET /search`, `GET /download/{fileName}`, `GET /view/{fileName}`, `GET /preview/{fileName}`, `GET /stats`, `POST /` (`multipart/form-data`: `docInfo` JSON + `file` + `coverImage?`), `PUT /{id}`, `DELETE /{id}`.
  3. **Categories (`/api/categories` — 4 endpoints):** `GET /`, `POST /`, `PUT /{id}`, `DELETE /{id}` (chặn `409 Conflict` khi đang chứa tài liệu).
  4. **Users & Favorites (`/api/users` — 6 endpoints):** `GET /me`, `PUT /me`, `PUT /me/password`, `GET /me/favorites`, `POST /me/favorites/{documentId}`, `DELETE /me/favorites/{documentId}`.
  5. **Admin (`/api/admin` — 2 endpoints):** `GET /users`, `PUT /users/{userId}`.
  6. **Reports (`/api/reports` — 4 endpoints):** `GET /dashboard`, `GET /documents-by-category` (`startDate`, `endDate` ISO-8601), `GET /export/users` (CSV UTF-8 BOM), `GET /export/documents-by-category` (CSV UTF-8 BOM).

#### 3.4. `docs/04-testing-qa.md` — Chiến lược Kiểm thử & Đảm bảo Chất lượng (QA)
- **1. Mô hình Kim tự tháp Kiểm thử của Dự án (Mermaid Diagram):**
  - Kết hợp 3 tầng: Backend Unit Tests → Frontend Static Analysis & Production Build → Full-Stack End-to-End Browser Verification.
- **2. Kiểm thử Đơn vị Backend (JUnit 5 + Mockito — 4 Test Suites / 26 Test Cases):**
  - Bảng thống kê chi tiết phạm vi kiểm thử của từng class trong `library-backend/src/test/java`:
    - `AuthServiceTest` (10 test cases): đăng nhập bằng `username` & `email`, sai mật khẩu, tài khoản `BLOCKED`/`INACTIVE`, đăng ký lưu `fullName`, trùng `username`/`email`, đổi mật khẩu.
    - `DocumentServiceTest` (9 test cases): tạo tài liệu + ảnh bìa, rollback sớm không sinh file rác khi `categoryId` sai, chặn file rỗng, xóa tài liệu kèm file vật lý & yêu thích, cập nhật tài liệu, thứ tự `getDashboardStats`, chống lặp `/api/api/` trong `DocumentMapper`, bảo toàn `categories` trên quan hệ hai chiều `Document ↔ Category`.
    - `CategoryServiceTest` (3 test cases): tạo danh mục, chặn xóa danh mục đang có tài liệu (`409`), xóa danh mục trống.
    - `CustomUserDetailsServiceTest` (4 test cases): nạp user `ACTIVE`, chặn `BLOCKED` (`LockedException`), chặn `INACTIVE` (`DisabledException`), user không tồn tại (`UsernameNotFoundException`).
  - Hướng dẫn lệnh chạy kiểm thử (`.\mvnw.cmd test`) và quy tắc dọn thư mục biên dịch (`.\mvnw.cmd clean`) theo guardrail `AGENTS.md`.
- **3. Kiểm tra Chất lượng Tĩnh & Build Frontend (`library-frontend-web`):**
  - TypeScript Strict Mode (`npx tsc --noEmit`), ESLint 9 + Next.js config (`npm run lint`), kiểm tra SSR/App Router Production Build (`npm run build`).
- **4. Kiểm thử Tích hợp End-to-End (6/6 Luồng Nghiệp vụ Chính):**
  - Bảng checklist nghiệm thu 6 luồng thực tế (các bước thực hiện, dữ liệu đầu vào, kết quả kỳ vọng & trạng thái `PASS`):
    1. Xác thực & Phân quyền Admin/Reader (`login`, `register`, chặn `BLOCKED` & bảo vệ `/admin/*`).
    2. Quản trị Danh mục CRUD & ràng buộc toàn vẹn `409 Conflict`.
    3. Quản trị Tài liệu Upload Multipart (`PDF` + `coverImage`), Cập nhật & Xóa sạch file vật lý.
    4. Trang chủ Khám phá: hiển thị badge danh mục, tìm kiếm theo tiêu đề, lọc theo danh mục & phân trang.
    5. Chi tiết Tài liệu: xem PDF trực tiếp qua Same-Origin Proxy (`200/206`, không lỗi `X-Frame-Options`/CORS), tải file & Thêm/Bỏ yêu thích đồng bộ `favoriteCount`.
    6. Dashboard Quản trị: 3 chỉ số tổng quan, biểu đồ cột `Recharts` & xuất 2 báo cáo CSV UTF-8 BOM mở chuẩn tiếng Việt.

---

### Bước 3: Biên soạn Hướng dẫn Triển khai & Nhật ký Tái cấu trúc / Lộ trình

#### 3.5. `docs/05-deployment.md` — Hướng dẫn Cài đặt, Vận hành & Troubleshooting
- **1. Yêu cầu Môi trường (Prerequisites):**
  - WSL 2 + Docker Desktop (cho MySQL 8 container), JDK 17+ (kèm Maven Wrapper `mvnw` / `mvnw.cmd` có sẵn), Node.js 20 LTS+ & `npm`.
- **2. Khởi chạy Cơ sở dữ liệu MySQL 8 bằng Docker Compose:**
  - Thiết lập `library-backend/.env` từ `library-backend/.env.example` (bảng giải thích từng biến: `DB_URL`, `DB_USERNAME=elibrary`, `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `JWT_SECRET` >= 32 ký tự, `CORS_ALLOWED_ORIGINS`, `FILE_UPLOAD_DIR`, `APP_INIT_*`).
  - Lệnh khởi chạy riêng container database: `docker compose up -d mysql` và lệnh kiểm tra `healthy` (`docker ps`).
- **3. Khởi chạy Backend Spring Boot (`library-backend`):**
  - Lệnh chạy local trên Windows PowerShell (`.\mvnw.cmd spring-boot:run`) và Linux/macOS (`./mvnw spring-boot:run`).
  - Kiểm tra nhanh qua Health Check (`http://localhost:8080/api/actuator/health`) và Swagger UI (`http://localhost:8080/api/swagger-ui.html`).
  - Tài khoản khởi tạo tự động từ `DataInitializer`: Admin (`admin` / `admin123`) & Độc giả (`reader` / `reader123`).
- **4. Khởi chạy Frontend Web Next.js (`library-frontend-web`):**
  - Thiết lập `library-frontend-web/.env.local` từ `.env.example` (`NEXT_PUBLIC_API_URL=http://localhost:8080/api`).
  - Cài đặt dependencies (`npm install`), chạy chế độ phát triển (`npm run dev` tại `http://localhost:3000`) và chạy bản build production (`npm run build` → `npm run start`).
- **5. Troubleshooting — Xử lý Các Lỗi Thường Gặp:**
  - **Lỗi 1 — Xung đột cổng `3306` (`Bind for 0.0.0.0:3306 failed: port is already allocated`):** Cách kiểm tra dịch vụ MySQL cài sẵn trên Windows (`netstat -ano | findstr :3306`, `Stop-Service MySQL80`) hoặc đổi cổng ánh xạ host.
  - **Lỗi 2 — Container `elibrary-mysql` thoát ngay `Exited (1)` với `MYSQL_USER="root"`:** Giải thích quy tắc entrypoint của image `mysql:8.0` và cách đặt `DB_USERNAME=elibrary` + reset volume (`docker compose down -v`).
  - **Lỗi 3 — Lỗi không nhận diện lệnh `node` / `npm` trong PowerShell (`npm is not recognized` / thiếu `PATH`):** Cách kiểm tra cài đặt Node.js tại `C:\Program Files\nodejs`, nạp lại `PATH` hệ thống và mở phiên terminal mới (hoặc bật `ExecutionPolicy RemoteSigned` cho script `npm.ps1`).
  - **Lỗi 4 — Lỗi `CommunicationsException` khi khởi động Backend sớm hơn MySQL:** Cách chờ container đạt trạng thái `(healthy)` trước khi chạy `spring-boot:run`.

#### 3.6. `docs/06-changelog-and-roadmap.md` — Nhật ký Tái cấu trúc & Lộ trình Phát triển
- **1. Tổng quan Quá trình Chuyển đổi lên E-Library 2.0 (Phase 1):**
  - Từ mô hình Desktop JavaFX + Backend chưa đồng bộ sang kiến trúc Web hiện đại Next.js App Router + Spring Boot 3.2 chuẩn hóa.
- **2. Nhật ký Khắc phục Nợ Kỹ thuật Backend (`library-backend`):**
  - Dọn dẹp cấu trúc workspace (`ibrary-backend` → `library-backend`, xóa `TestController`, build artifacts, log rác, gỡ dependency JavaFX khỏi `pom.xml`, chuẩn hóa `.gitignore`).
  - Xử lý triệt để 10 lỗi kiến trúc & bảo mật cốt lõi: sửa lặp đường dẫn `/api/api/`, đồng bộ `ApiResponse<T>` cho 23 API JSON, ngoại vi hóa secret sang `.env`, chặn đăng nhập & thu hồi phiên JWT của tài khoản `BLOCKED`/`INACTIVE`, đồng bộ `fullName`, xóa file vật lý khi xóa tài liệu & chặn xóa danh mục đang chứa tài liệu (`409`), bổ sung vùng cache `reports`, hoàn thiện `@Valid` + `GlobalExceptionHandler`, hỗ trợ đăng nhập bằng `email`, tích hợp Swagger UI & 26 Unit Tests.
  - Xử lý lỗi mất mảng `categories` (`[]`) khi đọc tài liệu: thay `@Data` bằng `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` trên `Document` & `Category`, bổ sung `LEFT JOIN FETCH d.categories`, chuyển bước map `DocumentDto` vào trong `@Transactional(readOnly = true)` trước khi `@Cacheable` và đồng bộ `@CacheEvict` khi thay đổi yêu thích.
- **3. Nhật ký Xây dựng & Tinh chỉnh Frontend (`library-frontend-web`):**
  - Xây dựng trọn bộ giao diện Public, Reader và Admin Dashboard với Next.js 15 App Router, TypeScript strict, Tailwind CSS v4, Shadcn/UI, Recharts.
  - Giải quyết bài toán `X-Frame-Options: DENY` và MIME ảnh bìa bằng Same-Origin Streaming Proxy `/api/documents/view/[fileName]`.
  - Bổ sung vector icon `src/app/icon.svg` khắc phục lỗi `404` favicon trên Console trình duyệt.
- **4. Lộ trình Mở rộng Tiếp theo (Phase 2 — AI / RAG & Nghiệp vụ Nâng cao):**
  - Sơ đồ Mermaid `flowchart` kiến trúc mục tiêu Phase 2 cắm vào nền tảng Phase 1:
    - **Tích hợp Spring AI & RAG (Retrieval-Augmented Generation):** Tận dụng `Apache PDFBox` sẵn có để bóc tách văn bản khi upload PDF → chia nhỏ ngữ cảnh (Chunking) → sinh Vector Embeddings → lưu Vector Store → cung cấp tính năng Tóm tắt tài liệu tự động, Hỏi đáp thông minh trên nội dung sách (Chat with PDF) và Tìm kiếm ngữ nghĩa (Semantic Search).
    - **Hoàn thiện các bảng/nghiệp vụ mở rộng:** Kích hoạt ghi nhật ký hành vi `user_actions` (`VIEW`, `DOWNLOAD`, `UPLOAD`), lưu trữ báo cáo định kỳ `reports`, bổ sung nghiệp vụ Báo cáo vi phạm nội dung (`violation_reports`), lọc `categoryId` trực tiếp phía Server và chuyển lưu trữ file sang Object Storage (S3 / MinIO) + Redis Cache phân tán.

---

### Bước 4: Tạo mới `README.md` ở Thư mục Gốc theo Chuẩn Portfolio / CV

#### 3.7. `README.md` — Trang Giới thiệu Dự án Chuyên nghiệp
- **Header & Giới thiệu ngắn gọn:** Tên dự án **E-Library 2.0 — Hệ thống Quản lý & Chia sẻ Tài liệu Số Trực tuyến**, mô tả bài toán giải quyết và điểm nhấn kỹ thuật nổi bật (Clean Layered Architecture, Stateless JWT Security với thu hồi quyền tức thì cho tài khoản khóa, Same-Origin PDF Streaming Proxy, 26 Automated Unit Tests).
- **Tính năng Cốt lõi (Key Features):** Chia rõ theo 2 vai trò Độc giả (`DOC_GIA`) và Quản trị viên (`QUAN_TRI_VIEN`).
- **Bảng Công nghệ Sử dụng (Tech Stack Table):** Phiên bản chính xác từ `pom.xml` và `package.json` (Java 17, Spring Boot 3.2.12, Spring Security + JWT, Spring Data JPA, MySQL 8.0, SpringDoc OpenAPI 2.5.0, Next.js 15.3.3, React 19, TypeScript 5.8, Tailwind CSS v4, Radix UI / Shadcn UI, Recharts, Docker Compose).
- **Cấu trúc Thư mục Monorepo:** Cây thư mục gọn gàng giải thích vai trò từng module.
- **Hướng dẫn Chạy Nhanh (Quick Start — 3 bước):** Khởi động MySQL Docker → Chạy Backend (`:8080/api`) → Chạy Frontend (`:3000`), kèm bảng tài khoản trải nghiệm mặc định (`admin`/`admin123`, `reader`/`reader123`) và link Swagger UI.
- **Mục lục Bộ Tài liệu Kỹ thuật SDLC (`docs/`):** Bảng điều hướng liên kết trực tiếp tới đầy đủ 6 file `docs/01-architecture.md` → `docs/06-changelog-and-roadmap.md` cùng `PRD.md` và `AGENTS.md`.

---

## 4. Tiêu chí nghiệm thu (Verification)

1. **Kiểm tra Đầy đủ Số lượng & Cấu trúc File:**
   - Xác nhận toàn bộ 7 file mục tiêu (`docs/01-architecture.md`, `docs/02-database-erd.md`, `docs/03-api-reference.md`, `docs/04-testing-qa.md`, `docs/05-deployment.md`, `docs/06-changelog-and-roadmap.md`, và `README.md` ở thư mục gốc) tồn tại, mã hóa UTF-8 chuẩn tiếng Việt.
2. **Kiểm tra Tính Chính xác Đối chiếu Mã nguồn (Fact-Check Verification):**
   - Đối chiếu 7 bảng trong `02-database-erd.md` khớp 100% với các class trong `library-backend/src/main/java/com/example/elibrary/model/`.
   - Đối chiếu đủ 28 endpoints (23 JSON + 5 Raw) trong `03-api-reference.md` khớp chính xác HTTP method, URL `/api/...`, `@PreAuthorize` / `SecurityConfig` và kiểu trả về của 6 Controllers.
   - Đối chiếu số lượng bài test (4 class / 26 `@Test`) trong `04-testing-qa.md` khớp chính xác với `library-backend/src/test/java/`.
   - Đối chiếu tên biến môi trường trong `05-deployment.md` khớp 100% với `library-backend/.env.example` và `library-frontend-web/.env.example`.
3. **Kiểm tra Cú pháp Mermaid & Liên kết Nội bộ:**
   - Rà soát toàn bộ khối `mermaid` (`flowchart`, `sequenceDiagram`, `erDiagram`) tuân thủ đúng cú pháp (bọc ngoặc kép cho nhãn có ký tự đặc biệt, không dùng thẻ HTML không hợp lệ).
   - Kiểm tra toàn bộ đường dẫn tương đối giữa `README.md` và các file trong `docs/` hoạt động chính xác.
4. **Đảm bảo An toàn Mã nguồn (Zero Code Regression):**
   - Chạy `git status` kiểm chứng không có bất kỳ file mã nguồn nào trong `library-backend/` hay `library-frontend-web/` bị sửa đổi ngoài ý muốn.
