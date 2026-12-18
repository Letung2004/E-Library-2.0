# Kế Hoạch Trau Chuốt Giao Diện (UI/UX Polish) & Tăng Độ Ổn Định — `library-frontend-web`

> **Ngày lập kế hoạch:** 2026-12-17  
> **Vai trò thực hiện:** Senior Frontend Engineer & UI/UX Designer  
> **Tham chiếu:** `AGENTS.md`, `docs/01-architecture.md` và khảo sát trực tiếp mã nguồn `library-frontend-web/src/`.  
> **Phạm vi bảo toàn:** **Không chỉnh sửa** bất kỳ tệp nào trong `library-backend/` hay `docs/01-*.md` → `docs/06-*.md`; giữ nguyên 100% tầng `src/services/*.api.ts`, cấu trúc `ApiResponse<T>` và luồng xác thực JWT (`api-client.ts`, `auth-context.tsx`).

---

## 1. Mục tiêu (Goal)

Nâng cấp thẩm mỹ, trải nghiệm người dùng (UI/UX), khả năng hiển thị Responsive (`375px` → `1440px`) và độ ổn định khi xử lý trạng thái biên (loading / empty / error + Retry / double-submit guard / global error boundaries) cho toàn bộ ứng dụng **E-Library 2.0 Web (`library-frontend-web`)** trước khi nạp dữ liệu mẫu và bước sang Phase 2:

1. **Thẩm mỹ & Bố cục (Visual Polish):** Thu gọn Hero Banner trang chủ nổi bật thanh tìm kiếm, chuẩn hóa tỷ lệ & fallback ảnh bìa tiếng Việt của `DocumentCard`, tối ưu bố cục 2 cột rộng rãi cho trang Chi tiết tài liệu `/documents/[id]` (kèm chế độ mở toàn màn hình cho trình xem PDF), làm gọn các bảng & biểu đồ ở khu vực `/admin/*`.
2. **Responsive mượt mà (`375px` → `1440px`):** Đảm bảo `Navbar`, `AdminSidebar`, các bảng quản trị (cuộn ngang mượt, không bị ép chữ dọc), bộ lọc ngày và các Modal form hiển thị cân đối, không tràn ngang trên di động.
3. **Độ ổn định & Trạng thái biên (Stability & Edge Cases):**
   - Tạo component dùng chung `ErrorState` (kèm nút **"Thử lại"**) và tích hợp vào toàn bộ các màn hình gọi API để phân biệt rõ **Lỗi kết nối/Server** với **Danh sách rỗng** hoặc **404**.
   - Bổ sung trang `src/app/not-found.tsx` và `src/app/error.tsx` chuẩn Next.js App Router bằng tiếng Việt.
   - Gia cố chống gửi đúp (guard `if (submitting) return;` + `disabled={submitting}` + khóa đóng Modal khi đang lưu) trên toàn bộ form.
4. **Micro-UX & Độ tương phản:** Hỗ trợ nút xóa nhanh (`X`) ở mọi ô tìm kiếm, ảnh bìa fallback đồng bộ tiếng Việt có thẩm mỹ cao, nâng độ tương phản chữ phụ cho tiếng Việt dễ đọc.

---

## 2. Danh sách file thay đổi (Target Files)

Toàn bộ thay đổi chỉ nằm trong `library-frontend-web/src/` (`3` file `[NEW]`, `17` file `[MODIFY]`, `0` file `[DELETE]`):

### 2.1. Tạo mới (`[NEW]` — 3 files)
- `[NEW]` `library-frontend-web/src/components/common/error-state.tsx` — Component hiển thị trạng thái lỗi mạng/máy chủ thân thiện bằng tiếng Việt kèm nút **"Thử lại" (Retry)** và tùy chọn hành động phụ.
- `[NEW]` `library-frontend-web/src/app/not-found.tsx` — Trang `404` toàn cục chuẩn Next.js App Router bằng tiếng Việt với nút quay về Trang chủ / khám phá thư viện.
- `[NEW]` `library-frontend-web/src/app/error.tsx` — Error Boundary toàn cục chuẩn Next.js App Router (`"use client"`) bắt lỗi runtime không mong muốn, có nút **"Thử tải lại" (`reset`)** và nút **"Về trang chủ"**.

