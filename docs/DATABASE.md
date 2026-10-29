# Thiết Kế Cơ Sở Dữ Liệu (4NF — PostgreSQL 16)

Cơ sở dữ liệu ViVuViet được chuẩn hóa đạt chuẩn **4NF (Fourth Normal Form)**, quản lý phiên bản tự động bằng **Flyway**.

---

## 1. Danh mục Flyway Migrations (`V1..V5`)

| Migration | Module | Các bảng / đối tượng tạo ra |
|---|---|---|
| `V1__init_auth_module.sql` | Xác thực & Phiên | `users`, `auth_sessions`, `blacklist_tokens` |
| `V2__init_company_hr_module.sql` | Nhà xe, Nhân sự & Tài xế | `bus_companies`, `company_members`, `company_member_roles`, `driver_profiles` |
| `V3__init_area_route_module.sql` | Khu vực & Tuyến đường | `areas`, `routes` |
| `V5__init_trip_operation_module.sql` | Chuyến xe, Phân công & Sự cố | `trips`, `trip_vehicle_assignments`, `trip_driver_assignments`, `trip_history_events`, `trip_incidents` |

---

## 2. Ràng buộc Module Xác thực & Nhân sự Nhà xe (`V1`, `V2`)

1. **`users` (`V1`):** `email` và `phone` duy nhất, `ck_users_contact_required`.
2. **`bus_companies`, `company_members`, `company_member_roles` & `driver_profiles` (`V2`):** Tách `company_member_roles` đạt chuẩn 4NF; `uk_driver_profiles_membership` và `uk_driver_profiles_license_number`.

---

## 3. Kiểm chứng Khóa ngoại & Index cho Migration `V3` & `V5`

1. **Module Khu vực & Tuyến đường (`V3`):**
   - `areas`: index phân cấp `ix_areas_parent (parent_id)` và `uk_areas_code`.
   - `routes`: `fk_routes_company_id`, `fk_routes_origin_area`, `fk_routes_destination_area`, ràng buộc `ck_routes_distinct_areas` (`origin_area_id <> destination_area_id`), cùng `uk_routes_company_code (company_id, lower(code))` và `ix_routes_company_status`.
2. **Module Chuyến xe & Điều hành (`V5`):**
   - `trips`: `fk_trips_route_id`, `ix_trips_route_departure`, `ix_trips_status_sales_departure` phục vụ tìm kiếm công khai không N+1.
   - `trip_vehicle_assignments` & `trip_driver_assignments`: tách riêng theo chuẩn 4NF với partial unique index giữ tối đa 1 xe `ACTIVE` (`uk_trip_vehicle_active`) và 1 tài xế `PRIMARY` hiệu lực (`uk_trip_driver_primary_active`) trên mỗi chuyến.
   - `trip_history_events` & `trip_incidents`: `ix_trip_history_trip_time` và `ix_trip_incidents_trip_status`.
