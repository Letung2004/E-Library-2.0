# Kế hoạch Xây dựng Frontend Web E-Library 2.0 (`library-frontend-web`)

> **Tham chiếu:** `AGENTS.md` (Phase 1 — Core System, không tích hợp AI/LLM), `PRD.md` (28 API Endpoints chuẩn hóa) và kiểm tra chéo trực tiếp mã nguồn `library-backend`.  
> **Nguyên tắc bảo toàn:** Giữ nguyên thư mục `library-frontend` cũ (JavaFX) để tham chiếu, **không xóa hay chỉnh sửa**. Toàn bộ ứng dụng web mới nằm trong `library-frontend-web/`.

---

## 1. Mục tiêu (Goal)

Xây dựng mới hoàn toàn ứng dụng Frontend Web cho hệ thống **E-Library 2.0** tại `library-frontend-web/` bằng **Next.js (App Router)**, **TypeScript (strict mode)**, **Tailwind CSS** và bộ component theo chuẩn **Shadcn/UI + Lucide React**, đáp ứng đầy đủ:

1. **Tầng Type & API Client tách biệt theo domain**: Khớp 100% với cấu trúc `ApiResponse<T>`, `Page<T>`, `ErrorResponse`, `ValidationErrorResponse` và toàn bộ DTO của Backend mới; tự động đính kèm JWT, xử lý lỗi thống nhất và tự chuyển về `/login` khi gặp `401` hoặc `403` do tài khoản bị khóa/vô hiệu hóa.
2. **Đầy đủ 3 nhóm luồng nghiệp vụ**:
   - **Public**: Khám phá tài liệu (`/`), Chi tiết tài liệu kèm trình xem PDF nhúng & tải về (`/documents/[id]`), Đăng nhập (`/login`), Đăng ký (`/register`).
   - **Authenticated User (`DOC_GIA` & `QUAN_TRI_VIEN`)**: Tài liệu yêu thích (`/favorites`), Hồ sơ cá nhân & Đổi mật khẩu (`/profile`).
   - **Admin Dashboard (`/admin/*`, chỉ `QUAN_TRI_VIEN`)**: Tổng quan thống kê & xuất báo cáo CSV (`/admin`), Quản lý tài liệu CRUD + upload multipart (`/admin/documents`), Quản lý danh mục kèm xử lý `409 Conflict` (`/admin/categories`), Quản lý người dùng đổi vai trò & trạng thái (`/admin/users`).
3. **Trải nghiệm người dùng (UX) hiện đại**: Giao diện tiếng Việt đầy đủ, responsive trên desktop & mobile, có loading skeleton/spinner, empty state rõ ràng, thông báo toast (`sonner`) và kiến trúc sạch sẵn sàng mở rộng cho Phase 2 (AI/LLM).

---

## 2. Lưu ý Kỹ thuật từ Khảo sát Backend & Điều kiện tiên quyết (Review Notes)

> [!IMPORTANT]
> **1. Môi trường Node.js:** Khi kiểm tra tự động trong terminal hiện tại, lệnh `node` / `npm` chưa có trong `PATH` của phiên shell sandbox. Trước bước khởi tạo dự án, cần đảm bảo máy đã cài **Node.js >= 18.18 (khuyến nghị 20 LTS)** và có thể gọi `node` / `npm` (hoặc cung cấp đường dẫn cài đặt Node trên máy nếu nằm ngoài `PATH` mặc định).

