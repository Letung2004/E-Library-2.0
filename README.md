# E-Library 2.0 — Hệ thống Quản lý & Chia sẻ Tài liệu Số Trực tuyến

**E-Library 2.0** là nền tảng thư viện số Full-Stack theo kiến trúc **Monorepo**, kết hợp **Next.js 15 (App Router + TypeScript Strict)** ở tầng giao diện người dùng và **Spring Boot 3.2 (Java 17 + Spring Security JWT + MySQL 8.0)** ở tầng dịch vụ REST API. Dự án được thiết kế theo kiến trúc phân lớp sạch (**Clean Layered Architecture**), đáp ứng trọn vẹn quy trình từ tra cứu, đọc trực tiếp PDF cùng origin, quản lý kho sách yêu thích cho đến quản trị hệ thống và xuất báo cáo thống kê.

---

## Điểm nhấn Kỹ thuật (Engineering Highlights)

- **Kiến trúc Phân lớp Chuẩn hóa & Hợp đồng API Đồng nhất:** Phân tách nghiêm ngặt `Controller → Service → Repository` trên **28 REST Endpoints**; đóng gói nhất quán `ApiResponse<T>`, chuẩn hóa toàn bộ ngoại lệ qua `GlobalExceptionHandler` (`ErrorResponse` / `ValidationErrorResponse`) và tích hợp tài liệu tương tác **Swagger UI (OpenAPI 3.0)**.
- **Bảo mật Stateless JWT & Thu hồi Phiên Tức thì:** Hỗ trợ đăng nhập linh hoạt bằng `username` hoặc `email` (BCrypt strength 12, HS256 JWT); kiểm soát trạng thái tài khoản ở cả thời điểm đăng nhập lẫn trên từng request trong `JwtAuthenticationFilter`, kết hợp cơ chế tự động cưỡng bức đăng xuất ở Frontend khi tài khoản bị chuyển sang `BLOCKED` / `INACTIVE`.
- **Same-Origin PDF & Media Streaming Proxy:** Giải quyết triệt để xung đột bảo mật `X-Frame-Options: DENY` và định dạng MIME ảnh bìa thông qua Next.js Route Handler (`/api/documents/view/[fileName]`) hỗ trợ chuyển tiếp `Range` (`206 Partial Content`) mà không làm suy yếu cấu hình bảo mật Backend.
- **Tối ưu ORM & Bộ nhớ đệm (Zero N+1 / Safe Bidirectional JPA):** Xử lý an toàn quan hệ `@ManyToMany` hai chiều (`Document` ↔ `Category`) bằng `@EqualsAndHashCode(onlyExplicitlyIncluded = true)`, truy vấn `LEFT JOIN FETCH` kết hợp gom nhóm đếm lượt yêu thích và ánh xạ DTO bên trong `@Transactional(readOnly = true)` trước khi lưu vào 5 vùng Spring Cache.
- **Đảm bảo Chất lượng Đa tầng:** **26 Unit Tests** tự động với JUnit 5 + Mockito (`100% PASS`), kiểm tra kiểu tĩnh TypeScript Strict Mode (`0 errors`) và nghiệm thu thực tế **6/6 luồng End-to-End**.

---

## Tính năng Chính

| Phân hệ Độc giả (`Public` & `DOC_GIA`) | Phân hệ Quản trị viên (`QUAN_TRI_VIEN`) |
| :--- | :--- |
| - Khám phá kho tài liệu phân trang, tìm kiếm theo tiêu đề & lọc nhanh theo danh mục.<br/>- Đọc trực tiếp tệp PDF / hình ảnh ngay trên trình duyệt & tải tệp gốc về máy.<br/>- Đăng ký, đăng nhập bằng `username` hoặc `email`.<br/>- Lưu / bỏ lưu danh sách tài liệu yêu thích với phản hồi tức thì (Optimistic UI).<br/>- Cập nhật hồ sơ cá nhân (`fullName`, `email`) và đổi mật khẩu bảo mật. | - Dashboard thống kê thời gian thực (Người dùng, Tài liệu, Danh mục) & biểu đồ cột `Recharts` lọc theo khoảng ngày.<br/>- Xuất báo cáo **CSV chuẩn UTF-8 BOM** (hiển thị tiếng Việt không lỗi font trên Excel).<br/>- Quản lý Tài liệu CRUD: tải lên `multipart/form-data` (tệp tài liệu tới `100MB` + ảnh bìa) và tự động dọn sạch tệp vật lý khi xóa.<br/>- Quản lý Danh mục CRUD kèm ràng buộc chống xóa danh mục đang chứa tài liệu (`409 Conflict`).<br/>- Quản lý Người dùng: phân quyền (`DOC_GIA` / `QUAN_TRI_VIEN`) và khóa/mở khóa tài khoản (`ACTIVE` / `INACTIVE` / `BLOCKED`). |

