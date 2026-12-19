# 04. Chiến lược Kiểm thử & Đảm bảo Chất lượng (QA) — E-Library 2.0

> **Phạm vi QA:** `46` Backend Unit Tests (8 Suites — JUnit 5 + Mockito) · Static Typecheck / Lint / Production Build (Next.js 15) · Luồng E2E  
> **Điều hướng tài liệu:** [Trang chủ README](../README.md) · [01. Kiến trúc](./01-architecture.md) · [02. Cơ sở dữ liệu & ERD](./02-database-erd.md) · [03. API Reference](./03-api-reference.md) · **04. Kiểm thử & QA** · [05. Cài đặt & Triển khai](./05-deployment.md) · [06. Nhật ký & Lộ trình](./06-changelog-and-roadmap.md)

---

## 1. Tổng quan Chiến lược Kiểm thử Đa tầng

Dự án áp dụng quy trình kiểm soát chất lượng 3 lớp trước khi nghiệm thu bất kỳ thay đổi nào trên cả Backend và Frontend:

```mermaid
flowchart TD
    L1["Tầng 1: Backend Unit Testing — JUnit 5 + Mockito (8 Suites / 46 Tests)"]
    L2["Tầng 2: Frontend Static Gate — TypeScript Strict (tsc) + ESLint 9 + Next.js Build"]
    L3["Tầng 3: Full-Stack E2E — Kiểm thử thực tế 6/6 luồng nghiệp vụ trên Trình duyệt"]

    L1 --> L2 --> L3
```

---

## 2. Kiểm thử Đơn vị Backend (`library-backend` — JUnit 5 + Mockito)

Bộ Unit Test nằm tại `library-backend/src/test/java/com/example/elibrary/` sử dụng `@ExtendWith(MockitoExtension.class)` để cô lập hoàn toàn tầng nghiệp vụ và bảo mật khỏi MySQL hay hệ thống tệp vật lý, giúp chạy nhanh và tái lập 100%.

### 2.1. Thống kê Độ phủ Kịch bản (8 Test Classes — 46 Test Cases)