> [!NOTE]
> **2. Nhúng trình xem PDF (`/documents/view/{fileName}`) & Ảnh bìa không cần sửa `SecurityConfig` Backend:**
> - Kiểm tra `library-backend/.../SecurityConfig.java` cho thấy Spring Security đang dùng header mặc định `X-Frame-Options: DENY` và `DocumentController.viewFile` gắn thêm header `Access-Control-Allow-Origin: *` chồng lên `CorsConfig`. Nếu nhúng trực tiếp `<iframe src="http://localhost:8080/api/documents/view/...">`, trình duyệt sẽ chặn iframe; nếu gọi `fetch()` trực tiếp từ `localhost:3000`, Chrome có thể báo lỗi trùng header CORS.
> - **Giải pháp sạch ở Frontend:** Tạo một Next.js Route Handler mỏng tại `src/app/api/documents/view/[fileName]/route.ts` để proxy stream server-to-server từ `${NEXT_PUBLIC_API_URL}/documents/view/${fileName}` (giữ nguyên `Content-Type`, `Accept-Ranges`, hỗ trợ `Range` request, bỏ `X-Frame-Options: DENY`, trả `Content-Disposition: inline`). Nhờ đó:
>   - `<iframe src="/api/documents/view/{fileName}">` cùng origin (`localhost:3000`), hiển thị PDF trực tiếp mượt mà trên mọi trình duyệt.
>   - Ảnh bìa (`coverImageUrl` mà Backend đang trả dạng `/documents/download/...` với MIME `application/octet-stream`) được chuyển sang `/api/documents/view/{fileName}` để hiển thị đúng MIME `image/*`.
>   - **Không cần đụng chạm `SecurityConfig.java` hay bất kỳ file nào trong `library-backend`.**

> [!NOTE]
> **3. Lọc theo danh mục trên Trang chủ (`/`):**
> - Backend `GET /api/documents` hiện chỉ hỗ trợ `?title=&page=&size=&sort=` (chưa có query param `categoryId`), mỗi `DocumentDto` trả về sẵn mảng `categories`.
> - **Giải pháp ở Frontend (không sửa Backend):**
>   - Khi **không chọn danh mục** ("Tất cả"): gọi phân trang trực tiếp từ server (`GET /api/documents?title=...&page=...&size=12`).
>   - Khi **có chọn danh mục**: gọi `GET /api/documents` (kèm `title` nếu có, tải gom với `size=100` và vòng lặp nếu `totalPages > 1`), lọc theo `categoryId` ở client và phân trang sạch sẽ trên UI. *(Nếu sau này dữ liệu lên hàng nghìn tài liệu, có thể bổ sung thêm `@RequestParam(required = false) Integer categoryId` ở Backend mà không cần đổi giao diện).*

> [!NOTE]
> **4. Phân biệt mã lỗi `403` của Spring Security trong `api-client.ts`:**
> - Trong `library-backend`, `SecurityConfig` chưa cấu hình `AuthenticationEntryPoint` tùy biến, và `JwtAuthenticationFilter` sẽ không set `SecurityContext` nếu tài khoản đã bị `BLOCKED`/`INACTIVE` hoặc JWT hết hạn — dẫn đến Spring Security trả về `403` không có body JSON cho các route `.authenticated()`.
> - Trong khi đó, `DOC_GIA` cố gọi API Admin sẽ đi qua `GlobalExceptionHandler.handleAccessDeniedException` và trả JSON `{ status: 403, error: "Forbidden", message: "Bạn không có quyền thực hiện thao tác này" }`.
> - Do đó `api-client.ts` sẽ **tự động đăng xuất và chuyển về `/login`** khi:
>   - Nhận `401 Unauthorized` (ngoại trừ `/auth/login`, `/auth/register`), HOẶC
>   - Nhận `403` có `error === "Account Restricted"`, HOẶC
>   - Nhận `403` từ request có đính kèm JWT nhưng body rỗng / không phải `error === "Forbidden"` (token hết hạn hoặc tài khoản vừa bị khóa trên server).
> - Nếu nhận `403` với `error === "Forbidden"`, chỉ hiện thông báo lỗi thiếu quyền, không xóa phiên đăng nhập hợp lệ của `DOC_GIA`.

---

## 3. Danh sách file thay đổi (Target Files)

Toàn bộ file tạo mới (`[NEW]`) nằm trong `library-frontend-web/`. Không sửa (`[MODIFY]`) hay xóa (`[DELETE]`) bất kỳ file nào trong `library-backend/` hay `library-frontend/`.

