# Integration (`1.5`): Tích hợp, Dữ liệu Mẫu & Demo Sprint 1

- **Phân loại:** Integration (Tích hợp & Demo Sprint — không có Use Case)
- **Sprint:** Sprint 1 (Nền tảng & Quản lý danh mục)
- **Mã công việc:** `1.5`
- **Story Points:** 8 | **Thời gian:** 07/11 – 09/11
- **Phụ thuộc:** Setup & Architecture (`1.1`), Database (`1.2`), Feature 01, Feature 02
- **Mục tiêu:** Xây dựng `DemoDataSeeder` idempotent phục vụ chạy demo ngay không cần nhập tay, tích hợp kiểm thử xuyên suốt luồng Sprint 1 (Auth → Area → Route → Trip → Public Search) với 2 Frontend.

---

## 1. Đầu việc Backend cần code

1. **`DemoDataSeeder` (`ApplicationRunner`, điều khiển bằng `app.seed.demo-data=true`):**
   - Kiểm tra tồn tại trước khi chèn (idempotent — restart app không gây lỗi trùng dữ liệu).
   - Seed dữ liệu chuẩn tiếng Việt:
     - **Areas:** Hà Nội, Hải Phòng, Quảng Ninh, Ninh Bình, Đà Nẵng, Huế, TP.HCM, Đà Lạt, Vũng Tàu...
     - **BusCompany:** Nhà xe ViVuViet Express (`slug = vivuviet-express`, `timezone = Asia/Ho_Chi_Minh`, `status = ACTIVE`).
     - **Users & Memberships:**
       - 1 tài khoản Admin (`admin@vivuviet.vn` / `0901000001`, role `COMPANY_ADMIN`)
       - 2–3 tài khoản Tài xế (`driver1@vivuviet.vn` / `0902000001`..., role `DRIVER` + `driver_profiles` đầy đủ GPLX)
       - 2 tài khoản Khách hàng (`customer1@vivuviet.vn` / `0903000001`...)
     - **Vehicles + SeatLayout + Documents:** 2–3 xe (Limousine 9 chỗ, Solati 16 chỗ, Mobihome 29 chỗ) đã có sơ đồ ghế chuẩn tọa độ `(row_no, column_no)` và 4 loại giấy tờ xe.
     - **Routes:** 4–6 tuyến hai chiều (HN–HP, HP–HN, HCM–Đà Lạt, Đà Lạt–HCM...).
     - **Trips:** Chuyến ở đủ các trạng thái (`DRAFT`, `SCHEDULED/OPEN` trong hôm nay & các ngày tới, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`) kèm `trip_vehicle_assignments`, `trip_driver_assignments`, `trip_seats`, `trip_history_events`.
2. **Integration Test Suite Sprint 1:**
   - `AuthFlowIntegrationTests`: Register, Login (trả gộp `user + companies`), Refresh Rotation, Logout + Blacklist, RBAC cross-company.
   - `RouteAndTripIntegrationTests`: CRUD Route + `tripCount`, CRUD Trip, Publish Trip + Snapshot `trip_seats`, Cancel Trip, Public Search, kiểm tra Observer ghi `trip_history_events`.
3. **Tài liệu tài khoản Demo:** Liệt kê rõ tài khoản Admin / Driver / Customer và lệnh chạy `docker compose up --build` trong `README.md`.

---

## 2. Quy tắc nghiệp vụ & Kiểm chứng

- `DemoDataSeeder` không được chạy trong profile `test` (`@Profile("!test")` hoặc `app.seed.demo-data=false` trong `application-test.properties`) để không làm nhiễu dữ liệu test.
- Mọi dữ liệu seed phải đi qua đúng ràng buộc 4NF + 5 Trigger của PostgreSQL (chứng minh schema & trigger hoạt động thực tế).

---

## 3. Acceptance Criteria

- [ ] Chạy `docker compose up --build` từ DB trống → Flyway tạo đủ 22 bảng + 5 Trigger → `DemoDataSeeder` nạp đủ dữ liệu mẫu không lỗi.
- [ ] Mở `ViVuViet-frontend-admin` đăng nhập bằng tài khoản Admin mẫu → xem được Tuyến đường, Chuyến xe; mở `ViVuViet-frontend-user` tìm thấy chuyến mở bán.
- [ ] Toàn bộ test Sprint 1 pass 100% (`./mvnw test`).
