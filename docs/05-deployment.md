# 05. Hướng dẫn Cài đặt, Triển khai & Troubleshooting — E-Library 2.0

> **Môi trường Hỗ trợ:** Windows 10/11 (WSL 2 + Docker Desktop + PowerShell), Linux & macOS  
> **Điều hướng tài liệu:** [Trang chủ README](../README.md) · [01. Kiến trúc](./01-architecture.md) · [02. Cơ sở dữ liệu & ERD](./02-database-erd.md) · [03. API Reference](./03-api-reference.md) · [04. Kiểm thử & QA](./04-testing-qa.md) · **05. Cài đặt & Triển khai** · [06. Nhật ký & Lộ trình](./06-changelog-and-roadmap.md)

---

## 1. Yêu cầu Tiên quyết (Prerequisites)

Trước khi khởi chạy hệ thống từ đầu, hãy đảm bảo máy trạm đã cài đặt các công cụ sau:

| Thành phần | Phiên bản Yêu cầu | Vai trò & Ghi chú Kiểm tra |
| :--- | :--- | :--- |
| **WSL 2 & Docker Desktop** | Docker Engine 24+ / Compose v2 | Chạy container cơ sở dữ liệu `mysql:8.0` (`docker --version`, `docker compose version`) |
| **Java Development Kit (JDK)** | **Java 17** trở lên | Biên dịch và chạy Spring Boot `3.2.12` (`java -version`). *Không bắt buộc cài Maven toàn cục vì dự án đã kèm sẵn `mvnw` / `mvnw.cmd`* |
| **Node.js & npm** | **Node.js 20 LTS** trở lên (tối thiểu `>= 18.18`) | Chạy ứng dụng Next.js `15.3.3` (`node -v`, `npm -v`) |

### Sơ đồ Quy trình Khởi chạy 3 Bước

```mermaid
flowchart LR
    Step1["Bước 1: MySQL 8 Container (docker compose up -d mysql — :3306)"] --> Step2["Bước 2: Spring Boot Backend (mvnw spring-boot:run — :8080/api)"]
    Step2 --> Step3["Bước 3: Next.js Frontend (npm install & npm run dev — :3000)"]
```

---

## 2. Cấu hình Biến Môi trường & Khởi chạy MySQL 8 (Docker)

> [!IMPORTANT]
> **Quy tắc Bảo mật (`AGENTS.md`):** Hệ thống tuyệt đối không hardcode mật khẩu DB hay `JWT_SECRET` trong mã nguồn. Các tệp `.env` và `.env.local` đã được `.gitignore` chặn đẩy lên Git — bạn cần tạo chúng từ tệp mẫu `.env.example`.

### 2.1. Tạo tệp `library-backend/.env`

Sao chép từ tệp mẫu `library-backend/.env.example`:

```powershell
cd library-backend
Copy-Item .env.example .env
```

Mở `library-backend/.env` và cập nhật các giá trị phù hợp cho môi trường local:

```dotenv
# --- Server Configuration ---
SERVER_PORT=8080
SERVER_CONTEXT_PATH=/api

# --- Database Configuration (MySQL 8 — KHÔNG đặt DB_USERNAME=root khi dùng Docker Compose) ---
DB_URL=jdbc:mysql://localhost:3306/elibrary_db?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true
DB_USERNAME=elibrary
DB_PASSWORD=elibrary_local_pass
MYSQL_ROOT_PASSWORD=root_local_pass

# --- JWT Security (BẮT BUỘC >= 32 ký tự / 256 bits cho thuật toán HS256) ---
JWT_SECRET=elibrary-local-dev-strong-jwt-secret-key-min-32-chars-2026
JWT_EXPIRATION=86400000
JWT_REFRESH_EXPIRATION=604800000

# --- CORS Allowed Origins ---
CORS_ALLOWED_ORIGINS=http://localhost:3000,http://localhost:8080

# --- File Upload Storage ---
FILE_UPLOAD_DIR=uploads
FILE_MAX_SIZE=104857600

# --- Initial Seed Accounts (Local Development Only) ---
APP_INIT_ENABLED=true
APP_INIT_ADMIN_PASSWORD=admin123
APP_INIT_READER_PASSWORD=reader123

# --- Swagger UI ---
SWAGGER_ENABLED=true

# --- Phase 2: AI RAG (Google Gemini API) ---
# Tạo API Key miễn phí tại https://aistudio.google.com/apikey (KHÔNG commit key thật lên Git)
GEMINI_API_KEY=your_gemini_api_key_here
GEMINI_BASE_URL=https://generativelanguage.googleapis.com/v1beta
GEMINI_CHAT_MODEL=gemini-flash-lite-latest
GEMINI_EMBEDDING_MODEL=gemini-embedding-001
GEMINI_EMBEDDING_DIMENSIONS=768
GEMINI_CONNECT_TIMEOUT_MS=15000
GEMINI_READ_TIMEOUT_MS=120000
AI_VECTOR_STORE_DIR=vector-store
AI_RAG_CHUNK_SIZE=1000
AI_RAG_CHUNK_OVERLAP=200
AI_RAG_DEFAULT_TOP_K=5
AI_RAG_MIN_SIMILARITY_SCORE=0.25
AI_RAG_EMBED_BATCH_SIZE=50
```