### 3.1. Cấu hình dự án & Biến môi trường
- `[NEW]` `library-frontend-web/package.json` — Khai báo Next.js (App Router), React, TypeScript, Tailwind CSS, `lucide-react`, `sonner`, `recharts`, `clsx`, `tailwind-merge`, `class-variance-authority`, `@radix-ui/react-dialog`, `@radix-ui/react-alert-dialog`, `@radix-ui/react-dropdown-menu`, `@radix-ui/react-select`, `@radix-ui/react-checkbox`, `@radix-ui/react-tabs`, `@radix-ui/react-label`, `@radix-ui/react-separator`.
- `[NEW]` `library-frontend-web/tsconfig.json` — TypeScript `strict: true`, path alias `@/* -> ./src/*`.
- `[NEW]` `library-frontend-web/next.config.ts` — Cấu hình `images: { unoptimized: true }` hỗ trợ ảnh bìa từ local backend.
- `[NEW]` `library-frontend-web/postcss.config.mjs` — Cấu hình PostCSS cho Tailwind CSS.
- `[NEW]` `library-frontend-web/eslint.config.mjs` — Cấu hình ESLint chuẩn Next.js + TypeScript.
- `[NEW]` `library-frontend-web/.env.example` — Mẫu biến môi trường (`NEXT_PUBLIC_API_URL=http://localhost:8080/api`).
- `[NEW]` `library-frontend-web/.env.local` — Biến môi trường chạy local (`NEXT_PUBLIC_API_URL=http://localhost:8080/api`, đã được `.gitignore` gốc bỏ qua).
- `[NEW]` `library-frontend-web/src/app/globals.css` — Biến theme CSS chuẩn Shadcn/UI (màu sắc hiện đại, font `Inter`/`Plus Jakarta Sans`, hỗ trợ tiếng Việt sắc nét).

### 3.2. Tầng TypeScript Types (`src/types/`)
- `[NEW]` `library-frontend-web/src/types/api.types.ts` — `ApiResponse<T>`, `Page<T>`, `Pageable`, `ErrorResponse`, `ValidationErrorResponse`.
- `[NEW]` `library-frontend-web/src/types/auth.types.ts` — `Role`, `UserStatus`, `LoginRequest`, `RegisterRequest`, `AuthResponse`.
- `[NEW]` `library-frontend-web/src/types/user.types.ts` — `UserDto` (đầy đủ `fullName`), `UserProfileUpdateRequest`, `PasswordChangeRequest`, `AdminUserUpdateRequest`.
- `[NEW]` `library-frontend-web/src/types/category.types.ts` — `CategoryDto`, `CategoryCreateUpdateRequest`.
- `[NEW]` `library-frontend-web/src/types/document.types.ts` — `DocumentDto`, `DocumentCreateRequest`, `DocumentUpdateRequest`, `DocumentQueryParams`.
- `[NEW]` `library-frontend-web/src/types/report.types.ts` — `DashboardStatsDto`, `CategoryDocumentCountDto`, `ReportDateRangeParams`.
- `[NEW]` `library-frontend-web/src/types/index.ts` — Re-export tập trung các types.

### 3.3. Tầng Core Infrastructure & API Services (`src/lib/`, `src/services/`, `src/contexts/`)
- `[NEW]` `library-frontend-web/src/lib/utils.ts` — Hàm `cn(...)`, format số/ngày tháng tiếng Việt, tách tên file từ `Content-Disposition`.
- `[NEW]` `library-frontend-web/src/lib/auth-storage.ts` — Lưu/đọc/xóa JWT & cached user trong `localStorage` an toàn với SSR + cơ chế event listener cho forced-logout.
- `[NEW]` `library-frontend-web/src/lib/api-client.ts` — HTTP Client dùng chung (Bearer token, JSON/FormData, chuẩn hóa `ApiError` từ `ErrorResponse`/`ValidationErrorResponse`, xử lý `401`/`403`, tải Blob có xác thực cho CSV).
- `[NEW]` `library-frontend-web/src/lib/document-url.ts` — Chuyển đổi `fileUrl` / `coverImageUrl` từ Backend sang URL xem inline (`/api/documents/view/{fileName}`), URL tải trực tiếp (`/documents/download/{fileName}`), xác định loại file (PDF / Image / Office).
- `[NEW]` `library-frontend-web/src/app/api/documents/view/[fileName]/route.ts` — Next.js Route Handler proxy nội dung xem trực tiếp từ Backend giúp nhúng PDF/ảnh cùng origin không dính `X-Frame-Options: DENY`.
- `[NEW]` `library-frontend-web/src/services/auth.api.ts` — `login`, `register`.
- `[NEW]` `library-frontend-web/src/services/document.api.ts` — `getDocuments`, `searchDocuments`, `getDocumentById`, `createDocument` (`multipart/form-data`), `updateDocument`, `deleteDocument`.
- `[NEW]` `library-frontend-web/src/services/category.api.ts` — `getCategories`, `createCategory`, `updateCategory`, `deleteCategory`.
- `[NEW]` `library-frontend-web/src/services/user.api.ts` — `getMe`, `updateProfile`, `changePassword`, `getMyFavorites`, `addFavorite`, `removeFavorite`.
- `[NEW]` `library-frontend-web/src/services/admin.api.ts` — `getAllUsers`, `updateUser`.
- `[NEW]` `library-frontend-web/src/services/report.api.ts` — `getDashboardStats`, `getDocumentsByCategory`, `exportUsersCsv`, `exportDocumentsByCategoryCsv`.
- `[NEW]` `library-frontend-web/src/contexts/auth-context.tsx` — Quản lý trạng thái đăng nhập, tự đồng bộ `GET /api/users/me` và `favoriteIds`, cung cấp `login`, `logout`, `refreshUser`, `toggleFavorite`.

