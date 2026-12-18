---
description: Quy trình chuẩn khi chạy lệnh /plan — xuất bản kế hoạch triển khai vào thư mục docs/plans/ và chờ duyệt trước khi sửa mã nguồn.
---

# Workflow: `/plan` (Lập Kế Hoạch Triển Khai)

Khi người dùng gọi `/plan` hoặc yêu cầu lập kế hoạch cho một tác vụ/tính năng mới, Agent BẮT BUỘC thực hiện theo các bước sau:

1. **Đọc quy tắc dự án**: Đọc `AGENTS.md` ở thư mục gốc dự án để tuân thủ đầy đủ các guardrails về kiến trúc, bảo mật và chất lượng code.
2. **Khảo sát mã nguồn (Read-Only)**: Chỉ sử dụng các công cụ đọc/tìm kiếm để nắm rõ cấu trúc file, dependency, database schema, security config và các ảnh hưởng liên quan. **Không chỉnh sửa mã nguồn** trong bước này.
3. **Xuất file kế hoạch vào `docs/plans/`**:
   - Tạo thư mục `docs/plans/` ở thư mục gốc dự án nếu chưa tồn tại.
   - Lưu toàn bộ nội dung Implementation Plan thành file Markdown với định dạng tên bắt buộc:
     `docs/plans/YYYY-MM-DD-<ten-tinh-nang-ngan-gon>.md`
   - **Không** ghi đè lên các file kế hoạch của những phiên trước.
4. **Cấu trúc bắt buộc của file kế hoạch**:
   1. **Mục tiêu (Goal):** Tóm tắt ngắn gọn kết quả cần đạt của phiên làm việc.
   2. **Danh sách file thay đổi (Target Files):** Liệt kê rõ từng file `[NEW]`, `[MODIFY]`, `[DELETE]`.
   3. **Các bước thực hiện chi tiết (Step-by-Step Changes):** Mô tả cụ thể thay đổi theo từng tầng (`Controller`, `Service`, `Repository`, `DTO`, `Model`, `Security`, hoặc Frontend UI/Service).
   4. **Tiêu chí nghiệm thu (Verification):** Các lệnh test tự động và checklist kiểm tra thủ công để xác nhận hoàn thành.
5. **Dừng chờ xác nhận (`Approve`)**:
   - Thông báo đường dẫn file kế hoạch vừa tạo trong `docs/plans/` và nêu rõ các câu hỏi mở/rủi ro cần người dùng quyết định (nếu có).
   - **DỪNG LẠI** chờ người dùng xác nhận trước khi thực hiện bất kỳ thao tác thay đổi mã nguồn nào.