### 2.2. Chỉnh sửa (`[MODIFY]` — 17 files)
- **Theme & UI Primitives (2 files):**
  - `[MODIFY]` `library-frontend-web/src/app/globals.css` — Nâng nhẹ độ tương phản `--muted-foreground` cho tiếng Việt rõ nét, bổ sung utility `.no-scrollbar` cho thanh chip danh mục và thanh tab sidebar trên mobile.
  - `[MODIFY]` `library-frontend-web/src/components/ui/dialog.tsx` — Điều chỉnh padding responsive (`p-4 sm:p-6`) để Modal thoáng trên màn hình `375px`.
- **Layout & Navigation (2 files):**
  - `[MODIFY]` `library-frontend-web/src/components/layout/navbar.tsx` — Bổ sung `aria-expanded`, tinh chỉnh khoảng cách nút trên `375px`, tự đóng drawer khi chuyển route.
  - `[MODIFY]` `library-frontend-web/src/components/layout/admin-sidebar.tsx` — Ẩn thanh cuộn thô trên mobile (`.no-scrollbar`), bổ sung link gọn quay về thư viện và tinh chỉnh trạng thái active rõ ràng.
- **Public Pages & Document Components (4 files):**
  - `[MODIFY]` `library-frontend-web/src/app/page.tsx` — Thu gọn Hero Banner, tinh chỉnh trạng thái active của chip danh mục, tích hợp `ErrorState` + nút **Thử lại** khi lỗi tải tài liệu/danh mục thay vì hiện nhầm `EmptyState`.
  - `[MODIFY]` `library-frontend-web/src/components/features/documents/document-card.tsx` — Nâng cấp fallback ảnh bìa tiếng Việt (`Tài liệu số` + họa tiết sách tinh tế), tinh chỉnh hiệu ứng hover, focus-visible và căn chỉnh khoảng cách đồng đều.
  - `[MODIFY]` `library-frontend-web/src/app/documents/[id]/page.tsx` — Nâng cấp bố cục 2 cột trên desktop (`max-w-7xl`, cột trái metadata + nút hành động bám cuộn `lg:sticky`, cột phải khung `DocumentViewer` rộng rãi), tách rõ trạng thái `404` vs `ErrorState` có nút **Thử lại**, đồng bộ ảnh bìa fallback.
  - `[MODIFY]` `library-frontend-web/src/components/features/documents/document-viewer.tsx` — Thêm nút **Toàn màn hình** (Fullscreen toggle) bên cạnh **Mở tab mới** & **Tải về**, thêm trạng thái loading trong lúc `<iframe>` PDF đang nạp.
- **Authenticated User Pages (4 files):**
  - `[MODIFY]` `library-frontend-web/src/app/login/page.tsx` — Gia cố `if (submitting) return;` chống bấm đúp/nhấn Enter liên tiếp, tinh chỉnh responsive trên `375px`.
  - `[MODIFY]` `library-frontend-web/src/app/register/page.tsx` — Gia cố `if (submitting) return;`, tinh chỉnh khoảng cách và khả năng cuộn trên màn hình nhỏ.
  - `[MODIFY]` `library-frontend-web/src/app/favorites/page.tsx` — Tích hợp `ErrorState` + nút **Thử lại** khi lỗi tải danh sách yêu thích (thay vì hiển thị nhầm trạng thái rỗng).
  - `[MODIFY]` `library-frontend-web/src/app/profile/page.tsx` — Gia cố `if (profileSaving) return;` & `if (passwordSaving) return;`, tinh chỉnh responsive cho thẻ thông tin & tab trên `375px`.
- **Admin Dashboard, Tables & Modals (5 files):**
  - `[MODIFY]` `library-frontend-web/src/app/admin/page.tsx` — Chuẩn hóa khoảng cách KPI cards (điểm nhấn viền tinh tế), làm gọn bộ lọc ngày trên mobile (`grid-cols-2`), bổ sung `ErrorState` + nút **Thử lại** cho cả thống kê lẫn biểu đồ.
  - `[MODIFY]` `library-frontend-web/src/components/features/admin/category-chart.tsx` — Tinh chỉnh nhãn trục X (rút gọn tên danh mục dài trên mobile + giữ nguyên tên đầy đủ trong Tooltip) để biểu đồ Recharts không bị cắt chữ.
  - `[MODIFY]` `library-frontend-web/src/app/admin/documents/page.tsx` — Thêm nút xóa nhanh từ khóa (`X`), thêm fallback `onError` cho ảnh bìa nhỏ trong bảng, đặt `min-w-[680px]` + `whitespace-nowrap` cho cột hành động/số liệu để cuộn ngang mượt trên mobile, tích hợp `ErrorState` + **Thử lại**.
  - `[MODIFY]` `library-frontend-web/src/app/admin/categories/page.tsx` — Đặt `min-w-[540px]` + `whitespace-nowrap` cho bảng cuộn ngang mượt, tích hợp `ErrorState` + **Thử lại**.
  - `[MODIFY]` `library-frontend-web/src/app/admin/users/page.tsx` — Thêm nút xóa nhanh từ khóa (`X`) & nút **Xóa bộ lọc**, đặt `min-w-[680px]` + `whitespace-nowrap` cho bảng, tích hợp `ErrorState` + **Thử lại**.