### 3.4. UI Primitives (Shadcn/UI Pattern) & Shared Components (`src/components/`)
- `[NEW]` `library-frontend-web/src/components/ui/button.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/input.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/textarea.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/label.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/card.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/badge.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/skeleton.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/separator.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/dialog.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/alert-dialog.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/dropdown-menu.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/select.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/table.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/tabs.tsx`
- `[NEW]` `library-frontend-web/src/components/ui/checkbox.tsx`
- `[NEW]` `library-frontend-web/src/components/common/empty-state.tsx` — Component trạng thái rỗng tái sử dụng.
- `[NEW]` `library-frontend-web/src/components/common/pagination.tsx` — Component phân trang tái sử dụng.
- `[NEW]` `library-frontend-web/src/components/layout/navbar.tsx` — Thanh điều hướng responsive (Public / Reader / Admin).
- `[NEW]` `library-frontend-web/src/components/layout/footer.tsx` — Chân trang gọn gàng.
- `[NEW]` `library-frontend-web/src/components/layout/auth-guard.tsx` — Bảo vệ route yêu cầu đăng nhập (`/favorites`, `/profile`).
- `[NEW]` `library-frontend-web/src/components/layout/admin-guard.tsx` — Bảo vệ route `/admin/*` (chỉ cho phép `QUAN_TRI_VIEN`).
- `[NEW]` `library-frontend-web/src/components/layout/admin-sidebar.tsx` — Menu bên trái cho khu vực Quản trị (hỗ trợ thu gọn/drawer trên mobile).