> [!TIP]
> **Kích hoạt tính năng Hỏi đáp AI (RAG):**
> 1. Đăng nhập [Google AI Studio](https://aistudio.google.com/apikey) để tạo `GEMINI_API_KEY` và điền vào `library-backend/.env`.
> 2. Nếu để trống `GEMINI_API_KEY`, toàn bộ hệ thống cốt lõi (Phase 1) vẫn hoạt động bình thường; riêng các API `/api/ai/**` sẽ trả về `503 Service Unavailable` kèm thông báo hướng dẫn cấu hình.
> 3. Thư mục `AI_VECTOR_STORE_DIR` (`vector-store/`) lưu chỉ mục JSON theo từng tài liệu và đã được thêm vào `.gitignore`.

### 2.2. Khởi chạy Container `elibrary-mysql`

Đảm bảo **Docker Desktop** (chạy trên nền WSL 2) đã khởi động hoàn tất, sau đó chạy lệnh tại thư mục `library-backend/`:

```powershell
docker compose up -d mysql
```

Kiểm tra trạng thái container cho đến khi cột `STATUS` hiển thị `(healthy)`:

```powershell
docker ps --filter "name=elibrary-mysql"
```

Kết quả mong đợi:
```text
CONTAINER ID   IMAGE       STATUS                   PORTS                               NAMES
...            mysql:8.0   Up About a minute (healthy)   0.0.0.0:3306->3306/tcp, 33060/tcp   elibrary-mysql
```

---

## 3. Khởi chạy Backend Spring Boot (`library-backend`)

Ứng dụng Backend tự động nạp tệp `library-backend/.env` thông qua cấu hình `spring.config.import=optional:file:.env[.properties]`, tự khởi tạo schema bảng qua Hibernate (`ddl-auto=update`) và tạo sẵn tài khoản mẫu qua `DataInitializer`.

### 3.1. Chạy ở Chế độ Phát triển (Development)

**Trên Windows PowerShell:**
```powershell
cd library-backend
.\mvnw.cmd spring-boot:run
```

**Trên Linux / macOS / WSL 2:**
```bash
cd library-backend
./mvnw spring-boot:run
```

### 3.2. Kiểm tra Kết nối Backend & Tài khoản Mặc định

Sau khi log in dòng `Started LibrarysystemApplication`, kiểm tra nhanh các điểm truy cập:
- **Health Check:** http://localhost:8080/api/actuator/health → trả về `{"status":"UP"}`
- **Swagger UI:** http://localhost:8080/api/swagger-ui.html

**Tài khoản khởi tạo tự động (`APP_INIT_ENABLED=true`):**

| Vai trò | Tên đăng nhập | Email | Mật khẩu Mặc định | Quyền hạn |
| :--- | :--- | :--- | :--- | :--- |
| **Quản trị viên** | `admin` | `admin@elibrary.com` | `admin123` | `QUAN_TRI_VIEN` (Toàn quyền hệ thống & `/admin/*`) |
| **Độc giả** | `reader` | `reader@elibrary.com` | `reader123` | `DOC_GIA` (Đọc, tải, yêu thích, quản lý hồ sơ) |

---

## 4. Khởi chạy Frontend Web Next.js (`library-frontend-web`)

### 4.1. Tạo tệp `library-frontend-web/.env.local`

Mở một cửa sổ terminal thứ hai, di chuyển vào `library-frontend-web/` và tạo tệp `.env.local` từ `.env.example`:

```powershell
cd library-frontend-web
Copy-Item .env.example .env.local
```

Nội dung `library-frontend-web/.env.local`:
```dotenv
# URL gốc của Backend API E-Library (bao gồm context-path /api)
NEXT_PUBLIC_API_URL=http://localhost:8080/api
```

### 4.2. Cài đặt Gói Phụ thuộc & Khởi chạy

```powershell
# Cài đặt dependencies từ package-lock.json
npm install

# Chạy máy chủ phát triển (Development Server tại http://localhost:3000)
npm run dev
```

Mở trình duyệt truy cập: **http://localhost:3000**

*(Nếu muốn chạy bản tối ưu Production trên máy local)*:
```powershell
npm run build
npm run start
```

---

## 5. Chế độ Triển khai Production (`prod` Profile & Docker)

Khi chuyển sang môi trường Production (`SPRING_PROFILES_ACTIVE=prod`), tệp `application-prod.properties` kích hoạt các ràng buộc nghiêm ngặt hơn:
- **Không dùng giá trị fallback mặc định** cho `${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}`, `${JWT_SECRET}` (bắt buộc truyền đầy đủ qua biến môi trường của hệ thống/container).
- Đóng gói và chạy qua `Dockerfile` / `docker-compose.yml` tại `library-backend/`:
  ```powershell
  cd library-backend
  .\mvnw.cmd clean package -DskipTests
  docker compose up -d mysql app
  ```

---

## 6. Troubleshooting — Xử lý Các Lỗi Thường Gặp

### 6.1. Xung đột Cổng `3306` (`Bind for 0.0.0.0:3306 failed: port is already allocated`)

- **Triệu chứng:** Lệnh `docker compose up -d mysql` thất bại báo cổng `3306` đã bị chiếm dụng.
- **Nguyên nhân:** Máy Windows đã cài sẵn dịch vụ MySQL chạy nền (`MySQL80` hoặc XAMPP/WAMP) đang lắng nghe trên cổng `3306`.
- **Cách khắc phục:**
  1. Kiểm tra tiến trình đang giữ cổng `3306`:
     ```powershell
     netstat -ano | findstr :3306
     ```
  2. Dừng dịch vụ MySQL cài sẵn trên Windows (chạy PowerShell với quyền Administrator):
     ```powershell
     Stop-Service -Name MySQL80
     ```
     *(Hoặc nếu muốn dùng trực tiếp MySQL có sẵn trên máy thay vì Docker, tạo database `elibrary_db` và cập nhật `DB_USERNAME`/`DB_PASSWORD` tương ứng trong `library-backend/.env`).*

---

### 6.2. Container `elibrary-mysql` Thoát Ngay (`Exited (1)`) do Đặt `DB_USERNAME=root`

- **Triệu chứng:** `docker ps -a` thấy `elibrary-mysql` ở trạng thái `Exited (1)`, xem `docker logs elibrary-mysql` báo:
  ```text
  [ERROR] [Entrypoint]: MYSQL_USER="root", MYSQL_USER and MYSQL_PASSWORD are for configuring a regular user and cannot be used for the root user
  ```
- **Nguyên nhân:** `docker-compose.yml` ánh xạ `MYSQL_USER: ${DB_USERNAME:-elibrary}`. Image chính thức `mysql:8.0` nghiêm cấm truyền giá trị `root` vào biến `MYSQL_USER`.
- **Cách khắc phục:**
  1. Đặt `DB_USERNAME=elibrary` (user thường, không phải `root`) trong `library-backend/.env`.
  2. Xóa container cùng volume khởi tạo dở rồi tạo lại sạch sẽ:
     ```powershell
     cd library-backend
     docker compose down -v
     docker compose up -d mysql
     ```

---

### 6.3. Lỗi `CommunicationsException: Communications link failure` khi Chạy Backend

- **Triệu chứng:** Chạy `.\mvnw.cmd spring-boot:run` báo `Connection refused: getsockopt` từ HikariCP.
- **Nguyên nhân:** Docker Desktop chưa bật, container `elibrary-mysql` chưa khởi tạo xong lần đầu (mất khoảng 15–25 giây để nạp InnoDB), hoặc thông tin trong `.env` lệch với volume cũ.
- **Cách khắc phục:**
  - Chạy `docker ps --filter "name=elibrary-mysql"` và đợi đến khi trạng thái chuyển từ `(health: starting)` sang **`(healthy)`** rồi mới chạy `.\mvnw.cmd spring-boot:run`.

---

### 6.4. Lỗi Không Nhận Diện Lệnh `npm` / `node` trong PowerShell (`npm is not recognized`)

- **Triệu chứng:** Gõ `npm install` hoặc `npm run dev` gặp lỗi `'npm' is not recognized as the name of a cmdlet` hoặc lỗi chặn chạy script `npm.ps1`.
- **Nguyên nhân:** Phiên terminal/IDE được mở trước khi cài Node.js nên chưa nạp biến môi trường `PATH`, hoặc chính sách `ExecutionPolicy` mặc định của Windows PowerShell chặn `.ps1`.
- **Cách khắc phục:**
  1. Kiểm tra thư mục cài đặt Node.js và nạp bổ sung vào `PATH` của phiên PowerShell hiện tại:
     ```powershell
     $env:Path = "C:\Program Files\nodejs;" + $env:Path
     node -v
     npm -v
     ```
     *(Sau đó khởi động lại IDE / Terminal để Windows cập nhật `PATH` vĩnh viễn).*
  2. Nếu gặp lỗi `npm.ps1 cannot be loaded because running scripts is disabled on this system`, mở khóa cho user hiện tại:
     ```powershell
     Set-ExecutionPolicy -Scope CurrentUser -ExecutionPolicy RemoteSigned
     ```
  3. Nếu máy chưa cài JDK 17 hoặc biến `JAVA_HOME` chưa trỏ đúng khi chạy `.\mvnw.cmd`:
     ```powershell
     java -version
     $env:JAVA_HOME
     ```
     Hãy cài đặt **Eclipse Temurin / Oracle JDK 17** và trỏ `JAVA_HOME` tới thư mục gốc của JDK 17.
