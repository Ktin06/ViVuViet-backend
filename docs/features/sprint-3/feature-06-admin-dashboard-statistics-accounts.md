# Feature 06: Admin Dashboard, Thống kê & Quản lý Tài khoản Admin

- **Sprint:** Sprint 3 (Tính năng nâng cao & Quản trị)
- **Mã công việc:** `3.1` (`3.1.1` Backend, `3.1.2` Frontend/UI)
- **Story Points:** 12 (`3.1.1`: 6 SP | `3.1.2`: 4 SP | Kiểm thử/Tích hợp: 2 SP)
- **Thời gian:** 24/11/2026 – 29/11/2026 (6 ngày; Backend `3.1.1`: 24/11 – 26/11)
- **Phụ trách Backend (`3.1.1`):** Lại Quốc Minh, Đỗ Lê Hoàng
- **Phụ thuộc:** Database (`1.2` — `V1`, `V2`, `V5`, `V6`), Feature 01 (Auth/RBAC), Feature 03, Feature 04, Feature 05
- **Frontend tích hợp (`3.1.2`):** `ViVuViet-frontend-admin` (`/tong-quan`, `/doanh-thu`, `/tai-khoan-admin`)

---

## 1. Phạm vi & Đầu việc Backend cần code (`3.1.1`)

> **Tái sử dụng nền tảng 4NF sẵn có:** Toàn bộ chức năng dùng trực tiếp 22 bảng 4NF (`users`, `auth_sessions`, `company_members`, `company_member_roles`, `trips`, `tickets`, `ticket_collections`, `trip_incidents`) — **không cần thêm bảng thừa hay phá vỡ chuẩn 4NF**.

### 1.1. Thống kê Chuyến xe & Doanh thu (đã dựng nền ở Sprint 2, hoàn thiện & mở rộng)
- **`DashboardController` + `DashboardServiceImpl` (`GET /bus-companies/{companyId}/dashboard/overview`):**
  - Duy trì tối ưu **1 API gộp** cho toàn bộ màn Dashboard (`/tong-quan`) gồm 6 khối sẵn có (`summary`, `tripPoints`, `todayTrips`, `topDrivers`, `topRoutes`, `openIncidents`).
  - **Mở rộng khối thứ 7 — `accountStats`:** Thống kê tài khoản theo phạm vi nhà xe trong kỳ `[from, to]` (số Admin `ACTIVE`/`SUSPENDED`, số Tài xế `ACTIVE`/`LOCKED`, số Khách hàng phát sinh giao dịch tại hãng, số khách hàng mới trong kỳ).
- **`RevenueController` + `RevenueServiceImpl` (`GET /bus-companies/{companyId}/reports/revenue/overview`):**
  - Duy trì tối ưu **1 API gộp** gồm 3 khối (`report + analytics`, `byRoute`, `reconciliation`), đối soát tự động giá trị vé `CONFIRMED` với thực thu `ticket_collections` và tiền công tài xế `trips.driver_wage`.

### 1.2. Quản lý Tài khoản Admin Nhà xe (Mới trong Sprint 3)
- **DTOs (`dto/request/admin/`, `dto/response/admin/`):**
  - Requests: `CreateCompanyAdminRequest`, `UpdateCompanyAdminRequest`, `UpdateCompanyAdminStatusRequest`, `ResetCompanyAdminPasswordRequest`.
  - Responses: `CompanyAdminResponse`, `CompanyAdminListResponse` (gộp `{ page, summary }` trong **1 API**), `CompanyAdminCredentialResponse` (chứa `admin + temporaryPassword` trả 1 lần duy nhất).
- **Repository (`CompanyMemberRepository`):**
  - Bổ sung query phân trang + tìm kiếm thành viên có role `COMPANY_ADMIN` theo `companyId`, `status`, `q` (họ tên / email / SĐT), kèm `countActiveAdminsByCompanyId(companyId)` để bảo vệ Admin cuối cùng.
- **Service & Controller:**
  - `CompanyAdminService` / `CompanyAdminServiceImpl`
  - `CompanyAdminController` (`/bus-companies/{companyId}/admins/**`, bảo vệ bằng `@PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")`).

---

## 2. Hợp đồng API (Tối ưu 1 API / màn hình)

### 2.1. Thống kê Tổng quan & Doanh thu
| Method & Path | Mục đích | Điểm tối ưu |
|---|---|---|
| `GET /bus-companies/{companyId}/dashboard/overview` | Thống kê chuyến xe, doanh thu sơ bộ, sự cố & **tài khoản (`accountStats`)** (`from`, `to`, `topLimit`) | **7 khối trong 1 API** — không gọi rời rạc từng widget |
| `GET /bus-companies/{companyId}/reports/revenue/overview` | Báo cáo doanh thu, thực thu theo tuyến & đối soát (`from`, `to`, `status`, `routeId`) | **3 khối trong 1 API** |

