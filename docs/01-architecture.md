# 01. Kiến trúc Hệ thống & Thiết kế Kỹ thuật — E-Library 2.0

> **Phiên bản:** 2.0 (Phase 1 Core System + Phase 2 AI/RAG MVP)  
> **Điều hướng tài liệu:** [Trang chủ README](../README.md) · **01. Kiến trúc** · [02. Cơ sở dữ liệu & ERD](./02-database-erd.md) · [03. API Reference](./03-api-reference.md) · [04. Kiểm thử & QA](./04-testing-qa.md) · [05. Cài đặt & Triển khai](./05-deployment.md) · [06. Nhật ký & Lộ trình](./06-changelog-and-roadmap.md)

---

## 1. Tổng quan Kiến trúc Monorepo

**E-Library 2.0** là hệ thống quản lý, tra cứu, đọc trực tiếp và chia sẻ tài liệu số trực tuyến được tổ chức theo mô hình **Monorepo**, phân tách độc lập giữa tầng giao diện Web hiện đại (**Next.js App Router**), tầng dịch vụ nghiệp vụ (**Spring Boot 3.x REST API**) và tầng lưu trữ dữ liệu (**MySQL 8.0** + ổ đĩa tệp vật lý).

### 1.1. Cấu trúc Thư mục Gốc

```text
E-Library-main/
├── AGENTS.md                    # Quy tắc kiến trúc, bảo mật & tiêu chuẩn chất lượng dự án
├── PRD.md                       # Đặc tả yêu cầu nghiệp vụ chuẩn (Source of Truth Phase 1)
├── README.md                    # Trang tổng quan dự án & hướng dẫn chạy nhanh
├── docs/                        # Bộ tài liệu kỹ thuật theo chuẩn SDLC
│   ├── 01-architecture.md       # Kiến trúc Monorepo, luồng JWT & Same-Origin Proxy
│   ├── 02-database-erd.md       # Sơ đồ ERD, đặc tả JPA Entities & @EqualsAndHashCode
│   ├── 03-api-reference.md      # Đặc tả đầy đủ 28 REST API Endpoints & Swagger UI
│   ├── 04-testing-qa.md         # Chiến lược kiểm thử Unit Test, Static Check & E2E
│   ├── 05-deployment.md         # Hướng dẫn cài đặt từ đầu & xử lý sự cố (Troubleshooting)
│   ├── 06-changelog-and-roadmap.md # Nhật ký tái cấu trúc Phase 1 & lộ trình AI/RAG Phase 2
│   └── plans/                   # Lưu trữ lịch sử các bản Implementation Plan
├── library-backend/             # Backend REST API (Java 17, Spring Boot 3.2.12, MySQL 8)
├── library-frontend-web/        # Frontend Web 2.0 (Next.js 15.3.3 App Router, TypeScript 5.8)
└── library-frontend/            # Ứng dụng Desktop JavaFX cũ (lưu trữ tham chiếu lịch sử)
```

### 1.2. Sơ đồ Tổng quan Hệ thống (System Context & Container View)

```mermaid
flowchart LR
    subgraph Client["Trình duyệt Người dùng"]
        UI["Giao diện React 19 (Public / Reader / Admin)"]
        PDFFrame["Khung xem PDF & Ảnh bìa (iframe / img cùng origin)"]
    end

    subgraph Frontend["library-frontend-web (Next.js 15.3.3 - Port 3000)"]
        AppRouter["Next.js App Router & AuthContext / Route Guards"]
        ApiClient["HTTP Client & Domain Services (api-client.ts + *.api.ts)"]
        ViewProxy["Same-Origin Streaming Proxy (/api/documents/view/[fileName])"]
    end

    subgraph Backend["library-backend (Spring Boot 3.2.12 - Port 8080/api)"]
        SecFilter["Spring Security 6 & JwtAuthenticationFilter"]
        Controllers["REST Controllers (31 Endpoints + GlobalExceptionHandler)"]
        Services["Business Services (@Transactional + @Cacheable)"]
        AiModule["AI RAG Module (PdfTextExtractor, TextChunker, VectorStore, GeminiClient)"]
        Cache["In-Memory Cache (ConcurrentMapCacheManager - 5 vùng)"]
        Repos["Spring Data JPA (Repositories + JOIN FETCH)"]
    end

    subgraph Storage["Tầng Lưu trữ & Dịch vụ Ngoài"]
        MySQL[("MySQL 8.0 (elibrary_db - Port 3306)")]
        Uploads[("Local File Storage (library-backend/uploads/)")]
        VecStore[("JSON Vector Store (library-backend/vector-store/)")]
        GeminiAPI["Google Gemini Developer API (v1beta)"]
    end

    UI --> AppRouter
    AppRouter --> ApiClient
    ApiClient -- "JSON / Multipart / Blob (Bearer JWT)" --> SecFilter
    PDFFrame -- "GET /api/documents/view/{file} (Cùng origin :3000)" --> ViewProxy
    ViewProxy -- "Server-to-Server Stream (Forward Range Header)" --> SecFilter
    SecFilter --> Controllers
    Controllers --> Services
    Controllers --> AiModule
    AiModule --> Services
    AiModule --> Uploads
    AiModule <--> VecStore
    AiModule <--> GeminiAPI
    Services <--> Cache
    Services --> Repos
    Services -- "UUID_filename" --> Uploads
    Repos <--> MySQL
```