---

## Công nghệ Sử dụng (Tech Stack)

| Tầng Hệ thống | Công nghệ & Thư viện Chính | Phiên bản Thực tế |
| :--- | :--- | :--- |
| **Backend API** | Java, Spring Boot (Web, Data JPA, Security, Validation, Cache, Actuator) | Java `17` · Spring Boot `3.2.12` |
| **Bảo mật & Tài liệu API** | JJWT (`HS256`), BCrypt (`strength 12`), SpringDoc OpenAPI / Swagger UI | JJWT `0.11.5` · SpringDoc `2.5.0` |
| **Xử lý Tệp & Báo cáo** | OpenCSV (UTF-8 BOM), Apache PDFBox, Commons IO | OpenCSV `5.7.1` · PDFBox `2.0.32` |
| **Frontend Web** | Next.js (App Router), React, TypeScript (`strict: true`) | Next.js `15.3.3` · React `19.0` · TS `5.8.3` |
| **UI / UX & Biểu đồ** | Tailwind CSS, Radix UI / Shadcn UI Pattern, Lucide Icons, Recharts, Sonner | Tailwind `v4` · Recharts `2.15.3` |
| **Cơ sở Dữ liệu & Hạ tầng** | MySQL, HikariCP, Docker & Docker Compose | MySQL `8.0` · Connector/J `8.2.0` |
| **Kiểm thử & QA** | JUnit 5, Mockito, Spring Security Test, ESLint 9, TypeScript Compiler | `26` Unit Tests · `6/6` Luồng E2E |

---

## Kiến trúc Tổng quan

```mermaid
flowchart LR
    Browser["Trình duyệt Người dùng"] --> NextJS["library-frontend-web — Next.js 15 (:3000) & Same-Origin PDF Proxy"]
    NextJS -- "REST JSON / Multipart (Bearer JWT) & Range Stream" --> SpringBoot["library-backend — Spring Boot 3.2.12 (:8080/api)"]
    SpringBoot --> MySQL[("MySQL 8.0 — elibrary_db (:3306)")]
    SpringBoot --> Storage[("Local File Storage — uploads/ (UUID_*)")]
```

---

## Hướng dẫn Chạy Nhanh (Quick Start)

> Yêu cầu: **Docker Desktop (WSL 2)**, **JDK 17+**, và **Node.js 20 LTS+**. Xem hướng dẫn đầy đủ kèm cách xử lý sự cố tại [docs/05-deployment.md](./docs/05-deployment.md).

### 1. Khởi động MySQL 8 bằng Docker Compose
```powershell
cd library-backend
Copy-Item .env.example .env
# Mở .env để đặt DB_PASSWORD, MYSQL_ROOT_PASSWORD và JWT_SECRET (>= 32 ký tự, giữ DB_USERNAME=elibrary)
docker compose up -d mysql
```

### 2. Chạy Backend Spring Boot (`http://localhost:8080/api`)
```powershell
cd library-backend
.\mvnw.cmd spring-boot:run
```
- **Swagger UI:** http://localhost:8080/api/swagger-ui.html
- **Health Check:** http://localhost:8080/api/actuator/health

### 3. Chạy Frontend Web Next.js (`http://localhost:3000`)
```powershell
cd library-frontend-web
Copy-Item .env.example .env.local
npm install
npm run dev
```