- **Admin Modals (3 files — bổ sung khóa đóng khi đang submit & responsive mobile):**
  - `[MODIFY]` `library-frontend-web/src/components/features/admin/document-form-modal.tsx` — Gia cố `if (submitting) return;`, chặn đóng Dialog khi `submitting`, đổi lưới checkbox danh mục sang `grid-cols-1 sm:grid-cols-2 md:grid-cols-3` để không cắt chữ trên `375px`.
  - `[MODIFY]` `library-frontend-web/src/components/features/admin/category-form-modal.tsx` — Gia cố `if (submitting) return;` và chặn đóng Dialog khi `submitting`.
  - `[MODIFY]` `library-frontend-web/src/components/features/admin/user-edit-modal.tsx` — Gia cố `if (submitting) return;` và chặn đóng Dialog khi `submitting`.

*(Tổng cộng: `3` file `[NEW]` + `20` file `[MODIFY]` trong `library-frontend-web/src/`).*

---

## 3. Các bước thực hiện chi tiết (Step-by-Step Changes)

```mermaid
flowchart LR
    B1["Bước 1: Nền tảng & Boundary\nglobals.css, error-state.tsx,\nnot-found.tsx, error.tsx"] --> B2["Bước 2: Public & Đọc PDF\nNavbar, Home, DocumentCard,\nDocumentDetail 2 cột & Fullscreen"]
    B2 --> B3["Bước 3: Auth & User\nLogin, Register, Favorites,\nProfile (Retry + Double-Submit)"]
    B3 --> B4["Bước 4: Admin & Modals\nSidebar, Dashboard, Chart,\nTables cuộn ngang & Modals"]
    B4 --> B5["Bước 5: Kiểm thử\ntsc --noEmit, npm run lint,\nnpm run build"]
```

### Bước 1: Hạ tầng Theme, `ErrorState` dùng chung & Trang lỗi App Router
1. **`src/app/globals.css`**:
   - Tinh chỉnh `--muted-foreground` từ `#64748b` sang `#475569` (Slate-600) để tăng tỷ lệ tương phản trên nền trắng/xám nhạt, giúp chữ tiếng Việt có dấu dễ đọc hơn.
   - Bổ sung utility `.no-scrollbar` ẩn thanh cuộn ngang mặc định cho thanh lọc danh mục và thanh tab Admin trên di động.
2. **`src/components/common/error-state.tsx` (`[NEW]`)**:
   - Thiết kế đồng bộ với `EmptyState`: icon cảnh báo (`AlertTriangle` / `WifiOff` trên nền `bg-red-50 text-red-600`), tiêu đề rõ ràng, mô tả ngắn gọn nguyên nhân (mất kết nối máy chủ hoặc lỗi mạng), nút **"Thử lại"** (`RotateCw`, hỗ trợ trạng thái `retrying`) và tùy chọn nút phụ (ví dụ "Về trang chủ").
3. **`src/app/not-found.tsx` & `src/app/error.tsx` (`[NEW]`)**:
   - `not-found.tsx`: Giao diện `404` sắc nét với mã `404`, thông điệp tiếng Việt *"Trang bạn tìm không tồn tại hoặc đã bị di chuyển"*, nút **Quay về Trang chủ** (`/`) và **Tài liệu yêu thích** (`/favorites`).
   - `error.tsx`: Client Error Boundary chuẩn Next.js nhận `{ error, reset }`, hiển thị thông báo thân thiện tiếng Việt, nút **Thử tải lại** (`reset()`) và nút **Về trang chủ**.

### Bước 2: Trau chuốt Trang chủ, `DocumentCard`, `Navbar` & Chi tiết Tài liệu 2 cột
1. **`src/components/layout/navbar.tsx`**:
   - Bổ sung `aria-expanded={mobileOpen}` trên nút menu di động, tinh chỉnh khoảng cách padding để logo và nút đăng nhập không sát mép ở `375px`, tự động đóng menu di động khi `pathname` thay đổi.