### 3.5. Feature Components & Các màn hình App Router (`src/components/features/` & `src/app/`)
- `[NEW]` `library-frontend-web/src/app/layout.tsx` — Root Layout (bọc `AuthProvider`, `<Toaster />` từ `sonner`, metadata tiếng Việt).
- `[NEW]` `library-frontend-web/src/components/features/documents/document-card.tsx` — Thẻ tài liệu (ảnh bìa + fallback, tên, tác giả, năm, danh mục, lượt yêu thích, nút tim nhanh).
- `[NEW]` `library-frontend-web/src/components/features/documents/document-viewer.tsx` — Trình xem tài liệu nhúng (PDF iframe qua proxy route, ảnh inline, thông báo tải về với file Office, nút mở toàn màn hình/tab mới).
- `[NEW]` `library-frontend-web/src/app/page.tsx` — **Trang chủ / Khám phá tài liệu (`/`)**.
- `[NEW]` `library-frontend-web/src/app/documents/[id]/page.tsx` — **Chi tiết tài liệu (`/documents/[id]`)**.
- `[NEW]` `library-frontend-web/src/app/login/page.tsx` — **Đăng nhập (`/login`)**.
- `[NEW]` `library-frontend-web/src/app/register/page.tsx` — **Đăng ký (`/register`)**.
- `[NEW]` `library-frontend-web/src/app/favorites/page.tsx` — **Tài liệu yêu thích (`/favorites`)**.
- `[NEW]` `library-frontend-web/src/app/profile/page.tsx` — **Hồ sơ cá nhân & Đổi mật khẩu (`/profile`)**.
- `[NEW]` `library-frontend-web/src/app/admin/layout.tsx` — Layout khu vực Admin (bọc `AdminGuard` + `AdminSidebar`).
- `[NEW]` `library-frontend-web/src/components/features/admin/category-chart.tsx` — Biểu đồ cột thống kê số tài liệu theo danh mục (`recharts`).
- `[NEW]` `library-frontend-web/src/app/admin/page.tsx` — **Admin Tổng quan (`/admin`)**.
- `[NEW]` `library-frontend-web/src/components/features/admin/document-form-modal.tsx` — Modal Tạo mới (multipart `docInfo` + `file` + `coverImage`) và Sửa metadata tài liệu.
- `[NEW]` `library-frontend-web/src/app/admin/documents/page.tsx` — **Admin Quản lý tài liệu (`/admin/documents`)**.
- `[NEW]` `library-frontend-web/src/components/features/admin/category-form-modal.tsx` — Modal Thêm / Sửa danh mục.
- `[NEW]` `library-frontend-web/src/app/admin/categories/page.tsx` — **Admin Quản lý danh mục (`/admin/categories`)**.
- `[NEW]` `library-frontend-web/src/components/features/admin/user-edit-modal.tsx` — Modal chỉnh sửa `fullName`, `role`, `status` người dùng.
- `[NEW]` `library-frontend-web/src/app/admin/users/page.tsx` — **Admin Quản lý người dùng (`/admin/users`)**.

---

## 4. Các bước thực hiện chi tiết (Step-by-Step Changes)

### Bước 1: Khởi tạo dự án Next.js & Cấu hình môi trường
1. Khởi tạo thư mục `library-frontend-web/` với Next.js (App Router), TypeScript (`strict: true`), Tailwind CSS, ESLint và cài đặt các package cần thiết (`lucide-react`, `sonner`, `recharts`, `clsx`, `tailwind-merge`, `class-variance-authority`, các primitive `@radix-ui/*` cho Shadcn/UI).
2. Tạo `library-frontend-web/.env.example` và `library-frontend-web/.env.local` với:
   ```dotenv
   NEXT_PUBLIC_API_URL=http://localhost:8080/api
   ```
3. Thiết lập `globals.css` với bảng màu hiện đại (tông xanh học thuật Indigo/Slate sạch sẽ, tương phản cao, dark-safe token) và font tiếng Việt chuẩn.

### Bước 2: Xây dựng tầng Types (`src/types/`) & HTTP Client (`src/lib/`)
1. Định nghĩa chính xác toàn bộ TypeScript interfaces khớp 1-1 với Backend DTOs (`UserDto` có `fullName`, `DocumentDto` có `categories` + `favoriteCount`, `ApiResponse<T>`, `Page<T>`, `ErrorResponse`, `ValidationErrorResponse`, `DashboardStatsDto`, `CategoryDocumentCountDto`).
2. Cài đặt `src/lib/api-client.ts`:
   - Class `ApiError extends Error` chứa `status`, `error`, `message`, `path`, `fieldErrors?: Record<string, string>`.
   - Các phương thức `get<T>`, `post<T>`, `put<T>`, `delete<T>`, `postMultipart<T>`, `downloadBlob`.
   - Tự động gắn `Authorization: Bearer <token>` từ `auth-storage.ts`.
   - Khi nhận `401` (trừ endpoint `/auth/*`) hoặc `403` do tài khoản bị khóa/hết hạn phiên: dọn `auth-storage`, phát sự kiện `AUTH_FORCE_LOGOUT` để `AuthContext` reset state, hiển thị toast giải thích và điều hướng về `/login`.
3. Cài đặt `src/lib/document-url.ts` và Route Handler `src/app/api/documents/view/[fileName]/route.ts` để phục vụ xem PDF & ảnh bìa inline không bị chặn bởi `X-Frame-Options`.

### Bước 3: Tách tầng API Services theo Domain (`src/services/`)
1. `auth.api.ts`:
   - `login(payload: LoginRequest)` -> `POST /auth/login`
   - `register(payload: RegisterRequest)` -> `POST /auth/register`