| Test Class | Số lượng `@Test` | Các Kịch bản Nghiệp vụ & Biên Được Kiểm chứng |
| :--- | :-: | :--- |
| **`AuthServiceTest`**<br/>`auth/service/AuthServiceTest.java` | **10** | 1. Đăng nhập thành công bằng `username` trả đủ `AuthResponse`.<br/>2. Đăng nhập thành công bằng `email` qua `findByUsernameOrEmail`.<br/>3. Sai mật khẩu ném `BadCredentialsException` (`401`).<br/>4. Tài khoản `BLOCKED` (kể cả khi bọc trong `InternalAuthenticationServiceException`) ném `LockedException` (`403`).<br/>5. Tài khoản `INACTIVE` ném `DisabledException` (`403`).<br/>6. Đăng ký hợp lệ lưu đầy đủ `fullName`, mã hóa BCrypt, gán `DOC_GIA` + `ACTIVE` và map đúng sang `UserDto`.<br/>7. Đăng ký trùng `username` ném `ResourceConflictException` (`409`).<br/>8. Đăng ký trùng `email` ném `ResourceConflictException` (`409`).<br/>9. Đổi mật khẩu thành công khi mật khẩu cũ khớp.<br/>10. Đổi mật khẩu thất bại khi sai mật khẩu cũ (`BadRequestException`). |
| **`DocumentServiceTest`**<br/>`document/service/DocumentServiceTest.java` | **9** | 1. Tạo tài liệu hợp lệ lưu cả tệp PDF và ảnh bìa, gắn đúng danh mục.<br/>2. Tạo tài liệu với `categoryId` không tồn tại ném `ResourceNotFoundException` **trước** khi ghi file (ngăn sinh tệp rác trên đĩa).<br/>3. Tạo tài liệu với tệp rỗng ném `BadRequestException`.<br/>4. Xóa tài liệu có ảnh bìa: xóa bản ghi yêu thích, xóa DB và gọi `deleteFile` cho cả `filePath` lẫn `coverImage`.<br/>5. Xóa tài liệu không có ảnh bìa: chỉ xóa tệp tài liệu gốc.<br/>6. Cập nhật metadata và tập danh mục của tài liệu.<br/>7. `getDashboardStats()` trả đúng thứ tự `(totalUsers, totalDocuments, totalCategories)`.<br/>8. `DocumentMapper` sinh URL `/api/documents/download/...` chuẩn, không bị lặp `/api/api/`.<br/>9. `findAllDtos` & `findDtoById` bảo toàn đầy đủ tập `categories` và `favoriteCount` trên quan hệ hai chiều `Document` ↔ `Category` (`@EqualsAndHashCode` an toàn). |
| **`CategoryServiceTest`**<br/>`category/service/CategoryServiceTest.java` | **3** | 1. Tạo danh mục mới thành công khi tên chưa tồn tại.<br/>2. Chặn xóa danh mục đang chứa tài liệu bằng `ResourceConflictException` (`409`) và không gọi `delete()`.<br/>3. Cho phép xóa danh mục trống không gắn với tài liệu nào. |
| **`CustomUserDetailsServiceTest`**<br/>`common/security/CustomUserDetailsServiceTest.java` | **4** | 1. Tải thành công `UserDetails` với quyền `ROLE_DOC_GIA` cho tài khoản `ACTIVE` qua `username` hoặc `email`.<br/>2. Từ chối tài khoản `BLOCKED` bằng `LockedException`.<br/>3. Từ chối tài khoản `INACTIVE` bằng `DisabledException`.<br/>4. Không tìm thấy người dùng ném `UsernameNotFoundException`. |
| **`TextChunkerServiceTest`**<br/>`ai/service/TextChunkerServiceTest.java` | **4** | 1. Trang ngắn hơn `chunkSize` giữ nguyên 1 chunk với đúng metadata.<br/>2. Văn bản tiếng Việt dài chia sliding window có overlap, không cắt ngang từ.<br/>3. Bỏ qua trang trống và bảo toàn chính xác `pageNumber`.<br/>4. Tự động điều chỉnh an toàn khi `overlap >= chunkSize`. |
| **`VectorStoreServiceTest`**<br/>`ai/service/VectorStoreServiceTest.java` | **5** | 1. `cosineSimilarity` tính chuẩn vector cùng hướng (`1.0`), trực giao (`0.0`), ngược hướng (`-1.0`).<br/>2. Xử lý an toàn biên (`null`, rỗng, lệch chiều, vector `0`).<br/>3. Ghi nguyên tử `doc-{id}.json` (không sót `.tmp`) và nạp lại trên `@TempDir`.<br/>4. `searchTopK` xếp hạng giảm dần, giới hạn `topK` và lọc theo `minScore`.<br/>5. `deleteIndex` xóa đồng thời RAM cache và file JSON. |
| **`GeminiClientServiceTest`**<br/>`ai/service/GeminiClientServiceTest.java` | **5** | 1. Thiếu `GEMINI_API_KEY` ném ngay `AiServiceException` (`503`) trước khi gọi HTTP.<br/>2. `embedQuery` gửi key qua header `x-goog-api-key` với `RETRIEVAL_QUERY`.<br/>3. `embedDocumentsBatch` chia lô `:batchEmbedContents` với `RETRIEVAL_DOCUMENT`.<br/>4. `generateAnswer` gửi `temperature: 0.2`, bỏ qua phần `thought` nội bộ.<br/>5. Ánh xạ lỗi HTTP: `401`/`429` → `503`, `500` → `502`. |
| **`RagChatServiceTest`**<br/>`ai/service/RagChatServiceTest.java` | **6** | 1. `ingestDocument` thiếu `GEMINI_API_KEY` ném `503` trước khi đọc file.<br/>2. Tệp không phải PDF ném `BadRequestException` (`400`).<br/>3. `ingestDocument` trích xuất PDF, batch embedding và lưu Vector Store thành công.<br/>4. `chatWithDocument` trên tài liệu chưa ingest ném `ResourceConflictException` (`409`).<br/>5. Không có chunk vượt `minScore` trả lời an toàn không gọi LLM.<br/>6. Happy path gắn `[Trang X]` vào prompt và trả về `answer` + `citations` cắt gọn ~240 ký tự. |
| **Tổng cộng** | **46** | **100% PASS (`0 Failures`, `0 Errors`)** |

### 2.2. Lệnh Chạy Kiểm thử Backend

Di chuyển vào thư mục `library-backend/` và chạy Maven Wrapper đi kèm sẵn trong dự án:

**Trên Windows (PowerShell / CMD):**
```powershell
cd library-backend

# Chạy toàn bộ 26 Unit Tests
.\mvnw.cmd test

# Chạy riêng một Test Class cụ thể
.\mvnw.cmd test -Dtest=DocumentServiceTest

# Dọn sạch thư mục biên dịch target/ sau khi kiểm thử (tuân thủ guardrail AGENTS.md)
.\mvnw.cmd clean
```

**Trên Linux / macOS / WSL 2:**
```bash
cd library-backend
./mvnw test
./mvnw clean
```

---

## 3. Kiểm tra Tĩnh & Cổng Chất lượng Frontend (`library-frontend-web`)

Ứng dụng Next.js 15 được cấu hình `strict: true` trong `tsconfig.json` nhằm phát hiện sớm mọi sai lệch kiểu dữ liệu giữa Frontend và DTO của Backend ngay tại thời điểm biên dịch.

### Lệnh Chạy Kiểm tra Chất lượng Frontend

```powershell
cd library-frontend-web

# 1. Kiểm tra kiểu tĩnh TypeScript Strict Mode (Yêu cầu: 0 lỗi)
npx tsc --noEmit

# 2. Kiểm tra quy tắc mã nguồn với ESLint 9 + eslint-config-next (Yêu cầu: 0 lỗi)
npm run lint

# 3. Kiểm tra biên dịch Production Build (App Router, Route Handlers, SSR/Client Boundaries)
npm run build
```

