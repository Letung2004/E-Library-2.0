# Kế hoạch Khắc phục Lỗi Kết nối MySQL Docker khi Chạy `spring-boot:run`

## 1. Mục tiêu (Goal)
Khắc phục triệt để lỗi `CommunicationsException` / `Connection refused: getsockopt` khi chạy `.\mvnw.cmd spring-boot:run` trong `library-backend`, đảm bảo container `elibrary-mysql` khởi động khỏe mạnh (`healthy`) trên cổng `3306` và ứng dụng Spring Boot kết nối thành công tới `elibrary_db` mà **không** hardcode mật khẩu vào `application.properties` (tuân thủ guardrail bảo mật của `AGENTS.md`).

---

## 2. Kết quả Kiểm tra Chéo & Nguyên nhân Gốc rễ

### Đối chiếu 3 file (`library-backend/.env`, `docker-compose.yml`, `application.properties`)

| Thuộc tính | `.env` | `docker-compose.yml` | `application.properties` | Trạng thái |
| :--- | :--- | :--- | :--- | :--- |
| **Cổng MySQL** | `3306` (`DB_URL`) | `3306:3306` | `3306` (`${DB_URL:...}`) | Khớp |
| **Tên Database** | `elibrary_db` | `elibrary_db` | `elibrary_db` | Khớp |
| **Cổng Server** | `8080` (`SERVER_PORT`) | `8080:8080` | `8080` (`${SERVER_PORT:8080}`) | Khớp |
| **`DB_USERNAME`** | **`root`** | `MYSQL_USER: ${DB_USERNAME:-elibrary}` | `${DB_USERNAME:root}` | **Xung đột với Docker MySQL 8** |
| **`DB_PASSWORD`** | `your_local_mysql_password_here` | `MYSQL_PASSWORD: ${DB_PASSWORD:-changeme_db_password}` | `${DB_PASSWORD:}` | Giá trị mẫu chưa đổi |

### Log lỗi thực tế đã ghi nhận
1. **Container `elibrary-mysql` bị tắt ngay sau khi tạo (`Exited (1)`):**
   ```text
   [ERROR] [Entrypoint]: MYSQL_USER="root", MYSQL_USER and MYSQL_PASSWORD are for configuring a regular user and cannot be used for the root user
   ```
   Docker Compose tự đọc `library-backend/.env` và truyền `DB_USERNAME=root` vào biến `MYSQL_USER` của image `mysql:8.0`. Entrypoint của MySQL 8 nghiêm cấm đặt `MYSQL_USER=root` (vì tài khoản `root` chỉ được cấu hình qua `MYSQL_ROOT_PASSWORD`), dẫn đến container thoát với mã lỗi `1` và cổng `3306` không mở.
2. **Spring Boot (`.\mvnw.cmd spring-boot:run`) dừng với `exit code: 1`:**
   ```text
   Caused by: com.mysql.cj.jdbc.exceptions.CommunicationsException: Communications link failure
   Caused by: java.net.ConnectException: Connection refused: getsockopt
   ```
   HikariCP không kết nối được tới `localhost:3306` do container `elibrary-mysql` đã chết trước đó.

---

## 3. Danh sách file thay đổi (Target Files)

- `[MODIFY]` `library-backend/.env` — Đổi `DB_USERNAME=elibrary` (user thường cho app & Docker MySQL) và thay mật khẩu local hợp lệ cho `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `JWT_SECRET`. *(File `.env` đã được chặn bởi `.gitignore`, không đẩy lên Git).*
- `[MODIFY]` `library-backend/.env.example` — Đổi mẫu `DB_USERNAME=elibrary` thay cho `root` để các thành viên khác không gặp lại lỗi `MYSQL_USER="root"` khi dùng `docker compose`.
- *(Không sửa `application.properties` và `docker-compose.yml`)* — Giữ nguyên cấu hình biến môi trường `${...}` hiện tại để hạn chế tối đa rủi ro và tuân thủ `AGENTS.md`.

---

## 4. Các bước thực hiện chi tiết (Step-by-Step Changes)

1. **Cập nhật `library-backend/.env`:**
   ```dotenv
   DB_URL=jdbc:mysql://localhost:3306/elibrary_db?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true
   DB_USERNAME=elibrary
   DB_PASSWORD=elibrary_local_pass
   MYSQL_ROOT_PASSWORD=root_local_pass
   ```
   *(Cập nhật luôn `JWT_SECRET` sang chuỗi bí mật local >= 32 ký tự).*
2. **Cập nhật `library-backend/.env.example`:**
   - Đổi dòng `DB_USERNAME=root` thành `DB_USERNAME=elibrary` và ghi chú rõ `MYSQL_USER` không được là `root` khi dùng Docker.
3. **Khởi tạo lại container MySQL sạch:**
   - Chạy `docker compose down -v` tại `library-backend/` (xóa volume cũ khởi tạo dở nếu có), sau đó chạy `docker compose up -d mysql` và kiểm tra trạng thái `healthy`.

---

## 5. Tiêu chí nghiệm thu (Verification)

1. `docker ps --filter "name=elibrary-mysql"` hiển thị trạng thái `Up ... (healthy)` và mở cổng `0.0.0.0:3306->3306/tcp`.
2. Chạy `.\mvnw.cmd spring-boot:run` trong `library-backend`: ứng dụng khởi động thành công trên cổng `8080` (`Started LibrarysystemApplication`), Hibernate tạo/cập nhật bảng vào `elibrary_db` không còn lỗi `CommunicationsException`.
3. Kiểm tra `http://localhost:8080/api/actuator/health` trả về `200 OK` (`{"status":"UP"}`).