2. **`src/app/page.tsx` & `src/components/features/documents/document-card.tsx`**:
   - **Hero Banner:** Thu gọn chiều cao (`py-7 sm:py-9`), thêm điểm nhấn nền tinh tế nhẹ nhàng, giữ thanh tìm kiếm + nút xóa nhanh (`X`) + nút **Tìm kiếm** là tâm điểm trực quan.
   - **Chip lọc danh mục:** Áp dụng `.no-scrollbar`, làm nổi bật trạng thái active với nền `bg-primary text-primary-foreground ring-2 ring-primary/20 shadow-sm`, thêm trạng thái `focus-visible:ring-2`.
   - **`DocumentCard`:** Thay chữ fallback tiếng Anh `"E-Library Document"` thành thiết kế bìa sách tiếng Việt tinh tế (họa tiết gáy sách mảnh, biểu tượng sách + nhãn `"Tài liệu số"`), mượt hóa chuyển động hover (`hover:-translate-y-1 hover:shadow-lg hover:border-indigo-300/80`) và giữ đồng bộ tỷ lệ `aspect-[4/3]` với Skeleton.
   - **Error State:** Lưu `loadError` khi `fetchDocuments()` thất bại; hiển thị `<ErrorState onRetry={fetchDocuments} />` thay vì hiện nhầm `EmptyState`.
3. **`src/app/documents/[id]/page.tsx` & `src/components/features/documents/document-viewer.tsx`**:
   - **Bố cục 2 cột tối ưu (`max-w-7xl`):**
     - Trên desktop (`lg:grid-cols-12`, `gap-6`): Cột trái (`lg:col-span-4`, `lg:sticky lg:top-20 self-start`) chứa thẻ tổng quan gọn gồm ảnh bìa, tiêu đề, tác giả/năm/lượt yêu thích, badge danh mục, mô tả và cụm nút hành động (**Tải về**, **Yêu thích**, **Cuộn tới trình đọc** trên mobile); Cột phải (`lg:col-span-8`) hiển thị trực tiếp khung **`DocumentViewer`** rộng rãi (`h-[78vh] min-h-[580px]`).
     - Trên mobile/tablet (`< lg`): Xếp chồng 1 cột mạch lạc (thông tin + hành động ở trên, trình xem tài liệu bên dưới).
   - **Phân tách lỗi `404` vs Lỗi mạng:** Kiểm tra `error instanceof ApiError && error.status === 404` để hiện `EmptyState` không tìm thấy; các lỗi mạng/5xx hiển thị `ErrorState` kèm nút **Thử lại**.
   - **`DocumentViewer`:** Bổ sung nút **Toàn màn hình / Thu gọn** (`Maximize2` / `Minimize2`) sử dụng Fullscreen API (có fallback mở rộng khung nhìn fixed toàn màn hình nếu trình duyệt hạn chế) và lớp loading spinner mượt khi `<iframe>` PDF đang tải (`onLoad`).

### Bước 3: Gia cố Trang Auth & Người dùng (`login`, `register`, `favorites`, `profile`)
1. **`login/page.tsx`, `register/page.tsx`, `profile/page.tsx`**:
   - Thêm kiểm tra đầu hàm `if (submitting) return;` (và `profileSaving`/`passwordSaving`) để chặn tuyệt đối gửi đúp khi người dùng bấm nhanh hoặc nhấn Enter liên tục.
   - Tinh chỉnh khoảng cách card/tabs trên `375px` (`TabsList` co giãn gọn, nhãn tab không bị tràn chữ).
2. **`favorites/page.tsx`**:
   - Tách state `loadError`, hiển thị `<ErrorState onRetry={loadFavorites} />` khi API thất bại thay vì hiển thị nhầm `"Bạn chưa lưu tài liệu yêu thích nào"`.

### Bước 4: Trau chuốt Khu vực Quản trị (`/admin/*`), Bảng dữ liệu & Modals
1. **`admin-sidebar.tsx`**:
   - Áp dụng `.no-scrollbar` cho thanh menu ngang trên mobile, bổ sung nút nhỏ quay về thư viện ngay trong thanh header sidebar mobile để Admin thao tác thuận tiện.
