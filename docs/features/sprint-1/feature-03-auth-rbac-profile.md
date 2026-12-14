# Feature 3: Xác thực (JWT), Phân quyền Multi-Tenant & Hồ sơ Cá nhân

- **Sprint:** Sprint 1 (Nền tảng & Quản lý danh mục)
- **Mã công việc:** `1.3` (`1.3.1`, `1.3.2`, `1.3.3`)
- **Story Points:** 10 | **Thời gian:** 30/10 – 02/11
- **Phụ thuộc:** Feature 1, Feature 2 (`V1`, `V2`)
- **Frontend tích hợp:** `ViVuViet-frontend-user` (`/dang-nhap`, `/dang-ky`, `/ho-so`), `ViVuViet-frontend-admin` (`/(auth)`), `ViVuViet-frontend-driver` (`/dang-nhap`)

---

## 1. Đầu việc Backend cần code

- **Entities:** `UserAccount` (`users`), `AuthSession` (`auth_sessions`), `BlacklistToken` (`blacklist_tokens`), `BusCompany` (`bus_companies`), `CompanyMember` (`company_members`), `CompanyMemberRole` (`company_member_roles`).
- **Repositories:** `UserRepository`, `AuthSessionRepository`, `BlacklistTokenRepository`, `BusCompanyRepository`, `CompanyMemberRepository`, `CompanyMemberRoleRepository`.
- **Security:**
  - `JwtService`: sinh/verify Access Token (HS256, hạn mặc định 1 giờ) và Refresh Token (random 256-bit / JWT, hạn 7–30 ngày).
  - `JwtAuthenticationFilter`: đọc header `Authorization: Bearer <token>`, kiểm tra không nằm trong `blacklist_tokens`, nạp `UserAccount` + danh sách `GrantedAuthority` (`COMPANY_ADMIN:<companyId>`, `DRIVER:<companyId>`).
  - `CompanyAuthorization`: helper bean dùng với `@PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")` và kiểm tra tài xế `isDriver(...)`.
  - `SecurityConfig`: cấu hình stateless session, whitelist `/auth/**`, `/areas`, `GET /trips/**`, `/swagger-ui/**`, `/v3/api-docs/**`.
- **Services:** `AuthService` / `AuthServiceImpl`, `ProfileService` / `ProfileServiceImpl`, `CompanyService` / `CompanyServiceImpl`, `BlacklistCleanupService` (`@Scheduled` dọn token hết hạn).
- **Controllers:** `AuthController`, `MeController`.

---

## 2. Hợp đồng API (Tối ưu 1 API / luồng)

| Method & Path | Mục đích | Request (`wsRequest`) | Response (`wsResponse`) |
|---|---|---|---|
| `POST /auth/register` | Đăng ký khách hàng | `fullName`, `phone`, `email`, `password` | `id`, `fullName`, `phone`, `email`, `accountStatus`, `createdAt`, `authorities[]` |
| `POST /auth/login` | Đăng nhập (gộp 3 API → **1 API**) | `identifier` (SĐT/email), `password` | `tokenType`, `accessToken`, `refreshToken`, `expiresIn`, **`user`**, **`companies[]`** |
| `POST /auth/refresh` | Xoay cặp token | `refreshToken` | `tokenType`, `accessToken`, `refreshToken`, `expiresIn` |
| `POST /auth/logout` | Đăng xuất + thu hồi | `refreshToken` (+ Bearer header) | `void` |
| `GET /me` | Khôi phục phiên khi F5 (**1 API**) | — | `id`, `fullName`, `phone`, `email`, `accountStatus`, `createdAt`, `authorities[]`, **`companies[]`** |
| `GET /me/companies` | Danh sách hãng tham gia | — | `MyCompanyResponse[]` (`companyId`, `companyName`, `companySlug`, `hotline`, `timezone`, `companyStatus`, `membershipStatus`, `joinedAt`, `roles[]`) |
| `GET /me/profile` | Xem hồ sơ cá nhân | — | `id`, `fullName`, `email`, `phone`, `accountStatus`, `phoneVerifiedAt`, `createdAt`, `updatedAt` |
| `PATCH /me/profile` | Cập nhật hồ sơ | `fullName?`, `email?`, `phone?` | `ProfileResponse` |

---

## 3. Quy tắc nghiệp vụ (Business Rules)

1. **Định danh & Chuẩn hóa:**
   - `users` bắt buộc có ít nhất `phone` hoặc `email` (`ck_users_contact_required`).
   - `phone` chuẩn hóa bỏ khoảng trắng/dấu gạch/ngoặc, tối thiểu 9 chữ số; `email` trim & lowercase.
   - Trùng `phone` hoặc `email` khi đăng ký/cập nhật → `409 Conflict` (`ApplicationCode.USER_EXITS`).
2. **Mật khẩu & Đăng nhập:**
   - Hash mật khẩu bằng `BCryptPasswordEncoder` (strength >= 10).
   - Đăng nhập cho phép nhập SĐT hoặc Email vào cùng trường `identifier`.
   - Sai mật khẩu hoặc không tìm thấy tài khoản → `401 Unauthorized` (`INVALID_PASSWORD`).
   - Tài khoản có `account_status != ACTIVE` (`SUSPENDED` / `CLOSED` / `PENDING`) → `403 Forbidden` (`USER_DEACTIVATE`).
3. **Quản lý phiên (Refresh Token Rotation & Blacklist):**
   - Chỉ lưu SHA-256 hash của `refreshToken` trong `auth_sessions`; không lưu plaintext.
   - Khi gọi `/auth/refresh`: nếu `refreshToken` đã bị `revoked_at != null` hoặc `expires_at <= now` → `401` (`INVALID_TOKEN`). Nếu hợp lệ → set `revoked_at = now` cho session cũ, tạo session mới và trả cặp token mới.
   - Khi gọi `/auth/logout`: thu hồi `auth_sessions` tương ứng và lưu SHA-256 hash của Access Token hiện tại vào `blacklist_tokens` kèm `expires_at` của JWT.
4. **Phân quyền Multi-Tenant:**
   - Mọi quyền `COMPANY_ADMIN:<companyId>` và `DRIVER:<companyId>` chỉ cấp khi cả 3 điều kiện đều `ACTIVE`: `users.account_status`, `company_members.status`, `bus_companies.status`.
   - Admin FE kiểm tra `authorities` có tiền tố `COMPANY_ADMIN:`; Driver FE kiểm tra có `DRIVER:`.
5. **Cập nhật hồ sơ (`/me/profile`):**
   - Trường nào `null` thì giữ nguyên; nếu đổi `phone` sang số mới → đặt `phone_verified_at = null`.

---

## 4. Test Cases bắt buộc

- [ ] Đăng ký thành công → đăng nhập bằng SĐT và bằng Email đều thành công, trả kèm `user` + `companies[]`.
- [ ] Đăng ký trùng SĐT hoặc trùng Email → trả `409` (`code = 3`).
- [ ] Refresh token thành công; dùng lại refresh token cũ lần 2 → bị từ chối `401`.
- [ ] Logout xong gọi `/me` bằng Access Token cũ → bị chặn `401` do nằm trong `blacklist_tokens`.
- [ ] Khách hàng bình thường gọi `/bus-companies/{id}/routes` → bị chặn `403 Forbidden`.
- [ ] Admin hãng A gọi API của hãng B → bị chặn `403 Forbidden`.
