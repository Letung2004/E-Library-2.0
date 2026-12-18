---
description: Quy tắc kiến trúc và tiêu chuẩn tái cấu trúc dự án E-Library (Giai đoạn 1 - Core System)
---

# PROJECT CONTEXT
E-Library là hệ thống quản lý và chia sẻ tài liệu số trực tuyến.
Giai đoạn hiện tại (Phase 1) tập trung 100% vào việc tái cấu trúc Backend Spring Boot và xây dựng lại Frontend Web (Next.js) cho các nghiệp vụ cốt lõi. **Chưa tích hợp các thư viện AI/LLM trong giai đoạn này**, nhưng thiết kế kiến trúc phải đủ sạch để dễ dàng cắm Spring AI ở Phase 2.

# TECH STACK & STRUCTURE
1. **Backend (`/library-backend`):**
   - Java 17+, Spring Boot 3.x, Spring Security (JWT), Spring Data JPA, PostgreSQL (hoặc MySQL).
   - Kiến trúc phân lớp nghiêm ngặt: `Controller` -> `Service` -> `Repository`.
   - Mọi request/response đều đi qua `DTO` và bọc trong `ApiResponse<T>`.
   - Sử dụng `GlobalExceptionHandler` để chuẩn hóa toàn bộ thông báo lỗi.

2. **Frontend (`/library-frontend-web`):**
   - Next.js (App Router), TypeScript (Strict mode), Tailwind CSS, Shadcn/UI.
   - Tách riêng tầng gọi API theo từng domain (`auth.service.ts`, `document.service.ts`, `category.service.ts`, `admin.service.ts`).

# STRICT GUARDRAILS (BẮT BUỘC TUÂN THỦ)
- **Quản lý file & Git:** Tuyệt đối không tạo/sửa file trong `target/`, `node_modules/`, `logs/`. Không lưu file upload của người dùng trực tiếp vào thư mục mã nguồn.
- **Bảo mật:** Không hardcode JWT secret, mật khẩu DB hoặc Cloud Storage credentials. Bắt buộc dùng biến môi trường (`.env`).
- **Chất lượng code:** Mọi endpoint mới hoặc sửa đổi ở Backend phải có `@Valid` validation và có Unit Test tương ứng trong `src/test/java`.
- **Quy trình làm việc:** Luôn trình bày kế hoạch (Plan) các file sẽ tạo/sửa và chờ xác nhận trước khi thay đổi cấu trúc bảng Database hoặc `SecurityConfig`.

# IMPLEMENTATION PLAN & ARTIFACT RULES
- **Vị trí lưu trữ bắt buộc:** Mọi bản kế hoạch triển khai (Implementation Plan) được tạo ra từ lệnh `/plan` hoặc chế độ lập kế hoạch BẮT BUỘC phải được lưu trực tiếp thành file Markdown trong thư mục `docs/plans/` của dự án (tự động tạo thư mục `docs/plans/` nếu chưa tồn tại).
- **Quy tắc đặt tên file:** Đặt tên theo định dạng `YYYY-MM-DD-<ten-tinh-nang-ngan-gon>.md` (ví dụ: `2026-12-16-clean-backend-and-prd.md`). Không ghi đè lên các file kế hoạch của những phiên trước.
- **Cấu trúc nội dung file kế hoạch:** Mỗi file kế hoạch phải có đủ 4 phần:
  1. **Mục tiêu (Goal):** Tóm tắt ngắn gọn kết quả cần đạt của phiên làm việc.
  2. **Danh sách file thay đổi (Target Files):** Liệt kê rõ file nào tạo mới (`[NEW]`), file nào chỉnh sửa (`[MODIFY]`), file nào xóa (`[DELETE]`).
  3. **Các bước thực hiện chi tiết (Step-by-Step Changes):** Mô tả cụ thể logic thay đổi ở từng tầng (`Controller`, `Service`, `Repository`, hoặc UI).
  4. **Tiêu chí nghiệm thu (Verification):** Cách chạy test hoặc kiểm tra để xác nhận hoàn thành.
- **Dừng chờ duyệt:** Sau khi tạo xong file trong `docs/plans/`, thông báo đường dẫn file cho người dùng và DỪNG LẠI chờ xác nhận (`Approve`) trước khi sửa bất kỳ file mã nguồn nào.
