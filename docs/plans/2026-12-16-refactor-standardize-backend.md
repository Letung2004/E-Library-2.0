# Kế Hoạch Tái Cấu Trúc & Chuẩn Hóa Toàn Bộ Backend (`library-backend` — Phase 1)

## 1. Mục tiêu (Goal)

Tái cấu trúc và chuẩn hóa toàn bộ mã nguồn Backend Spring Boot trong thư mục `library-backend` tuân thủ nghiêm ngặt kiến trúc phân lớp (`Controller` -> `Service` -> `Repository`) và các guardrails bảo mật/chất lượng tại [AGENTS.md](file:///D:/Du_an/E-Library-main/E-Library-main/AGENTS.md), giải quyết dứt điểm **10 vấn đề kỹ thuật ở Mục 5 của [PRD.md](file:///D:/Du_an/E-Library-main/E-Library-main/PRD.md)**:

1. Loại bỏ triệt để lỗi lặp prefix `/api/api/` trên Controller & `DocumentMapper`, đồng bộ phân quyền trong `SecurityConfig`.
2. Chuẩn hóa số liệu thống kê `(totalUsers, totalDocuments, totalCategories)` giữa `GET /api/documents/stats` và `GET /api/reports/dashboard`.
3. Bọc `ApiResponse<T>` cho toàn bộ **23 REST API JSON**, giữ nguyên raw stream/HTML cho **5 endpoint tải/xem/preview file và xuất CSV**.
4. Ngoại vi hóa toàn bộ cấu hình nhạy cảm (`DB_PASSWORD`, `JWT_SECRET`,...) sang biến môi trường kèm `.env.example`, không hardcode secret.
5. Chặn đăng nhập và vô hiệu hóa xác thực JWT đối với cả tài khoản `INACTIVE` lẫn `BLOCKED` (chỉ cho phép `ACTIVE`).
6. Đồng bộ trường `fullName` từ `RegisterRequest` -> `User` -> `UserMapper` -> `UserDto`.
7. Xóa file vật lý (`filePath`, `coverImage`) khi xóa `Document` và chặn xóa `Category` đang gắn với tài liệu (`409 Conflict`).
8. Khắc phục lỗi thiếu vùng cache `reports` trong cả `application.properties` lẫn `CacheConfig.java`, đồng bộ `@CacheEvict` liên vùng.
9. Bổ sung đầy đủ Bean Validation (`@Valid` + constraint annotations trên Request DTO), chuẩn hóa `GlobalExceptionHandler`, sửa lỗi đăng nhập bằng `email` (`findByUsernameOrEmail`) và bỏ tiêm `UserRepository` trực tiếp ở `AuthController`.
10. Dọn sạch dependency JavaFX thừa trong `pom.xml`, tích hợp Swagger UI (`springdoc-openapi-starter-webmvc-ui` tại `/api/swagger-ui.html`) và xây dựng bộ Unit Test JUnit 5 + Mockito (`mvn test` xanh 100%).

> [!NOTE]
> Kế hoạch này **không thay đổi cấu trúc bảng Database hiện có** (giữ nguyên 100% schema ERD tại Mục 2 của `PRD.md`). Mọi thay đổi trên `SecurityConfig.java` được liệt kê chi tiết dưới đây và chỉ thực hiện sau khi bạn phê duyệt.

---

## Điểm Cần Xác Nhận Trước Khi Thực Thi (User Review Required)

> [!IMPORTANT]
> **1. Đổi HTTP Status của các API `DELETE` JSON từ `204 No Content` sang `200 OK`:**  
> Theo chuẩn HTTP (RFC 9110), phản hồi `204 No Content` không được phép chứa body. Để bọc toàn bộ API JSON trong `ApiResponse<Void>` (`{ "success": true, "message": "...", "data": null, "timestamp": "..." }`) giúp Frontend Next.js parse JSON đồng nhất, 3 endpoint `DELETE` (`/api/documents/{id}`, `/api/categories/{id}`, `/api/users/me/favorites/{documentId}`) sẽ trả về **`200 OK` kèm `ApiResponse<Void>`** thay vì `204 No Content`.

> [!IMPORTANT]
> **2. Quy ước mã lỗi HTTP chuẩn hóa tại `GlobalExceptionHandler`:**  
> - Xóa danh mục đang chứa tài liệu hoặc trùng `username`/`email`/`categoryName` -> **`409 Conflict`** (`ResourceConflictException`).
> - Sai thông tin đăng nhập -> **`401 Unauthorized`**; tài khoản bị khóa (`BLOCKED`) hoặc vô hiệu hóa (`INACTIVE`) -> **`403 Forbidden`**; không đủ quyền (`AccessDeniedException`) -> **`403 Forbidden`**.
> - Dữ liệu đầu vào/file upload không hợp lệ -> **`400 Bad Request`** (`MethodArgumentNotValidException`, `BadRequestException`, `IllegalArgumentException`).
> - Không tìm thấy bản ghi hoặc đường dẫn API không tồn tại -> **`404 Not Found`** (`ResourceNotFoundException`, `NoResourceFoundException`).

> [!WARNING]
> **3. Bật Static Resource Mappings để Swagger UI hoạt động trên Spring Boot 3.2.12:**  
> Hiện tại `application.properties` và `application-prod.properties` đặt `spring.web.resources.add-mappings=false` và `spring.mvc.throw-exception-if-no-handler-found=true` (cờ đã deprecated trên Spring Boot 3.2), khiến các tài nguyên tĩnh WebJars của Swagger UI (`/api/swagger-ui/**`) bị chặn. Kế hoạch sẽ gỡ 2 dòng này và bắt `NoResourceFoundException` trong `GlobalExceptionHandler` để vừa mở được `/api/swagger-ui.html`, vừa trả `404 JSON` chuẩn cho mọi URL không tồn tại.

---

## 2. Danh sách file thay đổi (Target Files)

### 2.1. Cấu hình Build, Môi trường & Tài nguyên (7 files)
- `[MODIFY]` [pom.xml](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/pom.xml) — Xóa 3 dependency `org.openjfx` (`javafx-controls`, `javafx-fxml`, `javafx-base`) và property `javafx.version`; thêm `springdoc-openapi-starter-webmvc-ui` (`2.5.0` tương thích Spring Boot `3.2.12`).
- `[MODIFY]` [application.properties](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/resources/application.properties) — Thêm `spring.config.import=optional:file:.env[.properties]`, chuyển DB/JWT/CORS sang `${ENV_VAR:default_local}`, thêm `reports` vào `spring.cache.cache-names`, cấu hình `springdoc.*`, bỏ `spring.web.resources.add-mappings=false`.
- `[MODIFY]` [application-prod.properties](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/resources/application-prod.properties) — Đồng bộ `server.servlet.context-path=${SERVER_CONTEXT_PATH:/api}`, bắt buộc truyền `${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}`, `${JWT_SECRET}` từ môi trường (không hardcode), bỏ `spring.web.resources.add-mappings=false`.
- `[NEW]` `library-backend/.env.example` — Mẫu khai báo đầy đủ các biến môi trường cần thiết cho Backend.
- `[MODIFY]` [docker-compose.yml](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/docker-compose.yml) — Thay mật khẩu hardcode bằng biến môi trường `${...}` đọc từ `.env`.
- `[DELETE]` [styles.css](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/resources/styles/styles.css) — Xóa file CSS rỗng (0 byte) tàn dư của JavaFX.
- *(Đã kiểm tra)* [.gitignore](file:///D:/Du_an/E-Library-main/E-Library-main/.gitignore) & [library-backend/.gitignore](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/.gitignore) — Đã có sẵn quy tắc chặn `.env`, `.env.*` và cho phép `!.env.example` (giữ nguyên, xác nhận lại ở bước nghiệm thu).

### 2.2. Tầng Config, Constants & Security (8 files)
- `[MODIFY]` [SecurityConfig.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/config/SecurityConfig.java) — Kích hoạt `.cors(...)`, mở public cho Swagger UI (`/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`) & `/actuator/health`, đặt rule `GET /documents/stats` (`QUAN_TRI_VIEN`) trước `GET /documents/**`, đồng bộ toàn bộ route sau khi bỏ `/api` dư thừa.
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/config/OpenApiConfig.java` — Cấu hình thông tin tài liệu OpenAPI 3 và nút `Authorize` Bearer JWT trên giao diện Swagger UI.
- `[MODIFY]` [CacheConfig.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/config/CacheConfig.java) — Bổ sung `"reports"` vào `ConcurrentMapCacheManager` (nguyên nhân gốc gây lỗi thiếu cache `reports` lúc runtime).
- `[MODIFY]` [CorsConfig.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/config/CorsConfig.java) — Đọc danh sách origin cho phép từ `${cors.allowed-origins}` thay vì hardcode `https://yourdomain.com`.
- `[MODIFY]` [DataInitializer.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/config/DataInitializer.java) — Cho phép cấu hình mật khẩu khởi tạo mặc định qua biến môi trường `${app.init.admin-password:admin123}`, `${app.init.reader-password:reader123}`.
- `[MODIFY]` [AppConstants.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/constants/AppConstants.java) — Thêm `CACHE_REPORTS = "reports"` và sửa `ROLE_USER = "DOC_GIA"`.
- `[MODIFY]` [CustomUserDetailsService.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/security/CustomUserDetailsService.java) — Dùng `findByUsernameOrEmail`, chặn tất cả trạng thái khác `UserStatus.ACTIVE` (ném `LockedException` cho `BLOCKED` và `DisabledException` cho `INACTIVE`).
- `[MODIFY]` [JwtAuthenticationFilter.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/security/JwtAuthenticationFilter.java) — Kiểm tra `userDetails.isEnabled() && userDetails.isAccountNonLocked()` trước khi nạp `SecurityContextHolder`.

### 2.3. Tầng Exception, DTO & Mapper (12 files)
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/exception/BadRequestException.java` — Exception nghiệp vụ lỗi đầu vào (`400 Bad Request`).
- `[NEW]` `library-backend/src/main/java/com/example/elibrary/exception/ResourceConflictException.java` — Exception xung đột dữ liệu/ràng buộc khóa ngoại (`409 Conflict`).
- `[MODIFY]` [GlobalExceptionHandler.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/exception/GlobalExceptionHandler.java) — Bổ sung xử lý `BadRequestException` (`400`), `ResourceConflictException` (`409`), `BadCredentialsException`/`AuthenticationException` (`401`), `LockedException`/`DisabledException`/`AccessDeniedException` (`403`), `NoResourceFoundException` (`404`), `ConstraintViolationException` (`400`), và gắn `request.getRequestURI()` vào `path`.
- `[MODIFY]` [ErrorResponse.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/exception/ErrorResponse.java) — Bổ sung `@Builder.Default private boolean success = false;` để đồng bộ cờ `success` với `ApiResponse<T>` cho Frontend.
- `[MODIFY]` [ValidationErrorResponse.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/exception/ValidationErrorResponse.java) — Bổ sung `@Builder.Default private boolean success = false;`.
- `[MODIFY]` [UserDto.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/dto/UserDto.java) — Thêm trường `private String fullName;`.
- `[MODIFY]` [LoginRequest.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/dto/LoginRequest.java) — Thêm `@NotBlank` cho `username` và `password`.
- `[MODIFY]` [RegisterRequest.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/dto/RegisterRequest.java) — Thêm `@NotBlank`, `@Size`, `@Email` cho `username`, `password`, `email`, `fullName`; xóa getter/setter thủ công dư thừa (đã có `@Data`).
- `[MODIFY]` [PasswordChangeRequest.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/dto/PasswordChangeRequest.java) — Thêm `@NotBlank` và `@Size(min = 6, max = 100)` cho `oldPassword`, `newPassword`.
- `[MODIFY]` [AdminUserUpdateRequest.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/dto/AdminUserUpdateRequest.java) — Thêm `@NotNull` cho `role` và `status`.
- `[MODIFY]` [DocumentUpdateRequest.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/dto/DocumentUpdateRequest.java) — Thêm `@NotBlank`, `@Size`, `@Min`, `@Max` đồng bộ với `DocumentCreateRequest`.
- `[MODIFY]` [DocumentMapper.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/mapper/DocumentMapper.java) & [UserMapper.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/mapper/UserMapper.java) — Sửa đường dẫn `/documents/download/` trong `DocumentMapper` (kèm fallback an toàn khi chạy ngoài HTTP context) và ánh xạ `fullName` trong `UserMapper`.

### 2.4. Tầng Repository, Service & Controller (16 files)
- `[MODIFY]` [UserRepository.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/repository/UserRepository.java) — Thêm `Optional<User> findByUsernameOrEmail(String username, String email);`.
- `[MODIFY]` [DocumentRepository.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/repository/DocumentRepository.java) — Thêm `boolean existsByCategories_CategoryId(Integer categoryId);`.
- `[MODIFY]` [FavoriteDocumentRepository.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/repository/FavoriteDocumentRepository.java) — Thêm `void deleteByDocument_DocumentId(Integer documentId);` để dọn bản ghi yêu thích trước khi xóa tài liệu.
- `[MODIFY]` [AuthService.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/service/AuthService.java) — Trả về `AuthResponse` dùng `findByUsernameOrEmail`, lưu `fullName` khi đăng ký, phân tách rõ ngoại lệ `LockedException`/`DisabledException`/`BadCredentialsException`, bổ sung `@CacheEvict(value = {"users", "dashboardStats"}, allEntries = true)` khi đăng ký.
- `[MODIFY]` [DocumentService.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/service/DocumentService.java) — Sửa `getDashboardStats()` trả đúng `(totalUsers, totalDocuments, totalCategories)` dùng chung cache key `'dashboard_stats'`; kiểm tra `categoryIds` trước khi lưu file; xóa bản ghi yêu thích + xóa file vật lý (`filePath`, `coverImage`) trong `deleteDocument()`; thêm `"reports"` vào `@CacheEvict`.
- `[MODIFY]` [CategoryService.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/service/CategoryService.java) — Hoàn thiện `hasDocuments()` bằng `documentRepository.existsByCategories_CategoryId(...)`, ném `ResourceConflictException` (`409`) khi xóa danh mục đang có tài liệu hoặc trùng tên danh mục, bổ sung `@CacheEvict` cho `dashboardStats`, `reports`, `documents`.
- `[MODIFY]` [FavoriteService.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/service/FavoriteService.java) — Chuyển sang `@RequiredArgsConstructor`, thay toàn bộ `RuntimeException` bằng `ResourceNotFoundException` (`404`).
- `[MODIFY]` [FileStorageService.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/service/FileStorageService.java) — Ném `BadRequestException` (`400`) cho lỗi validate file từ phía client (file rỗng, vượt dung lượng, sai định dạng) thay vì `FileStorageException` (`500`).
- `[MODIFY]` [UserService.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/service/UserService.java) — Chuẩn hóa `@CacheEvict(value = "users", allEntries = true)` và ném `ResourceConflictException` khi trùng email.
- `[MODIFY]` [ReportService.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/service/ReportService.java) — Chuẩn hóa exception khi xuất CSV thay cho `RuntimeException` thô.
- `[MODIFY]` [AuthController.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/controller/AuthController.java) — Bỏ tiêm `UserRepository` và bỏ `try-catch` + `ErrorResponse` nội bộ, thêm `@Valid`, bọc `ApiResponse<T>`.
- `[MODIFY]` [DocumentController.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/controller/DocumentController.java) — Bọc `ApiResponse<T>` cho 7 endpoint JSON, giữ nguyên 3 endpoint `/download/**`, `/view/**`, `/preview/**` (sửa URL nhúng trong `generatePreviewHtml` bằng `ServletUriComponentsBuilder`).
- `[MODIFY]` [CategoryController.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/controller/CategoryController.java) — Đổi `@RequestMapping("/categories")`, thêm `@Valid`, bọc `ApiResponse<T>`.
- `[MODIFY]` [UserController.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/controller/UserController.java) — Đổi `@RequestMapping("/users")`, bọc `ApiResponse<T>` cho toàn bộ 6 endpoint.
- `[MODIFY]` [AdminController.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/controller/AdminController.java) — Đổi `@RequestMapping("/admin")`, thêm `@Valid`, bọc `ApiResponse<T>`.
- `[MODIFY]` [ReportController.java](file:///D:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/controller/ReportController.java) — Đổi `@RequestMapping("/reports")`, bọc `ApiResponse<T>` cho `/dashboard` và `/documents-by-category`, giữ nguyên CSV stream cho `/export/**`.

### 2.5. Tầng Kiểm thử Tự động — Unit Tests (4 files)
- `[NEW]` `library-backend/src/test/java/com/example/elibrary/service/AuthServiceTest.java` — Kiểm thử đăng nhập bằng `username` & `email`, sai mật khẩu, tài khoản `BLOCKED`/`INACTIVE`, đăng ký lưu `fullName`, trùng `username`/`email`, đổi mật khẩu.
- `[NEW]` `library-backend/src/test/java/com/example/elibrary/service/DocumentServiceTest.java` — Kiểm thử tạo tài liệu, tìm theo ID, cập nhật, xóa tài liệu (xác nhận xóa cả `filePath` & `coverImage` trên đĩa), và thứ tự số liệu `getDashboardStats()`.
- `[NEW]` `library-backend/src/test/java/com/example/elibrary/service/CategoryServiceTest.java` — Kiểm thử tạo/cập nhật danh mục và chặn xóa danh mục đang gắn tài liệu (`ResourceConflictException`).
- `[NEW]` `library-backend/src/test/java/com/example/elibrary/security/CustomUserDetailsServiceTest.java` — Kiểm thử tải user bằng `username`/`email` và từ chối tài khoản `BLOCKED` (`LockedException`) / `INACTIVE` (`DisabledException`).

---

## 3. Các bước thực hiện chi tiết (Step-by-Step Changes)

```mermaid
flowchart LR
    P1["Bước 1: Build & Env<br/>pom.xml, .env.example,<br/>application*.properties"] --> P2["Bước 2: Security & Cache<br/>SecurityConfig, OpenApiConfig,<br/>CacheConfig, CustomUserDetails"]
    P2 --> P3["Bước 3: DTO, Mapper & Exception<br/>@Valid DTOs, UserDto.fullName,<br/>DocumentMapper, GlobalExceptionHandler"]
    P3 --> P4["Bước 4: Repository & Service<br/>Stats fix, File delete, Category check,<br/>Email login, CacheEvict"]
    P4 --> P5["Bước 5: Controller Standardization<br/>Fix /api/api/, @Valid,<br/>Wrap ApiResponse<T>"]
    P5 --> P6["Bước 6: Unit Tests<br/>JUnit 5 + Mockito<br/>mvnw.cmd test"]
```

### Bước 1: Dọn dẹp `pom.xml`, tích hợp Swagger UI & ngoại vi hóa cấu hình bảo mật (Vấn đề #4, #8, #10)
1. **`pom.xml`**:
   - Xóa `<javafx.version>` và 3 thẻ `<dependency>` của `javafx-controls`, `javafx-fxml`, `javafx-base`.
   - Thêm `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.5.0`.
   - Xóa file rỗng `src/main/resources/styles/styles.css`.
2. **`application.properties` & `application-prod.properties`**:
   - Khai báo `spring.config.import=optional:file:.env[.properties]` để Spring Boot tự nạp biến môi trường từ `library-backend/.env` khi chạy local.
   - Chuyển toàn bộ cấu hình nhạy cảm sang placeholder:
     ```properties
     server.port=${SERVER_PORT:8080}
     server.servlet.context-path=${SERVER_CONTEXT_PATH:/api}

     spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/elibrary_db?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true}
     spring.datasource.username=${DB_USERNAME:root}
     spring.datasource.password=${DB_PASSWORD:}

     jwt.secret=${JWT_SECRET:elibrary-local-dev-only-jwt-secret-key-min-32-bytes-2026}
     jwt.expiration=${JWT_EXPIRATION:86400000}
     jwt.refresh-expiration=${JWT_REFRESH_EXPIRATION:604800000}

     file.upload-dir=${FILE_UPLOAD_DIR:uploads}
     cors.allowed-origins=${CORS_ALLOWED_ORIGINS:http://localhost:3000,http://localhost:8080}

     spring.cache.type=simple
     spring.cache.cache-names=documents,categories,users,dashboardStats,reports

     springdoc.api-docs.path=/v3/api-docs
     springdoc.swagger-ui.path=/swagger-ui.html
     ```
   - Trong `application-prod.properties`: đặt `server.servlet.context-path=${SERVER_CONTEXT_PATH:/api}` và bắt buộc truyền `${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}`, `${JWT_SECRET}` (không có fallback mặc định trên prod).
   - Xóa 2 dòng `spring.mvc.throw-exception-if-no-handler-found=true` và `spring.web.resources.add-mappings=false` ở cả 2 file properties.
3. **Tạo `library-backend/.env.example` & cập nhật `docker-compose.yml`**:
   - Liệt kê đầy đủ các biến môi trường kèm chú thích rõ ràng trong `.env.example`.
   - Thay mật khẩu cứng trong `docker-compose.yml` bằng biến môi trường `${...}`.

### Bước 2: Chuẩn hóa `SecurityConfig`, `OpenApiConfig`, `CacheConfig` & Chặn tài khoản `BLOCKED` (Vấn đề #1, #5, #8, #10)
1. **`CacheConfig.java` & `AppConstants.java`**:
   - Bổ sung `"reports"` vào `new ConcurrentMapCacheManager("documents", "categories", "users", "dashboardStats", "reports")`.
   - Thêm `CACHE_REPORTS = "reports"` trong `AppConstants`.
2. **`OpenApiConfig.java` (`[NEW]`)**:
   - Khai báo bean `OpenAPI` với tiêu đề `"E-Library Management REST API"`, version `"1.0.0"`, và `SecurityScheme` kiểu HTTP Bearer JWT (`bearerAuth`).
3. **`SecurityConfig.java`**:
   - Bật `.cors(Customizer.withDefaults())`.
   - Sắp xếp thứ tự matcher chính xác theo path tương đối sau context-path `/api`:
     ```java
     auth
         // 1. Swagger UI, OpenAPI & Health Check (Public)
         .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
         .requestMatchers("/actuator/health", "/actuator/info").permitAll()

         // 2. Auth endpoints (Public)
         .requestMatchers("/auth/**").permitAll()

         // 3. Admin-only endpoints (Đặt GET /documents/stats TRƯỚC GET /documents/**)
         .requestMatchers(HttpMethod.GET, "/documents/stats").hasRole("QUAN_TRI_VIEN")
         .requestMatchers(HttpMethod.POST, "/documents", "/categories").hasRole("QUAN_TRI_VIEN")
         .requestMatchers(HttpMethod.PUT, "/documents/**", "/categories/**").hasRole("QUAN_TRI_VIEN")
         .requestMatchers(HttpMethod.DELETE, "/documents/**", "/categories/**").hasRole("QUAN_TRI_VIEN")
         .requestMatchers("/admin/**", "/reports/**").hasRole("QUAN_TRI_VIEN")

         // 4. Public Document & Category read/download/view/preview endpoints
         .requestMatchers(HttpMethod.GET, "/documents/**", "/categories", "/categories/**").permitAll()

         // 5. Authenticated User endpoints
         .requestMatchers("/users/**").authenticated()
         .anyRequest().authenticated();
     ```
4. **`CustomUserDetailsService.java` & `JwtAuthenticationFilter.java`**:
   - Trong `CustomUserDetailsService.loadUserByUsername(String usernameOrEmail)`:
     - Gọi `userRepository.findByUsernameOrEmail(usernameOrEmail, usernameOrEmail)`.
     - Nếu `user.getStatus() == UserStatus.BLOCKED` -> ném `new LockedException("Tài khoản đã bị khóa")`.
     - Nếu `user.getStatus() != UserStatus.ACTIVE` (bao gồm `INACTIVE`) -> ném `new DisabledException("Tài khoản chưa kích hoạt hoặc đã ngừng hoạt động")`.
   - Trong `JwtAuthenticationFilter`: kiểm tra `userDetails.isEnabled() && userDetails.isAccountNonLocked()` trước khi gán `Authentication` vào `SecurityContextHolder` để token cũ của user vừa bị Admin khóa bị từ chối ngay lập tức.

### Bước 3: Chuẩn hóa DTO Validation, Mapper & `GlobalExceptionHandler` (Vấn đề #1, #6, #9)
1. **DTO & Mapper**:
   - `UserDto`: thêm `private String fullName;`.
   - `UserMapper`: thêm `dto.setFullName(user.getFullName());`.
   - `DocumentMapper`: đổi `.path("/api/documents/download/")` thành `.path("/documents/download/")` cho cả `fileUrl` và `coverImageUrl`; bổ sung kiểm tra `RequestContextHolder.getRequestAttributes()` để fallback an toàn `"/api/documents/download/" + fileName` khi gọi trong Unit Test không có Servlet context.
   - Bổ sung Bean Validation annotations (`@NotBlank`, `@Email`, `@Size`, `@NotNull`, `@Min`, `@Max`) vào `LoginRequest`, `RegisterRequest`, `PasswordChangeRequest`, `AdminUserUpdateRequest`, `DocumentUpdateRequest`.
2. **Exceptions & `GlobalExceptionHandler`**:
   - Tạo `BadRequestException` (`400`) và `ResourceConflictException` (`409`).
   - Cập nhật `GlobalExceptionHandler` truyền `HttpServletRequest` vào các handler để ghi nhận `path = request.getRequestURI()`, xử lý riêng `ResourceConflictException` (`409`), `BadRequestException`/`IllegalArgumentException` (`400`), `LockedException`/`DisabledException`/`AccessDeniedException` (`403`), `BadCredentialsException`/`AuthenticationException` (`401`), `NoResourceFoundException` (`404`).

### Bước 4: Tái cấu trúc tầng Repository & Service (Vấn đề #2, #6, #7, #8, #9)
1. **Repositories**:
   - `UserRepository`: thêm `Optional<User> findByUsernameOrEmail(String username, String email);`.
   - `DocumentRepository`: thêm `boolean existsByCategories_CategoryId(Integer categoryId);`.
   - `FavoriteDocumentRepository`: thêm `void deleteByDocument_DocumentId(Integer documentId);`.
2. **`AuthService`**:
   - Đổi `authenticateUser(LoginRequest)` trả về trực tiếp `AuthResponse` (thay vì `String`), bên trong dùng `userRepository.findByUsernameOrEmail(identifier, identifier)` để lấy đúng `User` dù người dùng nhập `username` hay `email`.
   - Phân tách `catch` khi xác thực: giữ nguyên/chuyển tiếp `LockedException`, `DisabledException` (để trả `403` rõ lý do tài khoản bị khóa/ngừng hoạt động) và ném `BadCredentialsException` (`401`) khi sai username/email hoặc mật khẩu.
   - Trong `registerUser(RegisterRequest)`: lưu `.fullName(registerRequest.getFullName())`, ném `ResourceConflictException` (`409`) khi trùng `username` hoặc `email`, gắn `@CacheEvict(value = { "users", "dashboardStats" }, allEntries = true)`.
3. **`DocumentService`**:
   - Trong `createDocument`: kiểm tra sự tồn tại của `categoryIds` **trước** khi gọi `fileStorageService.storeFile(...)` để tránh sinh file rác nếu `categoryIds` sai.
   - Trong `deleteDocument(Integer id)`:
     1. Tìm `Document doc = findById(id)`.
     2. Gọi `favoriteRepository.deleteByDocument_DocumentId(id)` để tránh lỗi ràng buộc khóa ngoại `favorite_documents`.
     3. Gọi `documentRepository.delete(doc)`.
     4. Gọi `fileStorageService.deleteFile(doc.getFilePath())` và nếu `StringUtils.hasText(doc.getCoverImage())` thì gọi `fileStorageService.deleteFile(doc.getCoverImage())`.
   - Trong `getDashboardStats()`: sửa lại đúng thứ tự và nguồn dữ liệu `(userRepository.count(), documentRepository.count(), categoryRepository.count())` với `@Cacheable(value = "dashboardStats", key = "'dashboard_stats'")`.
   - Cập nhật `@CacheEvict(value = { "documents", "dashboardStats", "reports" }, allEntries = true)` trên `createDocument`, `updateDocument`, `deleteDocument`.
4. **`CategoryService`**:
   - Tiêm thêm `DocumentRepository`.
   - Cài đặt `hasDocuments(Category category)` trả về `documentRepository.existsByCategories_CategoryId(category.getCategoryId())`.
   - Trong `delete(Integer id)`: nếu `hasDocuments(category)` là `true` -> ném `new ResourceConflictException("Không thể xóa danh mục đang chứa tài liệu")`.
   - Cập nhật `@CacheEvict` trên `create`/`delete` (`{"categories", "dashboardStats", "reports"}`) và `update` (`{"categories", "documents", "reports"}`).
5. **`FavoriteService`, `FileStorageService`, `UserService`, `ReportService`**:
   - `FavoriteService`: dùng `@RequiredArgsConstructor`, thay 2 chỗ `new RuntimeException(...)` bằng `new ResourceNotFoundException(...)`.
   - `FileStorageService`: ném `BadRequestException` khi file upload vi phạm kích thước/định dạng/tên file.
   - `UserService`: dùng `@CacheEvict(value = "users", allEntries = true)` khi cập nhật user/profile và ném `ResourceConflictException` khi trùng email.

### Bước 5: Chuẩn hóa toàn bộ 6 Controller với `@Valid` & `ApiResponse<T>` (Vấn đề #1, #3, #9)
1. **Sửa `@RequestMapping` (bỏ `/api` dư thừa)**:
   - `AdminController`: `@RequestMapping("/admin")`
   - `CategoryController`: `@RequestMapping("/categories")`
   - `ReportController`: `@RequestMapping("/reports")`
   - `UserController`: `@RequestMapping("/users")`
   - `AuthController` (`/auth`) & `DocumentController` (`/documents`): giữ nguyên.
2. **Thêm `@Valid` & dọn kiến trúc Controller**:
   - Thêm `@Valid` cho `LoginRequest`, `RegisterRequest` (`AuthController`), `CategoryCreateUpdateRequest` (`CategoryController` — `POST` & `PUT`), `AdminUserUpdateRequest` (`AdminController` — `PUT`).
   - Xóa `UserRepository`, khối `try-catch` và class `ErrorResponse` nội bộ khỏi `AuthController`.
3. **Bọc `ApiResponse<T>` cho 23 endpoint JSON & giữ nguyên 5 endpoint file/CSV**:
   - **23 endpoint JSON**: Trả về `ResponseEntity<ApiResponse<T>>` (`201 Created` cho `POST /auth/register`, `POST /documents`, `POST /categories`; `200 OK` cho các endpoint `GET`, `PUT`, `DELETE`, `POST /auth/login`, `POST /users/me/favorites/{documentId}`).
   - **5 endpoint giữ nguyên raw response**:
     - `GET /documents/download/{fileName}` -> `ResponseEntity<Resource>`
     - `GET /documents/view/{fileName}` -> `ResponseEntity<Resource>`
     - `GET /documents/preview/{fileName}` -> `ResponseEntity<String>` (`text/html`, sửa `fileUrl` bằng `ServletUriComponentsBuilder.fromCurrentContextPath().path("/documents/view/").path(fileName).toUriString()`)
     - `GET /reports/export/users` -> `void` (`text/csv`)
     - `GET /reports/export/documents-by-category` -> `void` (`text/csv; charset=UTF-8`)

### Bước 6: Viết Unit Test bằng JUnit 5 + Mockito (Vấn đề #10 & Guardrail `AGENTS.md`)
1. **`AuthServiceTest`**:
   - Đăng nhập thành công bằng `username` -> trả `AuthResponse` đủ thông tin.
   - Đăng nhập thành công bằng `email` -> gọi `findByUsernameOrEmail`, trả đúng `username` & `email` của user.
   - Đăng nhập thất bại khi sai mật khẩu (`BadCredentialsException`), tài khoản `BLOCKED` (`LockedException`), tài khoản `INACTIVE` (`DisabledException`).
   - Đăng ký thành công -> lưu đúng `fullName`, mã hóa mật khẩu, gán `Role.DOC_GIA` & `UserStatus.ACTIVE`.
   - Đăng ký thất bại khi trùng `username` hoặc `email` (`ResourceConflictException`).
   - Đổi mật khẩu thành công & thất bại khi sai mật khẩu cũ.
2. **`DocumentServiceTest`**:
   - Tạo tài liệu thành công (có `file`, `coverImage`, `categoryIds`) & thất bại khi `categoryIds` không tồn tại (đảm bảo không lưu file rác).
   - Tìm tài liệu theo ID thành công & ném `ResourceNotFoundException` khi không tồn tại.
   - Cập nhật metadata & danh mục tài liệu.
   - Xóa tài liệu -> `verify(fileStorageService).deleteFile(filePath)` và `verify(fileStorageService).deleteFile(coverImage)` được gọi đầy đủ.
   - `getDashboardStats()` -> kiểm tra chính xác `totalUsers`, `totalDocuments`, `totalCategories` không bị đảo vị trí.
3. **`CategoryServiceTest` & `CustomUserDetailsServiceTest`**:
   - Xác nhận chặn xóa danh mục đang có tài liệu (`ResourceConflictException`) và cho phép xóa danh mục trống.
   - Xác nhận `CustomUserDetailsService` chỉ cho phép `UserStatus.ACTIVE` và chặn cả `BLOCKED` lẫn `INACTIVE`.

---

## 4. Tiêu chí nghiệm thu (Verification)

### 4.1. Kiểm thử tự động (Automated Tests)
Chạy tại thư mục `library-backend`:
```powershell
.\mvnw.cmd clean test
```
- **Kỳ vọng:** Biên dịch thành công không còn phụ thuộc JavaFX, toàn bộ test suite (`AuthServiceTest`, `DocumentServiceTest`, `CategoryServiceTest`, `CustomUserDetailsServiceTest`) đạt **100% PASS (`BUILD SUCCESS`)**.
- Sau khi kiểm tra xong, chạy `.\mvnw.cmd clean` để đảm bảo không để lại thư mục `target/` trong workspace theo guardrail của `AGENTS.md`.

### 4.2. Danh mục kiểm tra thủ công / Tích hợp (Manual Verification Checklist)
1. **Routing & Swagger UI:** Khởi chạy ứng dụng, mở `http://localhost:8080/api/swagger-ui.html` hiển thị đầy đủ 28 endpoints với prefix chuẩn `/api/...` (không còn bất kỳ route `/api/api/...` nào).
2. **Bảo mật & Trạng thái tài khoản:**
   - Kiểm tra `application.properties` và `application-prod.properties` không còn chuỗi mật khẩu cứng `123456789` hay `jwt.secret` sản xuất; file `library-backend/.env.example` đầy đủ biến và `.env` bị chặn bởi `git check-ignore`.
   - Dùng tài khoản Admin khóa user (`PUT /api/admin/users/{id}` với `status = "BLOCKED"`), xác nhận user đó không thể đăng nhập (`403`) và JWT cũ của user đó cũng bị từ chối ngay lập tức.
3. **Chuẩn dữ liệu & Ràng buộc nghiệp vụ:**
   - Đăng ký user mới có `fullName` -> đăng nhập bằng **email** thành công -> gọi `GET /api/users/me` thấy trả về `ApiResponse<UserDto>` có đủ `fullName`.
   - Gọi `GET /api/documents/stats` và `GET /api/reports/dashboard` trả về cùng bộ số liệu `{ totalUsers, totalDocuments, totalCategories }` bọc trong `ApiResponse<DashboardStatsDto>`.
   - Thử xóa danh mục đang gắn với tài liệu -> nhận `409 Conflict`; xóa tài liệu -> cả file gốc và ảnh bìa tương ứng trong `uploads/` bị xóa sạch.
   - Các endpoint `/api/documents/download/{file}`, `/api/documents/view/{file}`, `/api/documents/preview/{file}`, `/api/reports/export/**` tải/hiển thị đúng định dạng gốc (binary/HTML/CSV).
