# Database (`1.2`): Thiết kế CSDL Chuẩn 4NF (22 Bảng) & Flyway Migrations (`V1..V7`)

- **Phân loại:** Database (Cơ sở dữ liệu & Migration — không có Use Case)
- **Sprint:** Sprint 1 (Nền tảng & Quản lý danh mục)
- **Mã công việc:** `1.2` (`1.2.1`)
- **Story Points:** 5 | **Thời gian:** 28/10 – 29/10
- **Phụ thuộc:** Setup & Architecture (`1.1`)
- **Tài liệu tham chiếu gốc:** [docs/DATABASE.md](../DATABASE.md)
- **Mục tiêu:** Xây dựng toàn bộ 22 bảng đạt chuẩn **4NF** qua **7 file Flyway Migration (`V1` → `V7`)** cùng bộ Index, Partial Unique Index chống bán trùng ghế và 5 PostgreSQL Triggers bảo vệ toàn vẹn liên bảng.

---

## 1. Danh sách 7 file Flyway Migration cần tạo

Đặt tại `src/main/resources/db/migration/`:

| File Migration | Module | Các bảng & đối tượng tạo ra |
|---|---|---|
| `V1__init_auth_module.sql` | 1. Xác thực | `users`, `auth_sessions`, `blacklist_tokens` |
| `V2__init_company_hr_module.sql` | 2. Nhà xe & Nhân sự | `bus_companies`, `company_members`, `company_member_roles`, `driver_profiles` *(gộp `license_*` + giữ `employee_code`)* |
| `V3__init_area_route_module.sql` | 3. Địa bàn & Tuyến | `areas`, `routes` |
| `V4__init_vehicle_seat_layout_module.sql` | 4. Xe & Sơ đồ ghế | `vehicles`, `vehicle_documents`, `seat_layouts`, `seat_layout_seats` |
| `V5__init_trip_operation_module.sql` | 5. Vận hành chuyến | `trips`, `trip_vehicle_assignments`, `trip_driver_assignments`, `trip_history_events`, `trip_incidents` |
| `V6__init_booking_ticket_module.sql` | 6. Đặt chỗ & Vé | `trip_seats`, `bookings`, `tickets`, `ticket_collections` |
| `V7__init_integrity_triggers.sql` | Toàn vẹn liên bảng | 5 PostgreSQL Functions & Triggers bảo vệ Multi-Tenant và 1 tài xế – 1 nhà xe |

---

## 2. Quy tắc chuẩn hóa 4NF & Ràng buộc DB bắt buộc

### 2.1. Quy tắc 4NF áp dụng cho 22 bảng
1. **Loại bỏ toàn bộ cột `company_id` và `trip_id` dư thừa ở bảng con:** `company_id` chỉ tồn tại ở 3 bảng gốc thuộc hãng (`company_members`, `routes`, `vehicles`). Mọi bảng con suy dẫn hãng qua chuỗi khóa ngoại (`membership → company`, `route → company`, `trip → route → company`, `booking → trip → route → company`, `ticket → booking → ...`).
2. **Tách các phụ thuộc đa trị độc lập (4NF):**
   - `company_member_roles` (`membership_id ↠ role`) tách riêng khỏi `driver_profiles`.
   - `vehicle_documents` (`vehicle_id ↠ document`) tách riêng khỏi `seat_layouts` / `seat_layout_seats` (`vehicle_id ↠ seat`).
   - `trip_vehicle_assignments` (`trip_id ↠ xe`) tách riêng khỏi `trip_driver_assignments` (`trip_id ↠ tài xế`).
3. **Loại bỏ cột dẫn xuất & trùng lặp nguồn sự thật:**
   - Bỏ `vehicles.inspection_expires_on` (nguồn duy nhất là `vehicle_documents` loại `INSPECTION`).
   - Bỏ `bookings.quoted_total_amount` (tính từ `SUM(tickets.fare_amount)`) và `bookings.currency` (lấy từ `trips.currency`).
   - Bỏ `tickets.seat_label_snapshot` (lấy từ `trip_seats.seat_code`).
   - Bỏ `trip_history_events.actor_name` (join từ `users.full_name`).
   - Bỏ 2 cột hằng số `deck = 1` và `seat_class = 'STANDARD'` ở `seat_layout_seats` và `trip_seats`.
4. **Cột thời gian & tiền tệ:** Toàn bộ mốc thời gian dùng `TIMESTAMPTZ`, ngày hết hạn dùng `DATE`, tiền dùng `BIGINT` (VND), `currency` dùng `VARCHAR(3) DEFAULT 'VND'` (để khớp Hibernate `ddl-auto=validate`).

### 2.2. Các chốt chặn toàn vẹn sống còn ở tầng PostgreSQL
1. **Chống bán trùng ghế (Double-Booking):**
   ```sql
   CREATE UNIQUE INDEX uk_tickets_active_seat
       ON tickets (trip_seat_id)
       WHERE status IN ('HOLDING', 'CONFIRMED');
   ```
2. **Mỗi chuyến chỉ 1 xe `ACTIVE` & 1 tài xế mỗi vai trò đang hiệu lực (nhưng vẫn giữ 100% lịch sử `REPLACED`/`REJECTED`):**
   - `uk_trip_vehicle_active ON trip_vehicle_assignments (trip_id) WHERE status = 'ACTIVE'`
   - `uk_trip_driver_active_role ON trip_driver_assignments (trip_id, duty_role) WHERE assignment_status NOT IN ('REJECTED', 'REPLACED')`
3. **5 Trigger toàn vẹn (`V7`):**
   - `trg_tickets_same_trip`: `bookings.trip_id = trip_seats.trip_id`.
   - `trg_trip_vehicle_same_company`: xe và chuyến cùng `company_id`.
   - `trg_trip_driver_same_company`: tài xế và chuyến cùng `company_id`.
   - `trg_trips_company_unique_code`: `trip_code` không trùng trong toàn nhà xe (case-insensitive).
   - `trg_driver_profiles_single_company`: membership phải có role `DRIVER` và mỗi `user_id` chỉ được có tối đa **1 `driver_profiles`** (1 tài xế – 1 nhà xe).
4. **Lưu ý bổ sung từ repo Tài xế (`ViVuViet-frontend-driver`):**
   - Giữ cột `employee_code VARCHAR(50)` trên `driver_profiles` để hỗ trợ màn Hồ sơ tài xế (`ViVuViet-frontend-driver/src/app/(driver)/ho-so`).
   - `trip_incidents.incident_type` cho phép đủ: `'VEHICLE_BREAKDOWN', 'ACCIDENT', 'TRAFFIC', 'PASSENGER', 'PASSENGER_NO_SHOW', 'HEALTH', 'OTHER'`.

---

## 3. Acceptance Criteria

- [ ] Khởi động Spring Boot trên PostgreSQL trống: Flyway chạy thành công từ `V1` đến `V7` (ghi 7 dòng `success = true` trong `flyway_schema_history`).
- [ ] `spring.jpa.hibernate.ddl-auto=validate` pass 100% không lệch tên cột/kiểu dữ liệu giữa Entity Java và SQL.
- [ ] Thử chèn SQL 2 vé `HOLDING` cùng `trip_seat_id` → PostgreSQL chặn với lỗi `23505`.
- [ ] Thử chèn SQL 1 vé có `booking` chuyến A và `trip_seat` chuyến B → Trigger chặn với lỗi `23514`.