---

## 4. Kịch bản Kiểm thử Tích hợp End-to-End (6/6 Luồng Nghiệp vụ Chính)

Khi cả MySQL (`:3306`), `library-backend` (`:8080/api`) và `library-frontend-web` (`:3000`) cùng hoạt động, hệ thống được nghiệm thu qua **6 luồng End-to-End cốt lõi** trên trình duyệt thực tế (Microsoft Edge / Chrome):

| Luồng | Tên Kịch bản E2E | Các Bước Kiểm tra Thực tế | Tiêu chí Nghiệm thu & Kết quả |
| :-: | :--- | :--- | :--- |
| **1** | **Xác thực & Kiểm soát Phiên / Phân quyền** | - Đăng ký tài khoản mới có `fullName` tại `/register`.<br/>- Đăng nhập bằng `username` hoặc `email` tại `/login` (Admin: `admin`/`admin123`, Reader: `reader`/`reader123`).<br/>- Dùng tài khoản `DOC_GIA` truy cập `/admin`; dùng Admin chuyển một user sang `BLOCKED` tại `/admin/users`. | - Đăng nhập thành công, hiển thị đúng tên trên `Navbar`.<br/>- `AdminGuard` chặn `DOC_GIA` truy cập `/admin/*`.<br/>- Tài khoản bị `BLOCKED` không thể đăng nhập (`403`) và phiên cũ bị tự động đăng xuất về `/login?reason=restricted` (**PASS**). |
| **2** | **Quản trị Danh mục & Ràng buộc `409`** | - Tại `/admin/categories`, tạo danh mục mới, sửa mô tả.<br/>- Thử xóa danh mục đang có tài liệu gắn kèm; sau đó thử xóa một danh mục trống. | - Tạo (`201`) và cập nhật (`200`) hiển thị ngay trên bảng.<br/>- Xóa danh mục đang chứa tài liệu bị chặn với thông báo rõ ràng từ lỗi `409 Conflict`; danh mục trống xóa thành công (**PASS**). |
| **3** | **Quản trị Tài liệu & Upload Multipart** | - Tại `/admin/documents`, mở modal Thêm tài liệu: nhập metadata, chọn >= 1 danh mục, đính kèm tệp PDF và ảnh bìa PNG/JPG.<br/>- Chỉnh sửa metadata tài liệu vừa tạo; kiểm tra chức năng xóa tài liệu. | - Upload multipart (`docInfo` + `file` + `coverImage`) trả `201 Created`, sinh tệp `UUID_*` trong `uploads/`.<br/>- Khi xóa tài liệu, bản ghi DB và cả 2 tệp vật lý trong `uploads/` được dọn sạch (**PASS**). |
| **4** | **Trang chủ Khám phá, Tìm kiếm & Lọc Danh mục** | - Truy cập `/`, kiểm tra hiển thị lưới thẻ `DocumentCard` (ảnh bìa qua proxy, tiêu đề, tác giả, badge danh mục, lượt tim).<br/>- Nhập từ khóa vào ô tìm kiếm và bấm chọn từng chip danh mục để lọc. | - Thẻ tài liệu hiển thị đầy đủ mảng `categories` (không bị rỗng `[]`).<br/>- Tìm kiếm theo tiêu đề, lọc theo danh mục và chuyển trang `Pagination` phản hồi chính xác (**PASS**). |
| **5** | **Xem Trực tiếp PDF (Same-Origin Proxy) & Yêu thích** | - Mở `/documents/[id]`, kiểm tra khung `DocumentViewer` nhúng PDF qua `/api/documents/view/{fileName}` và nút **Tải về**.<br/>- Bấm nút **Yêu thích**, mở trang `/favorites` kiểm tra danh sách rồi bấm bỏ yêu thích. | - PDF hiển thị mượt trực tiếp trong `<iframe>` (`200 OK` / `206 Partial Content`), **0 lỗi `X-Frame-Options` hay CORS**.<br/>- `favoriteCount` và trang `/favorites` đồng bộ tức thì (**PASS**). |
| **6** | **Dashboard Thống kê & Xuất Báo cáo CSV** | - Mở `/admin`, kiểm tra 3 thẻ thống kê tổng quan và biểu đồ cột `Recharts` (kèm bộ lọc `startDate`, `endDate`).<br/>- Bấm **Xuất CSV Người dùng** và **Xuất CSV Tài liệu theo danh mục**. | - Số liệu `(totalUsers, totalDocuments, totalCategories)` khớp thực tế.<br/>- Cả 2 tệp `.csv` tải về kèm ký tự UTF-8 BOM (`\uFEFF`), mở trên Excel hiển thị tiếng Việt có dấu chuẩn xác; Console trình duyệt **0 lỗi 404/JS** (**PASS**). |