---

## 2. Kiến trúc Modular Monolith & Phân lớp Chi tiết

### 2.1. Kiến trúc Backend (`library-backend` — Package by Feature)

Backend được tổ chức theo mô hình **Package by Feature (Modular Monolith)** dưới package gốc `com.example.elibrary`, chia thành **1 phân hệ hạ tầng dùng chung (`common/`)** và **5 phân hệ nghiệp vụ độc lập (`auth/`, `user/`, `category/`, `document/`, `report/`)**, sẵn sàng mở rộng thêm module `ai/` (Spring AI / RAG) ở Phase 2 mà không gây phình to hay đụng chạm các phân hệ cốt lõi.

Bên trong mỗi phân hệ nghiệp vụ, mã nguồn vẫn tuân thủ nghiêm ngặt kiến trúc phân lớp một chiều **`Controller` → `Service` → `Repository`**, loại bỏ hoàn toàn việc truy cập `Repository` trực tiếp từ `Controller` hoặc rò rỉ JPA Entity ra ngoài tầng giao tiếp HTTP:

```text
com.example.elibrary
├── LibrarysystemApplication.java          # Điểm khởi chạy @SpringBootApplication (quét toàn bộ module con)
├── common/                                # Hạ tầng dùng chung toàn hệ thống (Cross-cutting concerns)
│   ├── config/                            # SecurityConfig, CorsConfig, CacheConfig, OpenApiConfig, DataInitializer
│   ├── constants/                         # AppConstants
│   ├── dto/                               # ApiResponse<T>
│   ├── exception/                         # GlobalExceptionHandler, ErrorResponse, ValidationErrorResponse & 4 Exceptions
│   ├── security/                          # JwtProperties, JwtTokenProvider, JwtAuthenticationFilter, CustomUserDetailsService
│   └── storage/                           # FileStorageProperties, FileStorageService
├── auth/                                  # Xác thực, Đăng ký & Đổi mật khẩu (controller, service, dto)
├── user/                                  # Hồ sơ Độc giả & Quản trị Người dùng (controller, service, repository, model, dto, mapper)
├── category/                              # Quản lý Danh mục tài liệu (controller, service, repository, model, dto, mapper)
├── document/                              # Quản lý Tài liệu, Yêu thích & Hành vi đọc/tải (controller, service, repository, model, dto, mapper)
├── report/                                # Thống kê Dashboard & Xuất báo cáo CSV (controller, service, repository, model, dto)
└── ai/                                    # Phase 2: Hỏi đáp tài liệu RAG với Gemini API (config, controller, service, dto)
```

```mermaid
flowchart TD
    Req["HTTP Request (/api/**)"] --> Filter["common.security (JwtAuthenticationFilter) & common.config (SecurityConfig)"]
    Filter --> Ctrl["Feature Controller Layer (*.controller — @RestController + @Valid)"]
    Ctrl --> Svc["Feature Service Layer (*.service — @Service + @Transactional + Spring Cache)"]
    Svc --> Mapper["Feature Mapper Layer (*.mapper — UserMapper / DocumentMapper / CategoryMapper)"]
    Svc --> Repo["Feature Repository Layer (*.repository — JpaRepository + Custom JPQL)"]
    Svc --> FileSvc["common.storage.FileStorageService (uploads/ UUID prefix)"]
    Repo --> DB[("MySQL 8.0")]
    Ctrl --> Resp["common.dto.ApiResponse<T> / Raw Stream"]
    Ctrl -. "Ngoại lệ nghiệp vụ / Validation" .-> ExHandler["common.exception.GlobalExceptionHandler (ErrorResponse / ValidationErrorResponse)"]
```