### Tài khoản Trải nghiệm Mặc định (`DataInitializer` — Local Dev)

| Vai trò | Username / Email | Mật khẩu | Khu vực Truy cập |
| :--- | :--- | :--- | :--- |
| **Quản trị viên (`QUAN_TRI_VIEN`)** | `admin` / `admin@elibrary.com` | `admin123` | Toàn hệ thống & Quản trị `/admin/*` |
| **Độc giả (`DOC_GIA`)** | `reader` / `reader@elibrary.com` | `reader123` | Trang chủ, Đọc PDF, Yêu thích `/favorites`, Hồ sơ `/profile` |

---

## Mục lục Bộ Tài liệu Kỹ thuật (SDLC Documentation)

Toàn bộ thiết kế kiến trúc, cơ sở dữ liệu, API, kiểm thử và vận hành của dự án được chuẩn hóa chi tiết trong thư mục [`docs/`](./docs/):

| Tài liệu | Nội dung Trọng tâm |
| :--- | :--- |
| **[01. Kiến trúc Hệ thống](./docs/01-architecture.md)** | Cấu trúc Monorepo, kiến trúc phân lớp Backend/Frontend, luồng xác thực JWT (`401`/`403`) & cơ chế Same-Origin Proxy xem PDF/ảnh. |
| **[02. Cơ sở Dữ liệu & ERD](./docs/02-database-erd.md)** | Sơ đồ `erDiagram` 7 bảng vật lý từ JPA Entities, khóa chính tổ hợp `@IdClass`, quan hệ `@ManyToMany` & kỹ thuật `@EqualsAndHashCode` an toàn. |
| **[03. Tài liệu Tham chiếu API](./docs/03-api-reference.md)** | Danh mục đầy đủ **28 Endpoints** theo 6 domain, phân quyền, chuẩn `ApiResponse<T>` / `ErrorResponse` / `ValidationErrorResponse` & Swagger UI. |
| **[04. Chiến lược Kiểm thử & QA](./docs/04-testing-qa.md)** | Chi tiết **26 Unit Tests** (JUnit 5 + Mockito), kiểm tra tĩnh Frontend (`tsc`, `lint`, `build`), kịch bản E2E **6/6 luồng** & lệnh chạy kiểm thử. |
| **[05. Cài đặt & Triển khai](./docs/05-deployment.md)** | Hướng dẫn cài đặt từ đầu (WSL 2, Docker MySQL, `.env`, `.env.local`, Node.js) và **Troubleshooting** (cổng `3306`, `MYSQL_USER=root`, `npm` PATH). |
| **[06. Nhật ký & Lộ trình](./docs/06-changelog-and-roadmap.md)** | Tổng hợp quá trình tái cấu trúc Backend & Frontend (Phase 1) và kiến trúc mở rộng **Spring AI / RAG** (Phase 2). |
| **[Đặc tả Nghiệp vụ (PRD)](./PRD.md)** | Tài liệu đặc tả yêu cầu sản phẩm gốc và phân tích khoảng trống nghiệp vụ (Gap Analysis). |
| **[Quy tắc Dự án (AGENTS)](./AGENTS.md)** | Tiêu chuẩn kiến trúc, quy tắc bảo mật và quy trình kiểm soát thay đổi của kho mã nguồn. |

---

## Cấu trúc Thư mục Dự án

```text
E-Library-main/
├── docs/                        # Bộ tài liệu kỹ thuật SDLC (01 -> 06) & lịch sử kế hoạch (plans/)
├── library-backend/             # REST API Server (Java 17, Spring Boot 3.2.12, JPA, Security JWT)
├── library-frontend-web/        # Ứng dụng Web 2.0 (Next.js 15.3.3 App Router, TypeScript, Tailwind v4)
├── library-frontend/            # Ứng dụng Desktop JavaFX cũ (lưu trữ tham chiếu lịch sử)
├── AGENTS.md                    # Quy tắc kiến trúc & bảo mật của dự án
├── PRD.md                       # Đặc tả yêu cầu nghiệp vụ chuẩn
└── README.md                    # Trang giới thiệu tổng quan dự án
```
