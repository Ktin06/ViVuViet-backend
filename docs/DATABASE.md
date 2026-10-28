# Thiết Kế Cơ Sở Dữ Liệu (4NF — PostgreSQL 16)

Cơ sở dữ liệu ViVuViet được chuẩn hóa đạt chuẩn **4NF (Fourth Normal Form)**, quản lý phiên bản tự động bằng **Flyway**.

---

## 1. Danh mục Flyway Migrations (`V1..V2`)

| Migration | Module | Các bảng / đối tượng tạo ra |
|---|---|---|
| `V1__init_auth_module.sql` | Xác thực & Phiên | `users`, `auth_sessions`, `blacklist_tokens` |
| `V2__init_company_hr_module.sql` | Nhà xe, Nhân sự & Tài xế | `bus_companies`, `company_members`, `company_member_roles`, `driver_profiles` |

---

## 2. Ràng buộc Module Xác thực & Nhân sự Nhà xe (`V1`, `V2`)

1. **`users` (`V1`):**
   - `email` và `phone` là duy nhất (unique), tối thiểu phải có một thông tin liên hệ (`ck_users_contact_required`).
   - `account_status` chỉ nhận giá trị thuộc `{ACTIVE, LOCKED, SUSPENDED}`.
2. **`auth_sessions` & `blacklist_tokens` (`V1`):**
   - Chỉ lưu SHA-256 hash của `refresh_token` (`uk_auth_sessions_token_hash`) và `token_hash` của access token bị thu hồi.
3. **`bus_companies`, `company_members`, `company_member_roles` & `driver_profiles` (`V2`):**
   - Tách `company_member_roles` khỏi `company_members` để đạt chuẩn **4NF** (1 thành viên có thể giữ đồng thời nhiều vai trò `COMPANY_ADMIN`, `DRIVER`).
   - `uk_company_members_company_user` đảm bảo 1 user chỉ có tối đa 1 hồ sơ thành viên trong cùng nhà xe.
   - `driver_profiles` quan hệ `1-1` với `company_members` (`uk_driver_profiles_membership`) và `license_number` duy nhất toàn hệ thống (`uk_driver_profiles_license_number`).