| Phân hệ (`com.example.elibrary.*`) | Trách nhiệm Kỹ thuật & Nghiệp vụ | Thành phần Thực tế (82 file `main`) |
| :--- | :--- | :--- |
| **`common`** *(21 files)* | Cấu hình bảo mật/CORS/Swagger/Cache/Seed data, bộ lọc JWT HS256, lưu trữ tệp vật lý, wrapper `ApiResponse<T>` và bắt lỗi toàn cục (`400`, `401`, `403`, `404`, `409`, `413`, `500`, `502`, `503`) | `common.config` (`SecurityConfig`, `CorsConfig`, `CacheConfig`, `OpenApiConfig`, `DataInitializer`), `common.security` (`JwtProperties`, `JwtTokenProvider`, `JwtAuthenticationFilter`, `CustomUserDetailsService`), `common.storage` (`FileStorageProperties`, `FileStorageService`), `common.dto` (`ApiResponse`), `common.constants` (`AppConstants`), `common.exception` (`GlobalExceptionHandler` + `AiServiceException` & 6 lớp lỗi) |
| **`auth`** *(6 files)* | Đăng nhập bằng `username` hoặc `email`, cấp phát JWT, đăng ký tài khoản Độc giả và đổi mật khẩu cá nhân | `AuthController`, `AuthService`, `LoginRequest`, `RegisterRequest`, `AuthResponse`, `PasswordChangeRequest` |
| **`user`** *(11 files)* | Quản lý hồ sơ cá nhân (`/users/me`) và quản trị danh sách, vai trò, trạng thái tài khoản (`/admin/users/**`) | `UserController`, `AdminController`, `UserService`, `UserRepository`, `User`, `Role`, `UserStatus`, `UserDto`, `UserProfileUpdateRequest`, `AdminUserUpdateRequest`, `UserMapper` |
| **`category`** *(7 files)* | CRUD danh mục tài liệu, kiểm tra ràng buộc `409 Conflict` khi danh mục đang chứa tài liệu và truy vấn thống kê theo thời gian | `CategoryController`, `CategoryService`, `CategoryRepository`, `Category`, `CategoryDto`, `CategoryCreateUpdateRequest`, `CategoryMapper` |
| **`document`** *(15 files)* | CRUD tài liệu & upload multipart (PDF + ảnh bìa), tải/xem/preview luồng byte, danh sách yêu thích và thực thể lịch sử tương tác (`VIEW`/`DOWNLOAD`) | `DocumentController`, `DocumentService`, `FavoriteService`, `DocumentRepository`, `FavoriteDocumentRepository`, `UserActionRepository`, `Document`, `FavoriteDocument`, `FavoriteDocumentId`, `UserAction`, `ActionType`, `DocumentDto`, `DocumentCreateRequest`, `DocumentUpdateRequest`, `DocumentMapper` |
| **`report`** *(6 files)* | Tổng hợp số liệu Dashboard và xuất báo cáo CSV có UTF-8 BOM cho người dùng & tài liệu theo danh mục | `ReportController`, `ReportService`, `ReportRepository`, `Report`, `DashboardStatsDto`, `CategoryDocumentCountDto` |
| **`ai`** *(15 files)* | Trích xuất văn bản PDF theo trang (`PDFBox 2.0.32`), chia chunk sliding window, lưu Vector Store JSON (`vector-store/doc-{id}.json`) & cosine similarity, gọi Gemini REST API (`gemini-embedding-001`, `gemini-flash-lite-latest`) | `ai.config` (`GeminiProperties`, `AiRestClientConfig`), `ai.controller` (`AiDocumentController`), `ai.service` (`PdfTextExtractorService`, `TextChunkerService`, `VectorStoreService`, `GeminiClientService`, `RagChatService`), `ai.dto` (`ChatRequest`, `ChatResponse`, `CitationDto`, `IngestResponse`, `IndexStatusResponse`, `DocumentChunk`, `DocumentVectorIndex`) |