### 2.2. Quản lý Tài khoản Admin (`ViVuViet-frontend-admin`)
| Method & Path | Mục đích | Request / Response |
|---|---|---|
| `GET /bus-companies/{companyId}/admins` | Danh sách Admin của hãng (`q`, `status`, `page`, `size`) | Trả gộp `CompanyAdminListResponse`: `{ page, summary: { total, active, suspended } }` (**1 API**) |
| `GET /bus-companies/{companyId}/admins/{adminId}` | Chi tiết 1 tài khoản Admin | Trả `CompanyAdminResponse` |
| `POST /bus-companies/{companyId}/admins` | Tạo mới tài khoản Admin cho hãng | Body `{ wsRequest: { fullName, email, phone } }` → trả `{ admin, temporaryPassword }` |
| `PATCH /bus-companies/{companyId}/admins/{adminId}` | Cập nhật thông tin cơ bản Admin | Body `{ wsRequest: { fullName?, email?, phone? } }` → trả `CompanyAdminResponse` |
| `PATCH /bus-companies/{companyId}/admins/{adminId}/status` | Khóa / Mở khóa quyền Admin tại hãng | Body `{ wsRequest: { status: "ACTIVE" \| "SUSPENDED" } }` → trả `CompanyAdminResponse` |
| `POST /bus-companies/{companyId}/admins/{adminId}/reset-password` | Đặt lại mật khẩu tạm + thu hồi mọi phiên | Body `{ wsRequest: { note? } }` → trả `{ admin, temporaryPassword }` |

---

## 3. Quy tắc nghiệp vụ (Business Rules)

### 3.1. Thống kê Chuyến xe, Doanh thu & Tài khoản
1. **Múi giờ thống kê:** Mọi mốc lọc `from` / `to` (định dạng `yyyy-MM-dd`) và `"hôm nay"` đều quy đổi theo `bus_companies.timezone` (`Asia/Ho_Chi_Minh`). Nếu `from > to` → `400 Bad Request`.
2. **So sánh kỳ liền trước:** Kỳ trước có cùng độ dài `D` ngày liền kề trước `from`. Nếu giá trị kỳ trước = `0` → `*ChangePct = null` (tránh chia cho 0).
3. **Tách bạch Giá trị vé & Thực thu:**
   - `confirmedTicketValue` = `SUM(tickets.fare_amount)` với `tickets.status = 'CONFIRMED'`.
   - `actualCollected` = `SUM(ticket_collections.collected_amount)`.
   - `difference = collectedRevenue - expectedRevenue`; chuyến có `difference != 0` cộng vào `mismatchedTrips`.
4. **Thống kê Tài khoản (`accountStats`):**
   - `totalAdmins`, `activeAdmins`, `suspendedAdmins`: đếm từ `company_members` có role `COMPANY_ADMIN` thuộc `companyId`.
   - `totalDrivers`, `activeDrivers`, `lockedDrivers`: đếm từ `driver_profiles` gắn với `company_members` của `companyId`.
   - `totalCustomers`: số `customer_user_id` duy nhất từng có booking tại hãng; `newCustomersInRange`: số khách có booking đầu tiên tại hãng rơi vào `[from, to]`.

### 3.2. Quản lý Tài khoản Admin Nhà xe
1. **Cô lập Multi-Tenant (RBAC):** Mọi thao tác chỉ áp dụng cho tài khoản thuộc đúng `companyId` hiện tại; Admin hãng A gọi API của hãng B → `403 Forbidden`.
2. **Định danh duy nhất:** Email (chuẩn hóa lowercase) và SĐT (chuẩn hóa bỏ khoảng trắng/dấu gạch) phải duy nhất trên bảng `users`; bắt buộc có ít nhất 1 trong 2 (`CHECK (phone IS NOT NULL OR email IS NOT NULL)`). Trùng email/SĐT → `409 Conflict`.
3. **Mật khẩu tạm an toàn:** Khi tạo mới hoặc reset mật khẩu, sinh chuỗi ngẫu nhiên 12 ký tự bằng `SecureRandom`, hash BCrypt lưu vào `users.password_hash`, chỉ trả plaintext `temporaryPassword` **1 lần duy nhất**.
4. **Thu hồi phiên ngay lập tức:** Khi reset mật khẩu hoặc chuyển trạng thái Admin sang `SUSPENDED` → cập nhật `auth_sessions.revoked_at = now` cho toàn bộ phiên đang hoạt động của user đó.
5. **An toàn quản trị (Anti-Lockout Rules):**
   - **Không cho tự khóa chính mình:** Nếu `adminId == currentUser.id` và `status == SUSPENDED` → `409 Conflict` (*"Không thể tự khóa tài khoản quản trị của chính mình"*).
   - **Không cho khóa Admin hoạt động cuối cùng:** Nếu `countActiveAdminsByCompanyId(companyId) <= 1` khi khóa → `409 Conflict` (*"Nhà xe phải có ít nhất 1 quản trị viên đang hoạt động"*).

