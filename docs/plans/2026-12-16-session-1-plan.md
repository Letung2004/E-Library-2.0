# Kế hoạch Dọn dẹp Mã nguồn & Rút trích Nghiệp vụ (`PRD.md`)

## Mục tiêu (Goal Description)
Tuân thủ các quy tắc kiến trúc và guardrails tại `AGENTS.md`, kế hoạch này chuẩn hóa workspace của dự án E-Library cũ trước khi bước vào giai đoạn tái cấu trúc Core System (Phase 1):
1. **Dọn dẹp mã nguồn & chuẩn hóa Git**: Đổi tên `ibrary-backend` thành `library-backend`, loại bỏ toàn bộ build artifacts (`target/`), file JVM crash log, thư mục `logs/`, các file test tạm, và bổ sung file `.gitignore` chuẩn cho cả **Java Maven** lẫn **Next.js**.
2. **Rút trích đặc tả nghiệp vụ (`PRD.md`)**: Phân tích đầy đủ toàn bộ `model`, `dto`, `controller`, `service` (và `security`/`mapper`/`exception` liên quan) của `library-backend` để xuất ra tài liệu `PRD.md` chi tiết tại thư mục gốc làm nguồn tham chiếu chuẩn cho Phase 1.

> [!NOTE]
> Trong phạm vi tác vụ này, **không** chỉnh sửa cấu trúc bảng Database hay `SecurityConfig.java` (tuân thủ guardrail của `AGENTS.md`). Chỉ xóa `TestController.java` (đã xác nhận không có class nào khác tham chiếu) và ghi nhận toàn bộ lỗ hổng/technical debt hiện hữu vào `PRD.md` để xử lý ở bước tái cấu trúc tiếp theo.

---

## User Review Required & Open Questions