**Chiến lược Bộ nhớ đệm (`CacheConfig`):**
- Sử dụng `ConcurrentMapCacheManager` quản lý **5 vùng cache**: `documents`, `categories`, `users`, `dashboardStats`, `reports`.
- Ở `DocumentService`, dữ liệu được ánh xạ hoàn chỉnh sang `DocumentDto` (bao gồm danh sách `CategoryDto` và `favoriteCount`) ngay bên trong `@Transactional(readOnly = true)` **trước** khi lưu cache, ngăn chặn triệt để lỗi `LazyInitializationException` khi đọc lại từ cache.
- Khi phát sinh thao tác ghi (tạo/sửa/xóa tài liệu, danh mục, đăng ký người dùng hoặc thêm/bỏ yêu thích), `@CacheEvict` xóa đồng bộ các vùng liên quan để dữ liệu thống kê và `favoriteCount` luôn nhất quán.

---

### 2.2. Kiến trúc Frontend (`library-frontend-web`)

Frontend được xây dựng bằng **Next.js 15.3.3 (App Router)** và **TypeScript Strict Mode**, phân tách rõ giữa giao diện hiển thị, quản lý phiên đăng nhập và tầng giao tiếp API theo domain:

| Thư mục (`src/*`) | Vai trò trong Kiến trúc | Thành phần Thực tế |
| :--- | :--- | :--- |
| **`app/`** | Định tuyến trang theo App Router (Public, Reader, Admin) và Route Handler proxy server-side | `/`, `/login`, `/register`, `/documents/[id]`, `/favorites`, `/profile`, `/admin`, `/admin/documents`, `/admin/categories`, `/admin/users`, `/api/documents/view/[fileName]/route.ts` |
| **`contexts/`** | Quản lý trạng thái xác thực toàn cục, đồng bộ hồ sơ `/users/me` và tập ID tài liệu yêu thích (`Set<number>`) với cập nhật tức thì (optimistic UI) | `auth-context.tsx` (`AuthProvider`, hook `useAuth`) |
| **`services/`** | Tầng gọi API tách biệt theo đúng 6 domain của Backend, không trộn lẫn logic HTTP vào React Component | `auth.api.ts`, `document.api.ts`, `category.api.ts`, `user.api.ts`, `admin.api.ts`, `report.api.ts` |
| **`lib/`** | Hạ tầng HTTP Client dùng chung, lưu trữ token an toàn với SSR, xử lý URL xem/tải tài liệu và hàm tiện ích | `api-client.ts`, `auth-storage.ts`, `document-url.ts`, `utils.ts` |
| **`components/`** | Bộ UI Primitives theo chuẩn Shadcn/UI + Radix UI (`components/ui/`), khung bố cục & bảo vệ route (`Navbar`, `AuthGuard`, `AdminGuard`, `AdminSidebar`) và component nghiệp vụ (`DocumentCard`, `DocumentViewer`, `CategoryChart`, các Modal CRUD) | 15 UI primitives, 4 common/guard components, 6 feature components |
| **`types/`** | Định nghĩa TypeScript interfaces khớp 1-1 với DTO và cấu trúc lỗi của Backend | `api.types.ts`, `auth.types.ts`, `user.types.ts`, `document.types.ts`, `category.types.ts`, `report.types.ts` |

---

## 3. Luồng Xác thực JWT & Cơ chế Kiểm soát Tài khoản `BLOCKED` / `INACTIVE`

Hệ thống sử dụng cơ chế xác thực phi trạng thái (**Stateless JWT**) ký bằng thuật toán **HMAC-SHA256 (`HS256`)** với thời hạn mặc định **24 giờ (`86400000 ms`)** và mật khẩu lưu trữ băm qua **BCrypt (strength 12)**.