---

## 4. User Flow

### `UC-17`: Xem Dashboard mở rộng 7 khối (kèm `accountStats`) & Đối soát Doanh thu
- **Happy Path:**
  1. Admin mở màn Tổng quan → `GET .../dashboard/overview` trả đủ 7 khối (bổ sung `accountStats`: số Admin `ACTIVE`/`SUSPENDED`, Tài xế `ACTIVE`/`LOCKED`, tổng khách hàng & khách mới trong kỳ `[from, to]`) trong 1 API (`BR-26`).
  2. Admin mở màn Doanh thu → `GET .../reports/revenue/overview` trả giá trị vé, thực thu theo tuyến và bảng đối soát `reconciliation`.
- **Edge Cases:**
  - `from > to` → trả `400 Bad Request`; kỳ trước = `0` → `*ChangePct = null`.
  - Admin hãng A xem Dashboard/Doanh thu của hãng B → `403 Forbidden` (`BR-04`).

### `UC-18`: Quản lý Tài khoản Admin Nhà xe & Anti-Lockout (`.../admins/**`)
- **Happy Path:**
  1. Admin xem danh sách Admin kèm `summary` (`total`, `active`, `suspended`) qua `GET .../admins`.
  2. Admin tạo tài khoản Admin mới (`POST .../admins`) → hệ thống sinh `temporaryPassword` 12 ký tự bằng `SecureRandom` trả 1 lần duy nhất; tài khoản mới đăng nhập được ngay vào `/tong-quan`.
  3. Admin cập nhật thông tin, khóa/mở khóa (`PATCH .../status`) hoặc reset mật khẩu (`POST .../reset-password`) Admin phụ → hệ thống thu hồi ngay toàn bộ `auth_sessions` cũ (`BR-27`).
- **Edge Cases:**
  - **Anti-Lockout:** Tự khóa chính mình (`adminId == currentUser.id`) hoặc khóa `COMPANY_ADMIN` hoạt động cuối cùng của hãng → chặn `409 Conflict`.
  - Tạo/sửa Admin trùng email hoặc SĐT đã tồn tại trong `users`, hoặc để trống cả email lẫn SĐT → `409`/`400` (`BR-01`).
  - Admin bị khóa hoặc bị reset mật khẩu dùng lại refresh token cũ gọi `/auth/refresh` → trả `401 Unauthorized`.
  - Admin hãng A quản lý tài khoản Admin của hãng B → `403 Forbidden` (`BR-04`).

---

## 5. Acceptance Criteria

- [ ] `GET /bus-companies/{id}/dashboard/overview` trả đủ 7 khối (bao gồm `accountStats` khớp số lượng Admin, Tài xế, Khách hàng thực tế).
- [ ] `GET /bus-companies/{id}/reports/revenue/overview` trả đúng `byRoute`, `reconciliation`, `mismatchedTrips` và `%` biến động so với kỳ trước.
- [ ] `POST /bus-companies/{id}/admins` tạo Admin mới thành công, đăng nhập được bằng `temporaryPassword` vừa cấp và vào được `/tong-quan`.
- [ ] `PATCH /bus-companies/{id}/admins/{selfId}/status` với `SUSPENDED` → bị chặn `409 Conflict`.
- [ ] Khóa Admin hoạt động cuối cùng của hãng → bị chặn `409 Conflict`.
- [ ] `POST /bus-companies/{id}/admins/{otherId}/reset-password` → thu hồi toàn bộ `auth_sessions` cũ của Admin đó (gọi `/auth/refresh` bằng refresh token cũ trả `401`).
- [ ] Admin hãng A gọi `/bus-companies/{companyB}/admins` hoặc `/dashboard/overview` → `403 Forbidden`.
- [ ] Toàn bộ unit/integration test (`./mvnw test`) pass 100% và chạy sạch trên Docker PostgreSQL 16.