> [!WARNING]
> **1. Cấu trúc thư mục gốc bị lồng nhau (`E-Library-main/E-Library-main/`)**
> Hiện tại workspace đang mở tại `d:\Du_an\E-Library-main`, nhưng mã nguồn dự án nằm lồng thêm 1 cấp bên trong:
> ```text
> d:\Du_an\E-Library-main\                 <-- Workspace Root (chỉ chứa 1 thư mục con)
> └── E-Library-main\                      <-- Project Root thực tế
>     ├── ibrary-backend\                  (chứa AGENTS.md, .gitignore, src/, uploads/, test-auth.html, test_jwt.sql)
>     └── library-frontend\                (JavaFX cũ: chứa target/, logs/, hs_err_pid16380.log, replay_pid16380.log)
> ```
> **Đề xuất mặc định trong kế hoạch**:
> - Đặt `PRD.md` và `.gitignore` chuẩn tại **Project Root thực tế** (`d:\Du_an\E-Library-main\E-Library-main\`) để nằm cùng cấp với `library-backend/` và `library-frontend/` (và tương lai là `library-frontend-web/`).
> - Đồng thời cập nhật/đồng bộ `library-backend/.gitignore` (hoặc xóa bản trùng lặp nếu bạn muốn chỉ dùng 1 file `.gitignore` duy nhất ở gốc).

> [!IMPORTANT]
> **2. Phát hiện quan trọng: Mã nguồn cũ KHÔNG có nghiệp vụ "Báo cáo vi phạm"**
> Qua kiểm tra toàn bộ `model`, `controller`, `service` và `repository` của `ibrary-backend`:
> - Entity `Report` (`reports`: `report_id`, `report_type`, `report_data`, `created_at`) cùng `ReportController` và `ReportService` thực chất là **Báo cáo thống kê & xuất CSV cho Admin** (Dashboard stats, thống kê tài liệu theo danh mục, xuất CSV người dùng & danh mục) — **không phải** tính năng báo cáo vi phạm tài liệu/người dùng.
> - Bảng `reports` và `user_actions` (`UserAction`: `DOWNLOAD`, `VIEW`, `UPLOAD`) đã khai báo JPA Entity/Repository nhưng **chưa có service/controller nào ghi hoặc đọc dữ liệu**.
> - **Đề xuất cho `PRD.md`**:
>   - Mục 3 (Các luồng nghiệp vụ chính) sẽ mô tả **trung thực 100% hiện trạng mã nguồn** cho: (1) Đăng ký/Đăng nhập & Hồ sơ cá nhân, (2) Quản lý tài liệu & Danh mục, (3) Yêu thích tài liệu, (4) Thống kê & Xuất báo cáo Admin (`ReportController` + `DocumentController /stats`), và (5) Quản trị người dùng (`AdminController`).
>   - Thêm một mục riêng ghi rõ **Gap Analysis cho "Báo cáo vi phạm"**: xác nhận chưa tồn tại trong codebase cũ, đồng thời đề xuất khung nghiệp vụ & schema dự kiến cho Phase 1.

> [!CAUTION]
> **3. Thư mục `ibrary-backend/uploads/` đang chứa 2 file upload mẫu**
> Theo guardrail của `AGENTS.md` (*"Không lưu file upload của người dùng trực tiếp vào thư mục mã nguồn"*):
> - Kế hoạch sẽ đưa `uploads/` vào `.gitignore`.
> - Mặc định giữ nguyên 2 file mẫu tại local (chỉ ignore trong `.gitignore`).

---

## Proposed Changes

### Phần 1: Dọn dẹp Mã nguồn & Chuẩn hóa `.gitignore`

#### 1.1. Đổi tên thư mục Backend
- **RENAME**: `E-Library-main/ibrary-backend` → `E-Library-main/library-backend`
- Đã kiểm tra toàn bộ workspace: không có file cấu hình, mã Java, `pom.xml`, `Dockerfile`, hay `docker-compose.yml` nào hardcode chuỗi `ibrary-backend`.

#### 1.2. Xóa các thư mục biên dịch, file log và file test tạm

| Loại | Đường dẫn mục tiêu | Ghi chú |
| :--- | :--- | :--- |
| `[DELETE]` Thư mục biên dịch | `E-Library-main/library-frontend/target/` | Thư mục `target/` duy nhất hiện có |
| `[DELETE]` JVM Crash Log | `E-Library-main/library-frontend/hs_err_pid16380.log` | File log lỗi JVM |
| `[DELETE]` JVM Replay Log | `E-Library-main/library-frontend/replay_pid16380.log` | File log lỗi JVM |
| `[DELETE]` Thư mục Logs | `E-Library-main/library-frontend/logs/` | Chứa `elibrary.log`, `elibrary-error.log` |
| `[DELETE]` File test tạm (Java) | `E-Library-main/library-backend/src/main/java/com/example/elibrary/controller/TestController.java` | Chỉ chứa `/auth/test`, `/auth/test-jwt`; không có tham chiếu ngoài |
| `[DELETE]` File test tạm (HTML) | `E-Library-main/library-backend/test-auth.html` | File test JWT thủ công |
| `[DELETE]` File test tạm (SQL) | `E-Library-main/library-backend/test_jwt.sql` | Script SQL test thủ công |

#### 1.3. Cập nhật `.gitignore` chuẩn cho Java Maven & Next.js
- `[NEW]` `.gitignore` tại Project Root (`E-Library-main/.gitignore`)
- `[MODIFY]` `library-backend/.gitignore` đồng bộ chuẩn Maven + env + logs + uploads

---

### Phần 2: Rút trích Nghiệp vụ & Xuất file `PRD.md`

- `[NEW]` `PRD.md` tại Project Root (`E-Library-main/PRD.md`)

Tài liệu `PRD.md` tổng hợp đầy đủ từ 100% các file trong `library-backend`:
- **Models (6 Entities + 3 Enums + 1 Composite Key)**: `User`, `Category`, `Document`, `FavoriteDocument`, `Report`, `UserAction`; `Role`, `UserStatus`, `ActionType`; `FavoriteDocumentId`.
- **DTOs (15 classes)**: `LoginRequest`, `RegisterRequest`, `AuthResponse`, `UserDto`, `UserProfileUpdateRequest`, `PasswordChangeRequest`, `AdminUserUpdateRequest`, `CategoryDto`, `CategoryCreateUpdateRequest`, `DocumentDto`, `DocumentCreateRequest`, `DocumentUpdateRequest`, `DashboardStatsDto`, `CategoryDocumentCountDto`, `ApiResponse<T>`.
- **Controllers (6 classes sau khi xóa `TestController`)**: `AuthController`, `DocumentController`, `CategoryController`, `UserController`, `AdminController`, `ReportController`.
- **Services (7 classes)**: `AuthService`, `DocumentService`, `CategoryService`, `FavoriteService`, `FileStorageService`, `UserService`, `ReportService`.

Cấu trúc `PRD.md`:
1. Tổng quan hệ thống & Kiến trúc hiện tại.
2. **(a) Sơ đồ các bảng dữ liệu & Quan hệ (Mermaid ERD + Data Dictionary)**.
3. **(b) Danh sách toàn bộ 28 API Endpoint hiện có kèm Request/Response mẫu**.
4. **(c) Các luồng nghiệp vụ chính** (Đăng ký/Đăng nhập, Quản lý tài liệu & Danh mục, Yêu thích, Gap Analysis cho Báo cáo vi phạm, Thống kê & Quản trị Admin).
5. **Phụ lục Technical Debt & Lỗi hiện hữu cần khắc phục ở Phase 1**.

---

## Verification Plan

### Automated Verification
1. Kiểm tra `library-backend` tồn tại, `ibrary-backend` không còn tồn tại, và không còn bất kỳ `target/`, `logs/`, `hs_err_pid16380.log`, `replay_pid16380.log`, `TestController.java`, `test-auth.html`, `test_jwt.sql`.
2. Kiểm tra biên dịch Maven (`mvnw.cmd test-compile` sau đó `mvnw.cmd clean` để giữ sạch `target/`).
3. Đối chiếu 100% số lượng entity, DTO, endpoint trong `PRD.md` với mã nguồn thực tế.

### Manual Verification
- Kiểm tra file `PRD.md` và cấu trúc dự án sau khi dọn dẹp.
