# Integration (`3.3`): Tích hợp Đồng bộ 3 Frontend, Kiểm thử Toàn trình & Bàn giao Final Increment

- **Phân loại:** Integration (Tích hợp toàn trình & Release — không có Use Case)
- **Sprint:** Sprint 3 (Tính năng nâng cao & Quản trị)
- **Mã công việc:** `3.3`
- **Phụ thuộc:** Setup & Architecture (`1.1`), Database (`1.2`), Feature 01 → Feature 05 (Sprint 1–2), Feature 06 (`3.1`) & Feature 07 (`3.2`) Sprint 3
- **Phạm vi:** Đồng bộ hoàn chỉnh Backend (`ViVuViet-backend`) với cả 3 Frontend (`ViVuViet-frontend-admin`, `ViVuViet-frontend-user`, `ViVuViet-frontend-driver`), kiểm thử tự động + E2E trình duyệt và đóng gói bàn giao cuối khóa.

---

## 1. Đầu việc cần thực hiện

### 1.1. Tích hợp & Làm sạch Frontend (`ViVuViet-frontend-admin`, `ViVuViet-frontend-user`, `ViVuViet-frontend-driver`)
1. **`ViVuViet-frontend-admin`:**
   - Ghép API `GET /bus-companies/{companyId}/admins` (thay `NGUOI_XU_LY_OPTIONS` cứng) và màn Quản lý tài khoản Admin.
   - Ghép `activeIncident` + `PATCH .../incidents/{id}/start` & `resolve` trên màn `/chuyen`; xóa sạch state `overrides` tạm cho sự cố.
   - Ghép khối `accountStats` vào màn `/tong-quan`.
2. **`ViVuViet-frontend-user` (Customer FE):**
   - Cài `node_modules`, kiểm tra `tsc --noEmit` + `npm run lint`, chạy test trình duyệt E2E: Đăng ký → Đăng nhập → Tìm chuyến (`GET /trips`) → Chọn ghế (`GET /trips/{id}/seats`) → Giữ chỗ 5 phút (`POST /me/bookings`) → Xác nhận (`POST /confirm`) → Xem vé điện tử & Hủy vé (`POST /cancel`).
3. **`ViVuViet-frontend-driver` (Driver FE):**
   - Cài `node_modules`, kiểm tra `tsc --noEmit` + `npm run lint` + `npm run build`, chạy test trình duyệt E2E: Đăng nhập tài xế → Lịch chạy (`GET /me/driver-trips`) → Nhận lệnh → Xuất bến (`IN_PROGRESS`) → Đón khách + Thu tiền mặt (`collect-payment`) → Báo sự cố (`PASSENGER_NO_SHOW` / `TRAFFIC`) → Hoàn thành (`COMPLETED`) → Xem xe & giấy tờ (`GET /me/driver-vehicle`) → Hồ sơ tài xế (`PATCH /me/driver-profile` xác minh chặn sửa GPLX `403`).

### 1.2. Kiểm thử Tự động & Hồ sơ Bàn giao (Checklist môn học)
- Bổ sung `Sprint3AdminAndIncidentIntegrationTests.java` (CRUD Admin + Anti-Lockout + Reset Password Revoke + Incident `OPEN → IN_PROGRESS → RESOLVED` + `accountStats`).
- Chạy `./mvnw test` pass 100% và `docker compose up --build -d` (Flyway `V1..V8` + PostgreSQL 16 + `ddl-auto=validate`).
- Cập nhật **Traceability Matrix** (User Story ↔ API ↔ Test Case), **Deployment Guide**, và danh sách tài khoản Demo trong `README.md`.

---

## 2. Acceptance Criteria

- [ ] Không còn bất kỳ state tạm (`overrides` sự cố) hay dữ liệu người dùng gõ cứng (`NGUOI_XU_LY_OPTIONS`) nào trong cả 3 Frontend.
- [ ] Toàn bộ luồng liên thông 3 vai trò chạy thực tế trên cùng 1 DB PostgreSQL 16:
  - **Admin** tạo tuyến/chuyến/xe/tài xế & mở bán → **Khách hàng** đặt & xác nhận ghế → **Tài xế** nhận chuyến, đón khách, thu tiền & báo sự cố → **Admin** xử lý đóng sự cố & đối soát doanh thu khớp từng đồng.
- [ ] `./mvnw test` pass 100%; `tsc --noEmit` & `npm run lint` pass 0 lỗi trên cả 3 Frontend.
- [ ] Khởi chạy toàn bộ Backend + DB chỉ bằng 1 lệnh `docker compose up --build -d`.