2. `document.api.ts`:
   - `getDocuments({ title, page, size, sort })` -> `GET /documents`
   - `searchDocuments({ keyword, page, size, sort })` -> `GET /documents/search`
   - `getDocumentById(id)` -> `GET /documents/{id}`
   - `createDocument(docInfo, file, coverImage?)` -> `POST /documents` (đóng gói `docInfo` bằng `new Blob([JSON.stringify(docInfo)], { type: 'application/json' })` trong `FormData`, đính kèm `file` và `coverImage` tùy chọn)
   - `updateDocument(id, payload)` -> `PUT /documents/{id}`
   - `deleteDocument(id)` -> `DELETE /documents/{id}`
3. `category.api.ts`:
   - `getCategories()` -> `GET /categories`
   - `createCategory(payload)` -> `POST /categories`
   - `updateCategory(id, payload)` -> `PUT /categories/{id}`
   - `deleteCategory(id)` -> `DELETE /categories/{id}`
4. `user.api.ts`:
   - `getMe()` -> `GET /users/me`
   - `updateProfile(payload)` -> `PUT /users/me`
   - `changePassword(payload)` -> `PUT /users/me/password`
   - `getMyFavorites()` -> `GET /users/me/favorites`
   - `addFavorite(documentId)` -> `POST /users/me/favorites/{documentId}`
   - `removeFavorite(documentId)` -> `DELETE /users/me/favorites/{documentId}`
5. `admin.api.ts`:
   - `getAllUsers()` -> `GET /admin/users`
   - `updateUser(userId, payload)` -> `PUT /admin/users/{userId}`
6. `report.api.ts`:
   - `getDashboardStats()` -> `GET /reports/dashboard`
   - `getDocumentsByCategory(params?)` -> `GET /reports/documents-by-category`
   - `exportUsersCsv()` -> `GET /reports/export/users` (tải file Blob kèm JWT)
   - `exportDocumentsByCategoryCsv(params?)` -> `GET /reports/export/documents-by-category` (tải file Blob kèm JWT)

### Bước 4: Xây dựng AuthContext, UI Primitives & Layout Shell
1. Tạo `AuthContext` (`src/contexts/auth-context.tsx`):
   - Khởi tạo từ token lưu trong `localStorage`, gọi `GET /users/me` để xác thực token còn hiệu lực và lấy `fullName`/`role`/`status` mới nhất.
   - Tải kèm `GET /users/me/favorites` vào `Set<number>` để mọi nút yêu thích trên toàn ứng dụng luôn đồng bộ trạng thái đã lưu/chưa lưu.
   - Cung cấp `toggleFavorite(documentId)` với phản hồi tức thì và toast thông báo.
2. Tạo bộ UI primitives Shadcn/UI trong `src/components/ui/` và các thành phần dùng chung (`EmptyState`, `Pagination`).
3. Tạo `Navbar`, `Footer`, `AuthGuard`, `AdminGuard`, `AdminSidebar` đảm bảo responsive từ mobile (`375px`) đến desktop (`1440px`).

### Bước 5: Xây dựng các màn hình Public (`/`, `/documents/[id]`, `/login`, `/register`)
1. **Trang chủ (`/`)**:
   - Thanh tìm kiếm theo tiêu đề (hỗ trợ nhấn Enter, nút Tìm kiếm và nút Xóa từ khóa).
   - Thanh lọc danh mục dạng chip/pill (Tất cả + danh sách từ `GET /categories`).
   - Lưới thẻ tài liệu (`DocumentCard`): ảnh bìa (có fallback gradient + icon sách khi `coverImageUrl` là `null`), tiêu đề (line-clamp-2), tác giả, năm xuất bản, badge danh mục, số lượt yêu thích và nút tim nhanh (chuyển `/login` kèm toast nhắc nhở nếu chưa đăng nhập).
   - Skeleton grid (8 thẻ) khi tải dữ liệu, `EmptyState` khi không tìm thấy tài liệu, thanh `Pagination`.
