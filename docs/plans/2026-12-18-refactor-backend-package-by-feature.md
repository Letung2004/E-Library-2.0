# Kế Hoạch Tái Cấu Trúc Thư Mục Backend Sang Package by Feature (`library-backend` — 5 Đợt Độc Lập)

## 1. Mục tiêu (Goal)

Chuyển đổi toàn bộ cấu trúc thư mục mã nguồn của `library-backend` (**66 file `src/main/java`** và **4 file `src/test/java`** — giữ nguyên `LibrarysystemApplication.java` ở package gốc `com.example.elibrary`) từ mô hình **Package by Layer** sang **Package by Feature (Modular Monolith)** gồm 6 phân hệ rõ ràng: `common/`, `auth/`, `user/`, `category/`, `report/`, `document/`.

Quá trình refactor được chia thành **5 đợt (batches) độc lập, tuần tự và an toàn**:
1. **Không thay đổi logic nghiệp vụ, cấu trúc bảng Database, quy tắc phân quyền `SecurityConfig` hay bất kỳ URL/JSON contract nào của 28 REST API** (Frontend `library-frontend-web` giữ nguyên 100% không cần chỉnh sửa).
2. **Bảo toàn kiến trúc phân lớp nghiêm ngặt** `Controller` → `Service` → `Repository` ngay bên trong từng feature package theo đúng quy định tại [AGENTS.md](file:///d:/Du_an/E-Library-main/E-Library-main/AGENTS.md).
3. **Kiểm soát rủi ro từng bước:** Sau mỗi đợt đều phải cập nhật đầy đủ `package`/`import` liên đới và vượt qua cổng kiểm tra biên dịch/test (`.\mvnw.cmd test-compile` / `.\mvnw.cmd test`) trước khi bước sang đợt kế tiếp.
4. **Sẵn sàng cho Phase 2 (Spring AI / RAG):** Tách biệt hoàn toàn hạ tầng dùng chung (`common/storage`, `common/security`) và từng miền nghiệp vụ để dễ dàng cắm thêm module `com.example.elibrary.ai` ở giai đoạn tiếp theo.

---

## 2. Danh sách file thay đổi (Target Files)

> [!NOTE]
> Trong Git/Java, thao tác di chuyển một class sang package mới tương ứng với việc xóa đường dẫn cũ (`[DELETE]`) và tạo tại đường dẫn mới (`[NEW]`) kèm cập nhật khai báo `package` + `import`. Tổng cộng có **69/70 file Java được di chuyển** (`LibrarysystemApplication.java` giữ nguyên vị trí gốc), **1 file cấu hình `[MODIFY]`** và **2 file tài liệu kỹ thuật `[MODIFY]`**.

### 2.1. File giữ nguyên tại Package gốc (`com.example.elibrary` — 1 file)
- *(Giữ nguyên)* [LibrarysystemApplication.java](file:///d:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/java/com/example/elibrary/LibrarysystemApplication.java) — Đặt tại `com.example.elibrary` để `@SpringBootApplication` tự động quét toàn bộ `@Entity`, `@Repository`, `@Service`, `@RestController`, `@Configuration` ở mọi package con.

### 2.2. Đợt 1 — Khung hạ tầng `common/` (20 file Java di chuyển + 1 file cấu hình)
- **Cấu hình chung (`common/config/` — 5 files):**
  - `[DELETE]` `.../elibrary/config/CacheConfig.java` → `[NEW]` `.../elibrary/common/config/CacheConfig.java`
  - `[DELETE]` `.../elibrary/config/CorsConfig.java` → `[NEW]` `.../elibrary/common/config/CorsConfig.java`
  - `[DELETE]` `.../elibrary/config/DataInitializer.java` → `[NEW]` `.../elibrary/common/config/DataInitializer.java`
  - `[DELETE]` `.../elibrary/config/OpenApiConfig.java` → `[NEW]` `.../elibrary/common/config/OpenApiConfig.java`
  - `[DELETE]` `.../elibrary/config/SecurityConfig.java` → `[NEW]` `.../elibrary/common/config/SecurityConfig.java` *(Chỉ cập nhật `package` và `import JwtAuthenticationFilter`, giữ nguyên 100% logic bảo mật)*
- **Hằng số & Wrapper DTO (`common/constants/`, `common/dto/` — 2 files):**
  - `[DELETE]` `.../elibrary/constants/AppConstants.java` → `[NEW]` `.../elibrary/common/constants/AppConstants.java`
  - `[DELETE]` `.../elibrary/dto/ApiResponse.java` → `[NEW]` `.../elibrary/common/dto/ApiResponse.java`
- **Xử lý ngoại lệ toàn cục (`common/exception/` — 7 files):**
  - `[DELETE]` `.../elibrary/exception/BadRequestException.java` → `[NEW]` `.../elibrary/common/exception/BadRequestException.java`
  - `[DELETE]` `.../elibrary/exception/ErrorResponse.java` → `[NEW]` `.../elibrary/common/exception/ErrorResponse.java`
  - `[DELETE]` `.../elibrary/exception/FileStorageException.java` → `[NEW]` `.../elibrary/common/exception/FileStorageException.java`
  - `[DELETE]` `.../elibrary/exception/GlobalExceptionHandler.java` → `[NEW]` `.../elibrary/common/exception/GlobalExceptionHandler.java`
  - `[DELETE]` `.../elibrary/exception/ResourceConflictException.java` → `[NEW]` `.../elibrary/common/exception/ResourceConflictException.java`
  - `[DELETE]` `.../elibrary/exception/ResourceNotFoundException.java` → `[NEW]` `.../elibrary/common/exception/ResourceNotFoundException.java`
  - `[DELETE]` `.../elibrary/exception/ValidationErrorResponse.java` → `[NEW]` `.../elibrary/common/exception/ValidationErrorResponse.java`
- **Bảo mật JWT (`common/security/` — 4 files):**
  - `[DELETE]` `.../elibrary/config/JwtProperties.java` → `[NEW]` `.../elibrary/common/security/JwtProperties.java`
  - `[DELETE]` `.../elibrary/security/CustomUserDetailsService.java` → `[NEW]` `.../elibrary/common/security/CustomUserDetailsService.java`
  - `[DELETE]` `.../elibrary/security/JwtAuthenticationFilter.java` → `[NEW]` `.../elibrary/common/security/JwtAuthenticationFilter.java`
  - `[DELETE]` `.../elibrary/security/JwtTokenProvider.java` → `[NEW]` `.../elibrary/common/security/JwtTokenProvider.java`
- **Lưu trữ tệp vật lý (`common/storage/` — 2 files):**
  - `[DELETE]` `.../elibrary/config/FileStorageProperties.java` → `[NEW]` `.../elibrary/common/storage/FileStorageProperties.java`
  - `[DELETE]` `.../elibrary/service/FileStorageService.java` → `[NEW]` `.../elibrary/common/storage/FileStorageService.java`
- **Cấu hình ứng dụng (1 file):**
  - `[MODIFY]` [application.properties](file:///d:/Du_an/E-Library-main/E-Library-main/library-backend/src/main/resources/application.properties) — Đổi `logging.level.com.example.elibrary.security=DEBUG` sang `logging.level.com.example.elibrary.common.security=DEBUG`.

### 2.3. Đợt 2 — Module `user/` & `auth/` (17 file `main` + 2 file `test`)
- **Module `user/` (11 files):**
  - `[DELETE]` `.../elibrary/controller/UserController.java` → `[NEW]` `.../elibrary/user/controller/UserController.java`
  - `[DELETE]` `.../elibrary/controller/AdminController.java` → `[NEW]` `.../elibrary/user/controller/AdminController.java`
  - `[DELETE]` `.../elibrary/service/UserService.java` → `[NEW]` `.../elibrary/user/service/UserService.java`
  - `[DELETE]` `.../elibrary/repository/UserRepository.java` → `[NEW]` `.../elibrary/user/repository/UserRepository.java`
  - `[DELETE]` `.../elibrary/model/User.java` → `[NEW]` `.../elibrary/user/model/User.java`
  - `[DELETE]` `.../elibrary/model/enums/Role.java` → `[NEW]` `.../elibrary/user/model/Role.java`
  - `[DELETE]` `.../elibrary/model/enums/UserStatus.java` → `[NEW]` `.../elibrary/user/model/UserStatus.java`
  - `[DELETE]` `.../elibrary/dto/UserDto.java` → `[NEW]` `.../elibrary/user/dto/UserDto.java`
  - `[DELETE]` `.../elibrary/dto/UserProfileUpdateRequest.java` → `[NEW]` `.../elibrary/user/dto/UserProfileUpdateRequest.java`
  - `[DELETE]` `.../elibrary/dto/AdminUserUpdateRequest.java` → `[NEW]` `.../elibrary/user/dto/AdminUserUpdateRequest.java`
  - `[DELETE]` `.../elibrary/mapper/UserMapper.java` → `[NEW]` `.../elibrary/user/mapper/UserMapper.java`
- **Module `auth/` (6 files):**
  - `[DELETE]` `.../elibrary/controller/AuthController.java` → `[NEW]` `.../elibrary/auth/controller/AuthController.java`
  - `[DELETE]` `.../elibrary/service/AuthService.java` → `[NEW]` `.../elibrary/auth/service/AuthService.java`
  - `[DELETE]` `.../elibrary/dto/LoginRequest.java` → `[NEW]` `.../elibrary/auth/dto/LoginRequest.java`
  - `[DELETE]` `.../elibrary/dto/RegisterRequest.java` → `[NEW]` `.../elibrary/auth/dto/RegisterRequest.java`
  - `[DELETE]` `.../elibrary/dto/AuthResponse.java` → `[NEW]` `.../elibrary/auth/dto/AuthResponse.java`
  - `[DELETE]` `.../elibrary/dto/PasswordChangeRequest.java` → `[NEW]` `.../elibrary/auth/dto/PasswordChangeRequest.java`
- **Unit Tests đi kèm (2 files):**
  - `[DELETE]` `src/test/.../elibrary/service/AuthServiceTest.java` → `[NEW]` `src/test/.../elibrary/auth/service/AuthServiceTest.java`
  - `[DELETE]` `src/test/.../elibrary/security/CustomUserDetailsServiceTest.java` → `[NEW]` `src/test/.../elibrary/common/security/CustomUserDetailsServiceTest.java`

### 2.4. Đợt 3 — Module `category/` & `report/` (13 file `main` + 1 file `test`)
- **Module `category/` (7 files):**
  - `[DELETE]` `.../elibrary/controller/CategoryController.java` → `[NEW]` `.../elibrary/category/controller/CategoryController.java`
  - `[DELETE]` `.../elibrary/service/CategoryService.java` → `[NEW]` `.../elibrary/category/service/CategoryService.java`
  - `[DELETE]` `.../elibrary/repository/CategoryRepository.java` → `[NEW]` `.../elibrary/category/repository/CategoryRepository.java` *(Cập nhật đường dẫn FQCN của `CategoryDocumentCountDto` trong chuỗi `@Query`)*
  - `[DELETE]` `.../elibrary/model/Category.java` → `[NEW]` `.../elibrary/category/model/Category.java`
  - `[DELETE]` `.../elibrary/dto/CategoryDto.java` → `[NEW]` `.../elibrary/category/dto/CategoryDto.java`
  - `[DELETE]` `.../elibrary/dto/CategoryCreateUpdateRequest.java` → `[NEW]` `.../elibrary/category/dto/CategoryCreateUpdateRequest.java`
  - `[DELETE]` `.../elibrary/mapper/CategoryMapper.java` → `[NEW]` `.../elibrary/category/mapper/CategoryMapper.java`
- **Module `report/` (6 files):**
  - `[DELETE]` `.../elibrary/controller/ReportController.java` → `[NEW]` `.../elibrary/report/controller/ReportController.java`
  - `[DELETE]` `.../elibrary/service/ReportService.java` → `[NEW]` `.../elibrary/report/service/ReportService.java`
  - `[DELETE]` `.../elibrary/repository/ReportRepository.java` → `[NEW]` `.../elibrary/report/repository/ReportRepository.java`
  - `[DELETE]` `.../elibrary/model/Report.java` → `[NEW]` `.../elibrary/report/model/Report.java`
  - `[DELETE]` `.../elibrary/dto/DashboardStatsDto.java` → `[NEW]` `.../elibrary/report/dto/DashboardStatsDto.java`
  - `[DELETE]` `.../elibrary/dto/CategoryDocumentCountDto.java` → `[NEW]` `.../elibrary/report/dto/CategoryDocumentCountDto.java`
- **Unit Test đi kèm (1 file):**
  - `[DELETE]` `src/test/.../elibrary/service/CategoryServiceTest.java` → `[NEW]` `src/test/.../elibrary/category/service/CategoryServiceTest.java`

### 2.5. Đợt 4 — Module `document/` & Dọn thư mục cũ (15 file `main` + 1 file `test`)
- **Module `document/` (15 files):**
  - `[DELETE]` `.../elibrary/controller/DocumentController.java` → `[NEW]` `.../elibrary/document/controller/DocumentController.java`
  - `[DELETE]` `.../elibrary/service/DocumentService.java` → `[NEW]` `.../elibrary/document/service/DocumentService.java`
  - `[DELETE]` `.../elibrary/service/FavoriteService.java` → `[NEW]` `.../elibrary/document/service/FavoriteService.java`
  - `[DELETE]` `.../elibrary/repository/DocumentRepository.java` → `[NEW]` `.../elibrary/document/repository/DocumentRepository.java`
  - `[DELETE]` `.../elibrary/repository/FavoriteDocumentRepository.java` → `[NEW]` `.../elibrary/document/repository/FavoriteDocumentRepository.java`
  - `[DELETE]` `.../elibrary/repository/UserActionRepository.java` → `[NEW]` `.../elibrary/document/repository/UserActionRepository.java`
  - `[DELETE]` `.../elibrary/model/Document.java` → `[NEW]` `.../elibrary/document/model/Document.java`
  - `[DELETE]` `.../elibrary/model/FavoriteDocument.java` → `[NEW]` `.../elibrary/document/model/FavoriteDocument.java`
  - `[DELETE]` `.../elibrary/model/keys/FavoriteDocumentId.java` → `[NEW]` `.../elibrary/document/model/FavoriteDocumentId.java`
  - `[DELETE]` `.../elibrary/model/UserAction.java` → `[NEW]` `.../elibrary/document/model/UserAction.java`
  - `[DELETE]` `.../elibrary/model/enums/ActionType.java` → `[NEW]` `.../elibrary/document/model/ActionType.java`
  - `[DELETE]` `.../elibrary/dto/DocumentDto.java` → `[NEW]` `.../elibrary/document/dto/DocumentDto.java`
  - `[DELETE]` `.../elibrary/dto/DocumentCreateRequest.java` → `[NEW]` `.../elibrary/document/dto/DocumentCreateRequest.java`
  - `[DELETE]` `.../elibrary/dto/DocumentUpdateRequest.java` → `[NEW]` `.../elibrary/document/dto/DocumentUpdateRequest.java`
  - `[DELETE]` `.../elibrary/mapper/DocumentMapper.java` → `[NEW]` `.../elibrary/document/mapper/DocumentMapper.java` *(Bổ sung `import com.example.elibrary.category.mapper.CategoryMapper;`)*
- **Unit Test đi kèm (1 file):**
  - `[DELETE]` `src/test/.../elibrary/service/DocumentServiceTest.java` → `[NEW]` `src/test/.../elibrary/document/service/DocumentServiceTest.java`

### 2.6. Đợt 5 — Tài liệu Kỹ thuật (2 files)
- `[MODIFY]` [01-architecture.md](file:///d:/Du_an/E-Library-main/E-Library-main/docs/01-architecture.md) — Cập nhật Mục `2.1. Kiến trúc Backend` (sơ đồ và bảng ánh xạ package sang cấu trúc `Package by Feature`: `common`, `auth`, `user`, `category`, `document`, `report`).
- `[MODIFY]` [04-testing-qa.md](file:///d:/Du_an/E-Library-main/E-Library-main/docs/04-testing-qa.md) — Đồng bộ đường dẫn package mới của 4 class Unit Test tại Bảng `2.1`.

---

## 3. Các bước thực hiện chi tiết (Step-by-Step Changes)

### Đợt 1 — Dựng khung hạ tầng `common/`
1. Tạo cây thư mục `common/{config,constants,dto,exception,security,storage}` trong `src/main/java/com/example/elibrary/`.
2. Di chuyển **20 file** thuộc nhóm hạ tầng vào đúng package con của `com.example.elibrary.common.*` và cập nhật khai báo `package` + `import` nội bộ giữa chúng (ví dụ: `SecurityConfig` import `com.example.elibrary.common.security.JwtAuthenticationFilter`; `JwtTokenProvider` import `JwtProperties` cùng package `common.security`; `FileStorageService` import các exception từ `common.exception`).
3. **Cập nhật `import` liên đới ở các file chưa di chuyển** để đảm bảo toàn bộ dự án biên dịch xanh ngay sau Đợt 1:
   - Cập nhật `import com.example.elibrary.common.dto.ApiResponse;`, `common.constants.AppConstants`, `common.storage.FileStorageService` tại 6 Controller hiện hữu.
   - Cập nhật `import com.example.elibrary.common.exception.*;`, `common.security.JwtTokenProvider`, `common.storage.FileStorageService` tại 6 Service hiện hữu.
   - **Lưu ý đặc biệt ở `src/test/java`:** Vì `CustomUserDetailsServiceTest` (vẫn đang ở `elibrary.security` trong Đợt 1) và `DocumentServiceTest` (ở `elibrary.service`) trước đó dùng chung package với `CustomUserDetailsService` và `FileStorageService` nên chưa có dòng `import`, cần bổ sung tường minh `import com.example.elibrary.common.security.CustomUserDetailsService;` và `import com.example.elibrary.common.storage.FileStorageService;` (cùng `common.exception.*`, `common.security.JwtTokenProvider`) vào 4 file Test.
4. Sửa dòng 46 của `library-backend/src/main/resources/application.properties`:
   ```properties
   logging.level.com.example.elibrary.common.security=DEBUG
   ```
5. Xóa các thư mục cũ đã trống hoàn toàn sau Đợt 1 (`config/`, `constants/`, `exception/`, `src/main/.../security/`).
6. **Chốt kiểm tra Đợt 1:** Chạy `.\mvnw.cmd test-compile` (và `.\mvnw.cmd test`) tại `library-backend/` — yêu cầu `BUILD SUCCESS` trước khi sang Đợt 2.

---

### Đợt 2 — Di chuyển Module `user/` & `auth/`
1. Tạo cây thư mục `user/{controller,service,repository,model,dto,mapper}` và `auth/{controller,service,dto}` trong `src/main/java/com/example/elibrary/`.
2. Di chuyển **11 file** của `user/` (gồm cả `Role`, `UserStatus` vào `user.model` và `UserController`, `AdminController` vào `user.controller`) cùng **6 file** của `auth/`.
3. Cập nhật `import` tại các class bên ngoài có tham chiếu tới `User`, `Role`, `UserStatus`, `UserRepository`, `UserService`, `AuthService`:
   - Trong `common/`: `DataInitializer` và `CustomUserDetailsService`.
   - Trong các file chưa dời: `FavoriteDocument`, `UserAction`, `DocumentService`, `FavoriteService`, `ReportService`, và `DocumentServiceTest`.
4. Di chuyển **2 file Unit Test** sang package mới:
   - `AuthServiceTest.java` → `src/test/java/com/example/elibrary/auth/service/AuthServiceTest.java` (`package com.example.elibrary.auth.service;`).
   - `CustomUserDetailsServiceTest.java` → `src/test/java/com/example/elibrary/common/security/CustomUserDetailsServiceTest.java` (`package com.example.elibrary.common.security;`, xóa thư mục trống `src/test/.../elibrary/security/`).
5. **Chốt kiểm tra Đợt 2:** Chạy `.\mvnw.cmd test-compile` và `.\mvnw.cmd test` — đảm bảo `BUILD SUCCESS` (26/26 tests pass) rồi mới sang Đợt 3.

---

### Đợt 3 — Di chuyển Module `category/` & `report/`
1. Tạo cây thư mục `category/{controller,service,repository,model,dto,mapper}` và `report/{controller,service,repository,model,dto}`.
2. Di chuyển **7 file** của `category/` và **6 file** của `report/` (bao gồm cả thực thể dự phòng `Report` và `ReportRepository`).
3. > [!WARNING]
   > **Xử lý chuỗi hardcode JPQL Constructor Expression trong `CategoryRepository.java`:**  
   > Tại `category/repository/CategoryRepository.java`, bắt buộc cập nhật đường dẫn đầy đủ (FQCN) của `CategoryDocumentCountDto` bên trong annotation `@Query`:
   > ```java
   > @Query("SELECT new com.example.elibrary.report.dto.CategoryDocumentCountDto(c.categoryName, COUNT(d.id)) " +
   >         "FROM Category c LEFT JOIN c.documents d " +
   >         "WHERE (:startDate IS NULL OR d.createdAt >= :startDate) " +
   >         "AND (:endDate IS NULL OR d.createdAt <= :endDate) " +
   >         "GROUP BY c.categoryName " +
   >         "ORDER BY COUNT(d.id) DESC")
   > ```
4. Cập nhật `import` tại các file tài liệu chưa dời (`Document`, `DocumentDto`, `DocumentController`, `DocumentService`, `DocumentServiceTest`) và **bổ sung tường minh `import com.example.elibrary.category.mapper.CategoryMapper;`** vào `DocumentMapper.java` (do trước đây 2 mapper nằm chung thư mục `mapper/` nên không có `import`).
5. Di chuyển `CategoryServiceTest.java` sang `src/test/java/com/example/elibrary/category/service/CategoryServiceTest.java`.
6. **Chốt kiểm tra Đợt 3:** Chạy `.\mvnw.cmd test-compile` và `.\mvnw.cmd test` — đảm bảo `BUILD SUCCESS` trước khi sang Đợt 4.

---

### Đợt 4 — Di chuyển Module `document/` & Dọn sạch thư mục cũ
1. Tạo cây thư mục `document/{controller,service,repository,model,dto,mapper}`.
2. Di chuyển **15 file** còn lại vào `document/`:
   - `DocumentController` → `document.controller`
   - `DocumentService`, `FavoriteService` → `document.service`
   - `DocumentRepository`, `FavoriteDocumentRepository`, `UserActionRepository` → `document.repository`
   - `Document`, `FavoriteDocument`, `FavoriteDocumentId`, `UserAction`, `ActionType` → `document.model`
   - `DocumentDto`, `DocumentCreateRequest`, `DocumentUpdateRequest` → `document.dto`
   - `DocumentMapper` → `document.mapper` (kiểm tra lại `import com.example.elibrary.category.mapper.CategoryMapper;`)
3. Cập nhật `import` chéo từ các module đã dời trước đó trỏ sang `document.*`:
   - `UserController` (`import com.example.elibrary.document.dto.DocumentDto;`, `import com.example.elibrary.document.service.FavoriteService;`)
   - `Category` (`import com.example.elibrary.document.model.Document;`)
   - `CategoryService` & `CategoryServiceTest` (`import com.example.elibrary.document.repository.DocumentRepository;`)
   - `ReportService` (`import com.example.elibrary.document.repository.DocumentRepository;`)
4. Di chuyển `DocumentServiceTest.java` sang `src/test/java/com/example/elibrary/document/service/DocumentServiceTest.java`.
5. Xóa toàn bộ các thư mục tầng cũ đã rỗng hoàn toàn (`controller/`, `dto/`, `mapper/`, `model/`, `repository/`, `service/` trong `src/main` và `service/` trong `src/test`), đồng thời quét lại bằng lệnh tìm kiếm để chắc chắn **không còn chuỗi `com.example.elibrary.(config|constants|controller|dto|exception|mapper|model|repository|security|service)` cũ** sót lại trong bất kỳ file `.java` hay `.properties` nào.
6. **Chốt kiểm tra Đợt 4:** Chạy `.\mvnw.cmd test-compile` và `.\mvnw.cmd test`.

---

### Đợt 5 — Kiểm chứng Toàn diện & Cập nhật Tài liệu Kiến trúc
1. Chạy đầy đủ bộ Unit Test JUnit 5 + Mockito (`26/26` test cases).
2. Khởi động thực tế ứng dụng Spring Boot (`library-backend`) kết nối MySQL để xác nhận:
   - Hibernate / Spring Data JPA khởi tạo thành công toàn bộ 6 `@Entity`, 6 `@Repository` và **biên dịch chuẩn xác câu lệnh JPQL `SELECT new com.example.elibrary.report.dto.CategoryDocumentCountDto(...)`** trong `CategoryRepository` (không nổ `QuerySyntaxException` / `TypeNotFoundException`).
   - Spring Security & OpenAPI nạp đầy đủ 28 endpoints (`/api/v3/api-docs` trả `200 OK`, `/api/documents`, `/api/categories` phản hồi chuẩn `ApiResponse<T>`).
3. Cập nhật tài liệu [docs/01-architecture.md](file:///d:/Du_an/E-Library-main/E-Library-main/docs/01-architecture.md) (cây thư mục và bảng phân rã module Backend theo `Package by Feature`) và [docs/04-testing-qa.md](file:///d:/Du_an/E-Library-main/E-Library-main/docs/04-testing-qa.md) (đường dẫn mới của 4 file test).
4. Chạy `.\mvnw.cmd clean` để dọn sạch thư mục `target/` theo đúng guardrail tại `AGENTS.md`.

---

## 4. Tiêu chí nghiệm thu (Verification)

### 4.1. Kiểm tra Tự động qua từng Đợt (Build & Unit Test Gates)
Thực thi tại thư mục `library-backend/`:
```powershell
# Chạy bắt buộc sau Đợt 1, Đợt 2, Đợt 3, Đợt 4:
.\mvnw.cmd test-compile

# Chạy nghiệm thu toàn bộ Unit Tests ở cuối mỗi đợt và Đợt 5:
.\mvnw.cmd test
```
- **Kết quả bắt buộc:** `Tests run: 26, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).

### 4.2. Quét Tĩnh Rò rỉ Package Cũ
```powershell
# Không còn bất kỳ tham chiếu nào tới 10 package tầng cũ trong code & cấu hình:
Select-String -Path "library-backend/src/**/*.java", "library-backend/src/main/resources/*.properties" `
  -Pattern "com\.example\.elibrary\.(config|constants|controller|dto|exception|mapper|model|repository|security|service)\b"
```
- **Kết quả bắt buộc:** `0` dòng khớp.

### 4.3. Kiểm chứng Khởi động Runtime (Hibernate JPQL & REST Endpoints)
1. Khởi chạy Backend và kiểm tra log khởi động Spring Boot hoàn tất (`Started LibrarysystemApplication`), **0 lỗi Hibernate / BeanCreationException**.
2. Kiểm tra nhanh các endpoint đại diện:
   - `GET http://localhost:8080/api/v3/api-docs` → `200 OK` (xác nhận Springdoc quét đủ 6 Controller ở các feature packages).
   - `GET http://localhost:8080/api/categories` & `GET http://localhost:8080/api/documents` → `200 OK`.
   - Đăng nhập Admin và gọi `GET http://localhost:8080/api/reports/documents-by-category` → `200 OK` (xác nhận trực tiếp truy vấn JPQL `CategoryDocumentCountDto` chạy thực tế thành công).
3. Chạy `.\mvnw.cmd clean` sau khi hoàn tất kiểm thử để không để lại file biên dịch rác trong `target/`.