2. **`admin/page.tsx` & `category-chart.tsx`**:
   - Đồng bộ khoảng cách KPI cards với viền nhấn màu theo nhóm chỉ số (Indigo / Emerald / Amber) và hiệu ứng hover nhẹ.
   - Chuyển bộ lọc `Từ ngày` / `Đến ngày` sang bố cục `grid-cols-2 sm:flex` giúp hiển thị cân đối trên màn hình `375px`, không bị lệch hàng.
   - Tích hợp `ErrorState` + nút **Thử lại** riêng cho khối KPI và khối Biểu đồ.
   - Trong `CategoryChart`: rút gọn nhãn trục X dài quá 14 ký tự (kèm `...`) để không đè/cắt chữ, giữ nguyên tên danh mục đầy đủ khi di chuột xem `Tooltip`.
3. **`admin/documents/page.tsx`, `admin/categories/page.tsx`, `admin/users/page.tsx`**:
   - Bổ sung nút xóa nhanh từ khóa (`X`) cho ô tìm kiếm ở `/admin/documents` và `/admin/users`, thêm nút **Xóa bộ lọc** ở `/admin/users`.
   - Thêm `min-w-[...]` hợp lý cho `<Table>` và `whitespace-nowrap` cho các cột ID, Badge, số liệu, nút Thao tác để bảng cuộn ngang mượt mà trên mobile (`375px`) mà không bị vỡ cột.
   - Bổ sung `onError` fallback cho ảnh bìa thu nhỏ trong bảng `/admin/documents`.
   - Tích hợp `<ErrorState onRetry={...} />` cho cả 3 trang bảng khi gọi API thất bại.
4. **`dialog.tsx` & 3 Admin Modals (`document-form-modal`, `category-form-modal`, `user-edit-modal`)**:
   - Chặn đóng Modal (`onOpenChange`) trong lúc `submitting === true` và thêm `if (submitting) return;` ở đầu `handleSubmit`.
   - Trong `document-form-modal.tsx`: đổi lưới danh mục sang `grid-cols-1 sm:grid-cols-2 md:grid-cols-3` để tên danh mục tiếng Việt hiển thị trọn vẹn trên điện thoại.

---

## 4. Tiêu chí nghiệm thu (Verification)

### 4.1. Kiểm tra Tĩnh & Build Tự động (trong `library-frontend-web/`)
1. **TypeScript Strict Mode:**
   ```powershell
   npx tsc --noEmit
   ```
   *(Kỳ vọng: 0 lỗi type).*
2. **ESLint:**
   ```powershell
   npm run lint
   ```
   *(Kỳ vọng: 0 lỗi lint).*
3. **Production Build:**
   ```powershell
   npm run build
   ```
   *(Kỳ vọng: Build thành công toàn bộ routes App Router bao gồm `not-found.tsx`, `error.tsx` và Route Handler proxy).*

### 4.2. Kiểm tra Thủ công & Trạng thái Biên (Manual QA Checklist)
1. **Visual & Responsive (`375px`, `768px`, `1280px`, `1440px`):**
   - Kiểm tra Trang chủ (`/`): Hero banner gọn, chip danh mục active rõ nét, `DocumentCard` đồng đều tỷ lệ và ảnh bìa fallback tiếng Việt sắc nét.
   - Kiểm tra Chi tiết tài liệu (`/documents/[id]`): Desktop hiển thị 2 cột thoáng, nút Toàn màn hình trên `DocumentViewer` hoạt động mượt; Mobile xếp 1 cột gọn gàng không tràn ngang.
   - Kiểm tra Admin (`/admin/*`): Bảng dữ liệu cuộn ngang mượt trên `375px`, không cắt chữ biểu đồ, Modal form dễ nhập liệu.
2. **Stability & Edge Cases:**
   - Truy cập đường dẫn không tồn tại (ví dụ `/khong-ton-tai`) → hiển thị trang `not-found.tsx` tiếng Việt.
   - Tạm dừng Backend (`:8080`) rồi tải `/`, `/documents/1`, `/favorites`, `/admin/*` → mọi màn hình hiển thị `ErrorState` thân thiện kèm nút **Thử lại**; bật lại Backend và bấm **Thử lại** → dữ liệu tự nạp thành công không cần F5.
   - Kiểm tra bấm nhanh nút submit trên các form → nút bị khóa (`disabled`) kèm spinner và không phát sinh request trùng lặp.
3. **Kiểm tra Phạm vi Thay đổi:**
   - Xác nhận **0 file** bị thay đổi trong `library-backend/` và `docs/01-*.md` → `docs/06-*.md`.