2. **Chi tiết tài liệu (`/documents/[id]`)**:
   - Hiển thị đầy đủ ảnh bìa, tiêu đề, tác giả, năm xuất bản, mô tả chi tiết, danh sách badge danh mục và số lượt yêu thích.
   - Cụm nút hành động:
     - **Xem trực tiếp PDF / Tài liệu**: Bật/cuộn tới khung `DocumentViewer` nhúng `/api/documents/view/{fileName}` (kèm nút "Mở trong tab mới").
     - **Tải về**: Tải trực tiếp từ `${NEXT_PUBLIC_API_URL}/documents/download/{fileName}`.
     - **Thêm / Bỏ yêu thích**: Đồng bộ thời gian thực `favoriteCount` và trạng thái tim.
   - Xử lý rõ trạng thái `404` nếu `id` không tồn tại.
3. **Đăng nhập (`/login`) & Đăng ký (`/register`)**:
   - `/login`: Hỗ trợ nhập `username` hoặc `email` vào trường `username` theo đúng `LoginRequest`, kiểm tra validation, hiển thị banner thông báo khi bị chuyển hướng do hết phiên/tài khoản bị khóa, điều hướng về `redirect` (hoặc `/admin` nếu là Admin / `/` nếu là Độc giả).
   - `/register`: Gồm `fullName`, `username`, `email`, `password`, xác nhận mật khẩu; hiển thị chi tiết `fieldErrors` từ `ValidationErrorResponse` và lỗi `409 Conflict` (trùng username/email).

### Bước 6: Xây dựng các màn hình Authenticated User (`/favorites`, `/profile`)
1. **Tài liệu yêu thích (`/favorites`)**:
   - Bọc trong `AuthGuard`. Hiển thị lưới tài liệu đã lưu từ `GET /users/me/favorites`, có nút bỏ yêu thích nhanh kèm cập nhật danh sách ngay lập tức, có empty state dẫn về `/`.
2. **Hồ sơ cá nhân (`/profile`)**:
   - Bọc trong `AuthGuard`. Hiển thị thẻ thông tin tài khoản (`username`, vai trò, trạng thái).
   - Tab/Card 1 — **Thông tin cá nhân**: Form sửa `fullName` & `email` (`PUT /users/me`), cập nhật ngay `AuthContext`.
   - Tab/Card 2 — **Đổi mật khẩu**: Form `oldPassword`, `newPassword`, xác nhận mật khẩu mới (`PUT /users/me/password`), validate tối thiểu 6 ký tự và kiểm tra khớp mật khẩu mới trước khi gửi.

### Bước 7: Xây dựng Khu vực Quản trị Admin (`/admin/*`)
1. **Layout & Bảo vệ (`/admin/layout.tsx`)**:
   - Bọc `AdminGuard` (chặn khách chưa đăng nhập -> `/login`; chặn `DOC_GIA` -> màn hình thông báo không có quyền + nút về trang chủ) kết hợp `AdminSidebar`.
2. **Tổng quan (`/admin`)**:
   - 3 thẻ thống kê (`Tổng người dùng`, `Tổng tài liệu`, `Tổng danh mục`) từ `GET /reports/dashboard`.
   - Bộ lọc khoảng thời gian (`startDate`, `endDate`) và biểu đồ cột (`recharts`) thống kê số lượng tài liệu theo danh mục từ `GET /reports/documents-by-category`.
   - 2 nút xuất báo cáo CSV có trạng thái loading: **Xuất CSV Người dùng** và **Xuất CSV Tài liệu theo danh mục**.
3. **Quản lý tài liệu (`/admin/documents`)**:
   - Bảng danh sách có tìm kiếm theo tiêu đề, phân trang, nút Thêm mới / Sửa / Xóa.
   - **Modal Tạo mới**: Form đầy đủ `title`, `author`, `publishYear` (`1900–2030`), `description`, chọn nhiều danh mục (`categoryIds` bắt buộc >= 1), upload `file` (bắt buộc, kiểm tra <= 100MB và định dạng hợp lệ) và `coverImage` (tùy chọn, có preview ảnh). Hiển thị `fieldErrors` nếu Backend trả `400`.
   - **Modal Sửa metadata**: Gọi `PUT /documents/{id}` cập nhật thông tin & danh mục.
   - **Hộp thoại xác nhận Xóa**: `AlertDialog` cảnh báo xóa cả file vật lý và dữ liệu liên quan trước khi gọi `DELETE /documents/{id}`.