Điểm thiết kế quan trọng của E-Library 2.0 là **kiểm tra trạng thái tài khoản ở cả thời điểm đăng nhập lẫn trên từng request mang JWT**, đồng thời phân biệt chính xác giữa lỗi **thiếu quyền truy cập (`403 Forbidden`)** và lỗi **tài khoản bị khóa / phiên không còn hợp lệ (`401` / `403 Account Restricted`)**.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant FE as Next.js Frontend (api-client & AuthContext)
    participant Filter as JwtAuthenticationFilter
    participant AuthCtrl as AuthController / Protected Controller
    participant UDS as CustomUserDetailsService
    participant ExH as GlobalExceptionHandler
    participant DB as MySQL (users)

    Note over User,DB: Giai đoạn 1 - Đăng nhập (Hỗ trợ cả Username hoặc Email)
    User->>FE: Nhập username/email & password
    FE->>AuthCtrl: POST /api/auth/login
    AuthCtrl->>UDS: loadUserByUsername(identifier)
    UDS->>DB: findByUsernameOrEmail(identifier, identifier)
    alt Sai username/email hoặc sai mật khẩu
        AuthCtrl-->>ExH: BadCredentialsException
        ExH-->>FE: 401 Unauthorized (error = "Unauthorized")
        FE-->>User: Hiển thị thông báo sai thông tin đăng nhập
    else Tài khoản có status = BLOCKED hoặc INACTIVE
        UDS-->>ExH: LockedException / DisabledException
        ExH-->>FE: 403 Forbidden (error = "Account Restricted")
        FE-->>User: Báo tài khoản đã bị khóa hoặc ngừng hoạt động
    else Tài khoản ACTIVE & mật khẩu khớp
        AuthCtrl-->>FE: 200 OK ApiResponse<AuthResponse> (Bearer accessToken)
        FE->>FE: Lưu token vào localStorage, gọi GET /api/users/me & /users/me/favorites
    end

    Note over User,DB: Giai đoạn 2 - Truy cập API có đính kèm Authorization: Bearer <token>
    FE->>Filter: Request kèm Header Authorization: Bearer <token>
    Filter->>Filter: tokenProvider.validateToken(jwt)
    Filter->>UDS: loadUserByUsername(username)
    UDS->>DB: Kiểm tra lại trạng thái User hiện tại trong DB
    alt Token hết hạn / sai chữ ký HOẶC User vừa bị Admin chuyển sang BLOCKED/INACTIVE
        UDS-->>Filter: Ném ngoại lệ -> SecurityContextHolder.clearContext()
        Filter-->>FE: 401 hoặc 403 (Empty Body từ Spring Security Filter)
        FE->>FE: Phát sự kiện AUTH_FORCE_LOGOUT -> Xóa token -> Chuyển về /login?reason=restricted
    else User hợp lệ (ACTIVE) nhưng DOC_GIA gọi API của QUAN_TRI_VIEN
        Filter->>AuthCtrl: Nạp ROLE_DOC_GIA vào SecurityContext
        AuthCtrl-->>ExH: AccessDeniedException (@PreAuthorize)
        ExH-->>FE: 403 Forbidden (JSON error = "Forbidden")
        FE-->>User: Hiện thông báo "Bạn không có quyền", GIỮ NGUYÊN phiên đăng nhập
    else User hợp lệ & đủ quyền
        Filter->>AuthCtrl: Cho phép thực thi Controller
        AuthCtrl-->>FE: 200 OK / 201 Created ApiResponse<T>
    end
```

### Bảng Tổng hợp Ma trận Xử lý `401` / `403` tại `api-client.ts`

| Tình huống Thực tế | Mã HTTP & Phản hồi từ Backend | Hành vi tại `api-client.ts` & `AuthContext` |
| :--- | :--- | :--- |
| Nhập sai mật khẩu tại `/login` | `401 Unauthorized` (`error: "Unauthorized"`) | Bỏ qua force-logout (`isAuthEndpoint`), hiển thị lỗi trực tiếp trên form đăng nhập |
| Đăng nhập vào tài khoản `BLOCKED` / `INACTIVE` | `403 Forbidden` (`error: "Account Restricted"`) | Hiển thị thông báo tài khoản bị khóa/chưa kích hoạt trên form đăng nhập |
| JWT hết hạn hoặc bị sửa đổi khi đang dùng app | `401 Unauthorized` hoặc `403` không có JSON body | Xóa `localStorage`, phát `AUTH_FORCE_LOGOUT` (`reason=expired`/`restricted`), điều hướng về `/login` |
| Admin khóa tài khoản (`BLOCKED`) khi user đang online | `JwtAuthenticationFilter` xóa `SecurityContext` → `403` rỗng cho route `.authenticated()` | Nhận diện `hadToken && !hasJsonBody`, tự động đăng xuất ngay lập tức và chuyển về `/login?reason=restricted` |
| Độc giả (`DOC_GIA`) cố gọi API dành riêng cho Admin | `403 Forbidden` (`error: "Forbidden"` từ `GlobalExceptionHandler`) | Chỉ ném `ApiError` hiển thị toast thiếu quyền, **không** xóa phiên đăng nhập hợp lệ của Độc giả |

---

## 4. Cơ chế Proxy Xem PDF & Ảnh bìa Cùng Origin (`/api/documents/view/[fileName]`)

### 4.1. Bài toán Kỹ thuật

Khi tích hợp trình xem PDF trực tiếp và hiển thị ảnh bìa giữa Frontend (`http://localhost:3000`) và Backend (`http://localhost:8080/api`), có 2 rào cản bảo mật và giao thức mặc định:

1. **Chặn nhúng khung khác Origin (`X-Frame-Options: DENY`):** Spring Security 6 mặc định đính kèm header `X-Frame-Options: DENY` trên mọi phản hồi để chống tấn công Clickjacking. Nếu Frontend nhúng trực tiếp `<iframe src="http://localhost:8080/api/documents/view/...">`, trình duyệt sẽ từ chối hiển thị nội dung PDF.
2. **Định dạng MIME của Ảnh bìa:** Trường `coverImageUrl` trong `DocumentDto` mặc định trỏ tới `/api/documents/download/{fileName}` với `Content-Type: application/octet-stream` và `Content-Disposition: attachment`, phù hợp để tải tệp nhưng không tối ưu để hiển thị trực tiếp trong thẻ `<img>`.

### 4.2. Giải pháp Same-Origin Streaming Proxy trên Next.js

Thay vì hạ thấp cấu hình bảo mật `SecurityConfig.java` của Backend, `library-frontend-web` triển khai một **Next.js App Router Route Handler** tại `src/app/api/documents/view/[fileName]/route.ts` kết hợp bộ chuyển đổi URL `src/lib/document-url.ts`:

```mermaid
sequenceDiagram
    participant Browser as Trình duyệt (iframe / img)
    participant DocUrl as document-url.ts
    participant Proxy as Next.js Route Handler (/api/documents/view/[fileName])
    participant Backend as Spring Boot (GET /api/documents/view/{fileName})
    participant Disk as Thư mục uploads/

    Browser->>DocUrl: getInlineViewUrl(doc.fileUrl) / getCoverImageUrl(doc.coverImageUrl)
    DocUrl-->>Browser: Trả về "/api/documents/view/{UUID_fileName}" (Cùng origin :3000)
    Browser->>Proxy: GET /api/documents/view/{fileName} (kèm Header Range nếu tua trang PDF)
    Proxy->>Proxy: Kiểm tra chống Path Traversal (chặn "..", "/", "\")
    Proxy->>Backend: Server-to-Server GET http://localhost:8080/api/documents/view/{fileName} (Forward Range)
    Backend->>Disk: FileStorageService.loadFileAsResource(fileName)
    Disk-->>Backend: File Stream
    Backend-->>Proxy: 200 OK / 206 Partial Content (application/pdf hoặc image/*, Accept-Ranges: bytes)
    Proxy-->>Browser: Stream trực tiếp body + Content-Disposition: inline (Loại bỏ X-Frame-Options: DENY)
```

### 4.3. Đặc điểm Kỹ thuật của Cơ chế Proxy

- **Bảo mật chống Path Traversal hai lớp:** Route Handler ở Frontend từ chối ngay mã `400` nếu `fileName` chứa `..`, `/` hoặc `\`; đồng thời `FileStorageService` ở Backend chuẩn hóa `Path.normalize()` để đảm bảo chỉ đọc tệp bên trong thư mục `uploads/`.
- **Streaming không đệm toàn bộ file vào RAM:** Sử dụng trực tiếp `ReadableStream` (`upstreamResponse.body`) từ `fetch` server-to-server và chuyển tiếp các header `content-length`, `content-range`, `accept-ranges`, `etag`, `last-modified` cùng mã `206 Partial Content`, giúp trình đọc PDF tải từng phần mượt mà với tệp dung lượng lớn (tối đa `100MB`).
- **Phân tách rõ luồng Xem và luồng Tải về:**
  - **Xem trực tiếp PDF & hiển thị Ảnh bìa:** Đi qua `/api/documents/view/{fileName}` cùng origin (`Content-Disposition: inline`).
  - **Tải tệp về máy:** Đi thẳng tới `${NEXT_PUBLIC_API_URL}/documents/download/{fileName}` (`Content-Disposition: attachment`).
