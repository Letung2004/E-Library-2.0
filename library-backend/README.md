# E-Library Management System

## Giới thiệu

E-Library Management System là một hệ thống quản lý thư viện điện tử được phát triển bằng Spring Boot. Hệ thống cung cấp các tính năng quản lý tài liệu, người dùng, và các hoạt động thư viện khác.

## Tính năng chính

### 🔐 Xác thực và Phân quyền

- Đăng nhập/đăng ký với JWT
- Phân quyền Admin và User
- Bảo mật API với Spring Security

### 📚 Quản lý Tài liệu

- Tạo, sửa, xóa tài liệu
- Tìm kiếm tài liệu theo tiêu đề
- Phân loại tài liệu theo danh mục
- Tải lên và xem file (PDF, hình ảnh, v.v.)
- Xem trước tài liệu trực tuyến

### 📊 Báo cáo và Thống kê

- Dashboard thống kê tổng quan
- Báo cáo về tài liệu và người dùng
- Thống kê tài liệu yêu thích

### 🚀 Tối ưu hóa Performance

- Caching với Spring Cache
- Connection pooling với HikariCP
- Lazy loading cho JPA relationships
- Pagination cho danh sách lớn

## Công nghệ sử dụng

- **Backend**: Spring Boot 3.2.12
- **Database**: MySQL 8.0
- **Security**: Spring Security + JWT
- **ORM**: JPA/Hibernate
- **Build Tool**: Maven
- **Java Version**: 17

## Cài đặt và Chạy

### Yêu cầu hệ thống

- Java 17+
- MySQL 8.0+
- Maven 3.6+

### Cách chạy

1. Clone repository

```bash
git clone <repository-url>
cd elibrary-backend
```

2. Cấu hình database trong `application.properties`

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/elibrary_db
spring.datasource.username=root
spring.datasource.password=your_password
```

3. Chạy ứng dụng

```bash
mvn spring-boot:run
```

4. Truy cập API tại: `http://localhost:8080/api`

## API Endpoints

### Authentication

- `POST /auth/login` - Đăng nhập
- `POST /auth/register` - Đăng ký
- `POST /auth/refresh` - Refresh token

### Documents

- `GET /documents` - Danh sách tài liệu
- `GET /documents/{id}` - Chi tiết tài liệu
- `POST /documents` - Tạo tài liệu mới (Admin)
- `PUT /documents/{id}` - Cập nhật tài liệu (Admin)
- `DELETE /documents/{id}` - Xóa tài liệu (Admin)
- `GET /documents/search?keyword=...` - Tìm kiếm tài liệu

### File Operations

- `GET /documents/download/{fileName}` - Tải file
- `GET /documents/view/{fileName}` - Xem file
- `GET /documents/preview/{fileName}` - Xem trước file

### Categories

- `GET /categories` - Danh sách danh mục
- `POST /categories` - Tạo danh mục (Admin)
- `PUT /categories/{id}` - Cập nhật danh mục (Admin)
- `DELETE /categories/{id}` - Xóa danh mục (Admin)

### Admin

- `GET /admin/users` - Danh sách người dùng
- `GET /documents/stats` - Thống kê dashboard

## Cấu trúc dự án

```
src/
├── main/
│   ├── java/com/example/elibrary/
│   │   ├── config/          # Cấu hình Spring
│   │   ├── controller/      # REST Controllers
│   │   ├── dto/            # Data Transfer Objects
│   │   ├── exception/      # Exception handling
│   │   ├── mapper/         # Object mappers
│   │   ├── model/          # JPA Entities
│   │   ├── repository/     # Data repositories
│   │   ├── security/       # Security configuration
│   │   ├── service/        # Business logic
│   │   └── constants/      # Application constants
│   └── resources/
│       ├── application.properties
│       └── static/
└── test/
```

## Tối ưu hóa đã thực hiện

### 1. Code Quality

- Sử dụng Lombok để giảm boilerplate code
- Áp dụng Builder pattern cho entities
- Validation đầu vào với Bean Validation
- Global exception handling

### 2. Performance

- Caching với Spring Cache
- Connection pooling với HikariCP
- Lazy loading cho JPA relationships
- Batch processing cho database operations

### 3. Security

- JWT authentication
- Method-level security với @PreAuthorize
- CORS configuration
- Input validation và sanitization

### 4. Maintainability

- Structured exception handling
- Consistent API response format
- Comprehensive logging
- Constants management

## Deployment

### Docker (Recommended)

```dockerfile
FROM openjdk:17-jre-slim
COPY target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
```

### Production Configuration

- Sử dụng profile khác nhau cho dev/prod
- Cấu hình logging level phù hợp
- Security headers configuration
- Database connection pooling

## Monitoring và Logging

- Spring Boot Actuator cho health checks
- Structured logging với SLF4J
- Metrics collection
- Error tracking và monitoring

## Đóng góp

1. Fork repository
2. Tạo feature branch
3. Commit changes
4. Push to branch
5. Create Pull Request

## License

This project is licensed under the MIT License.