4. **Quản lý danh mục (`/admin/categories`)**:
   - Bảng danh mục, Modal Thêm/Sửa (`categoryName`, `description`), xử lý `409 Conflict` khi trùng tên.
   - Hộp thoại Xóa hiển thị rõ thông báo lỗi `409 Conflict` từ Backend nếu danh mục đang chứa tài liệu (kèm banner giải thích rõ ràng để Admin biết cần gỡ tài liệu khỏi danh mục trước).
5. **Quản lý người dùng (`/admin/users`)**:
   - Bảng danh sách người dùng từ `GET /admin/users`, hỗ trợ tìm kiếm nhanh (theo tên/username/email) và lọc theo vai trò/trạng thái.
   - Modal chỉnh sửa `fullName`, `role` (`DOC_GIA` / `QUAN_TRI_VIEN`) và `status` (`ACTIVE` / `INACTIVE` / `BLOCKED`) gọi `PUT /admin/users/{userId}` (có cảnh báo nếu Admin đang thao tác trên chính tài khoản của mình).

---

## 5. Tiêu chí nghiệm thu (Verification)

### 5.1. Kiểm tra tĩnh & Build tự động (Automated Checks)
Chạy trong thư mục `library-frontend-web/`:
1. **TypeScript strict type-check:**
   ```powershell
   npx tsc --noEmit
   ```
   *(Yêu cầu: 0 lỗi type).*
2. **Lint check:**
   ```powershell
   npm run lint
   ```
   *(Yêu cầu: 0 lỗi ESLint).*
3. **Production build:**
   ```powershell
   npm run build
   ```
   *(Yêu cầu: Build thành công toàn bộ routes App Router, không lỗi SSR/Hydration).*

### 5.2. Kiểm tra tích hợp End-to-End với `library-backend` (Manual / Browser Verification)
Khởi động `library-backend` trên `http://localhost:8080` và `library-frontend-web` trên `http://localhost:3000` (`npm run dev`), kiểm tra các kịch bản sau:
1. **Public flow**:
   - Truy cập `/`: hiển thị danh sách tài liệu, tìm kiếm theo từ khóa, lọc theo danh mục, chuyển trang mượt mà.
   - Truy cập `/documents/[id]`: hiển thị đủ metadata, bấm **Xem trực tiếp PDF** hiển thị nội dung PDF trong khung nhúng (không bị chặn iframe/CORS), bấm **Tải về** tải được file.
   - Đăng ký tài khoản mới có `fullName` tại `/register` -> đăng nhập bằng `username` hoặc `email` tại `/login`.
2. **Reader flow (`reader` / `reader123`)**:
   - Bấm yêu thích tài liệu -> kiểm tra xuất hiện trong `/favorites` -> bỏ yêu thích nhanh.
   - Truy cập `/profile`: cập nhật `fullName` & `email` (reload trang xác nhận giữ nguyên), đổi mật khẩu thành công.
   - Thử truy cập trực tiếp `/admin`: bị chặn ở client bởi `AdminGuard` và không thấy dữ liệu quản trị.
3. **Admin flow (`admin` / `admin123`)**:
   - `/admin`: hiển thị đúng 3 số liệu tổng quan, biểu đồ số lượng tài liệu theo danh mục, tải thành công 2 file CSV tiếng Việt không lỗi font.
   - `/admin/documents`: tạo tài liệu mới kèm PDF + ảnh bìa (`201`), sửa metadata (`200`), xóa tài liệu có hộp thoại xác nhận (`200`).
   - `/admin/categories`: thêm/sửa danh mục; thử xóa danh mục đang có tài liệu -> hiển thị rõ thông báo lỗi `409 Conflict`.
   - `/admin/users`: đổi trạng thái một tài khoản sang `BLOCKED` -> dùng tài khoản đó gọi API/đăng nhập xác nhận hệ thống báo lỗi và tự điều hướng về `/login`.
4. **Responsive & UX**:
   - Kiểm tra bố cục trên màn hình Desktop (`1280px+`) và Mobile (`375px`), xác nhận loading skeleton, empty state và toast hoạt động rõ ràng.
