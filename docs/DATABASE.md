# Thiết Kế Cơ Sở Dữ Liệu (4NF — PostgreSQL 16)

Cơ sở dữ liệu ViVuViet được chuẩn hóa đạt chuẩn **4NF (Fourth Normal Form)**, quản lý phiên bản tự động bằng **Flyway (`V1__..` → `V8__..`)**, gồm **22 bảng**, **5 Trigger toàn vẹn dữ liệu**, và **Partial Unique Index** chống đặt trùng ghế (anti-double-booking) ở tầng Database.

---

## 1. Danh mục Flyway Migrations (`V1..V8`)

| Migration | Module | Các bảng / đối tượng tạo ra |
|---|---|---|
| `V1__init_auth_module.sql` | Xác thực & Phiên | `users`, `auth_sessions`, `blacklist_tokens` |
| `V2__init_company_hr_module.sql` | Nhà xe, Nhân sự & Tài xế | `bus_companies`, `company_members`, `company_member_roles`, `driver_profiles` |
| `V3__init_area_route_module.sql` | Khu vực & Tuyến đường | `areas`, `routes` |
| `V4__init_vehicle_seat_layout_module.sql` | Xe, Sơ đồ ghế & Giấy tờ | `vehicles`, `seat_layouts`, `seat_layout_seats`, `vehicle_documents` |
| `V5__init_trip_operation_module.sql` | Chuyến xe, Phân công & Sự cố | `trips`, `trip_vehicle_assignments`, `trip_driver_assignments`, `trip_history_events`, `trip_incidents` |
| `V6__init_booking_ticket_module.sql` | Đặt vé, Ghế chuyến & Thu tiền | `trip_seats`, `bookings`, `tickets`, `ticket_collections`, Partial Unique Index `uq_tickets_active_trip_seat` |
| `V7__init_integrity_triggers.sql` | Toàn vẹn liên bảng | 5 Trigger PostgreSQL (`trg_driver_profile_check`, `trg_trip_vehicle_same_company`, `trg_trip_driver_same_company`, `trg_ticket_trip_consistency`, `trg_trip_seat_company_consistency`) |
| `V8__extend_trip_incidents_handling.sql` | Xử lý sự cố (Sprint 3) | Mở rộng `trip_incidents`: `assigned_to_user_id`, `handled_by_name`, `resolution_action`, `resolution_note`, `handling_started_at`, `resolved_at` |

---

## 2. Sơ đồ ERD Tổng Thể (22 Bảng)

### 2.1. Module 1 & 2: Xác thực, Nhà xe & Nhân sự (`V1`, `V2`)

```mermaid
erDiagram
    users {
        uuid id PK
        varchar email UK
        varchar phone UK
        varchar password_hash
        varchar full_name
        varchar status
        timestamptz created_at
    }
    auth_sessions {
        uuid id PK
        uuid user_id FK
        varchar refresh_token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
    }
    blacklist_tokens {
        varchar jti PK
        timestamptz expires_at
    }
    bus_companies {
        uuid id PK
        varchar code UK
        varchar name
        varchar status
    }
    company_members {
        uuid id PK
        uuid company_id FK
        uuid user_id FK
        varchar status
    }
    company_member_roles {
        uuid company_member_id PK,FK
        varchar role PK
    }
    driver_profiles {
        uuid company_member_id PK,FK
        varchar license_number UK
        varchar license_class
        date license_expires_at
        varchar driver_status
        int years_of_experience
    }

    users ||--o{ auth_sessions : "owns"
    users ||--o{ company_members : "belongs_to"
    bus_companies ||--o{ company_members : "employs"
    company_members ||--|{ company_member_roles : "has_roles"
    company_members ||--o| driver_profiles : "has_driver_profile"
```

### 2.2. Module 3 & 4: Khu vực, Tuyến đường, Xe & Sơ đồ ghế (`V3`, `V4`)

```mermaid
erDiagram
    bus_companies {
        uuid id PK
        varchar name
    }
    areas {
        uuid id PK
        varchar code UK
        varchar name
        varchar province
    }
    routes {
        uuid id PK
        uuid company_id FK
        uuid origin_area_id FK
        uuid destination_area_id FK
        varchar code
        varchar name
        int distance_km
        int duration_minutes
        bigint base_fare
        varchar status
    }
    seat_layouts {
        uuid id PK
        uuid company_id FK
        varchar name
        int total_seats
        int floors
    }
    seat_layout_seats {
        uuid id PK
        uuid seat_layout_id FK
        varchar seat_code
        int floor_number
        int row_index
        int col_index
        varchar seat_type
    }
    vehicles {
        uuid id PK
        uuid company_id FK
        uuid seat_layout_id FK
        varchar plate_number
        varchar vehicle_type
        int passenger_capacity
        varchar status
    }
    vehicle_documents {
        uuid id PK
        uuid vehicle_id FK
        varchar doc_type
        varchar doc_number
        date issued_date
        date expiry_date
    }

    bus_companies ||--o{ routes : "operates"
    areas ||--o{ routes : "origin_of"
    areas ||--o{ routes : "destination_of"
    bus_companies ||--o{ seat_layouts : "defines"
    seat_layouts ||--|{ seat_layout_seats : "contains"
    bus_companies ||--o{ vehicles : "owns"
    seat_layouts ||--o{ vehicles : "configures"
    vehicles ||--o{ vehicle_documents : "has_docs"
```

### 2.3. Module 5 & 6: Chuyến xe, Điều hành, Sự cố & Đặt vé (`V5`, `V6`, `V8`)

```mermaid
erDiagram
    trips {
        uuid id PK
        uuid company_id FK
        uuid route_id FK
        varchar trip_code UK
        timestamptz departure_at
        timestamptz arrival_at
        bigint fare_amount
        varchar status
    }
    trip_vehicle_assignments {
        uuid id PK
        uuid trip_id FK
        uuid vehicle_id FK
        boolean is_active
        timestamptz assigned_at
    }
    trip_driver_assignments {
        uuid id PK
        uuid trip_id FK
        uuid driver_member_id FK
        varchar assignment_status
        boolean is_active
        text reject_reason
    }
    trip_history_events {
        uuid id PK
        uuid trip_id FK
        uuid actor_user_id FK
        varchar event_type
        varchar from_status
        varchar to_status
        text note
        timestamptz occurred_at
    }
    trip_incidents {
        uuid id PK
        uuid trip_id FK
        uuid reported_by_user_id FK
        uuid assigned_to_user_id FK
        varchar severity
        varchar status
        varchar title
        text description
        varchar handled_by_name
        varchar resolution_action
        text resolution_note
        timestamptz handling_started_at
        timestamptz resolved_at
    }
    trip_seats {
        uuid id PK
        uuid trip_id FK
        varchar seat_code
        int floor_number
        varchar seat_type
        varchar status
    }
    bookings {
        uuid id PK
        uuid company_id FK
        uuid trip_id FK
        uuid customer_user_id FK
        varchar booking_code UK
        varchar booking_status
        varchar payment_status
        bigint total_amount
        timestamptz hold_expires_at
    }
    tickets {
        uuid id PK
        uuid booking_id FK
        uuid trip_id FK
        uuid trip_seat_id FK
        varchar ticket_code UK
        varchar passenger_name
        varchar passenger_phone
        varchar ticket_status
        varchar boarding_status
        bigint fare_amount
    }
    ticket_collections {
        uuid id PK
        uuid ticket_id FK
        uuid collected_by_user_id FK
        bigint amount
        varchar method
        timestamptz collected_at
    }

    trips ||--o{ trip_vehicle_assignments : "assigned_vehicle"
    trips ||--o{ trip_driver_assignments : "assigned_driver"
    trips ||--o{ trip_history_events : "audit_trail"
    trips ||--o{ trip_incidents : "has_incidents"
    trips ||--|{ trip_seats : "has_seats"
    trips ||--o{ bookings : "receives"
    bookings ||--|{ tickets : "issues"
    trip_seats ||--o{ tickets : "reserved_by"
    tickets ||--o{ ticket_collections : "paid_via"
```

---

## 3. Ràng buộc chuẩn 4NF & Toàn vẹn dữ liệu (`V6`, `V7`)

1. **Chuẩn 4NF:**
   - Tách `company_member_roles` khỏi `company_members` để loại bỏ phụ thuộc đa trị (một thành viên có thể giữ nhiều vai trò).
   - Gộp bằng lái trực tiếp vào `driver_profiles` (quan hệ 1-1 với `company_members` của tài xế — mỗi tài xế chỉ chạy cho 1 nhà xe).
   - Không lưu trạng thái dẫn xuất gây dư thừa; trạng thái hiển thị đặt vé (`HOLDING`, `EXPIRED`, `CANCELLED`, `COMPLETED`, `PICKED_UP`, `NO_SHOW`, `BOOKED`) được tính nhất quán qua `BookingViewFilterStrategy`.
2. **Chống Double-Booking (Concurrency):**
   - Tầng Database (`V6`): `CREATE UNIQUE INDEX uk_tickets_active_seat ON tickets (trip_seat_id) WHERE status IN ('HOLDING', 'CONFIRMED');` (đã xác minh chống trùng ghế khi đồng thời giữ/xác nhận vé).
   - Tầng Application: Pessimistic Write Lock (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) trên `TripRepository.findPublishedTripByIdForUpdate(tripId)` kết hợp `expireHolds(tripId, now)`.
3. **5 Trigger toàn vẹn (`V7__init_integrity_triggers.sql`):**
   - `trg_tickets_same_trip`: Đảm bảo `trip_seats.trip_id` của vé luôn trùng khớp `bookings.trip_id`.
   - `trg_trip_vehicle_same_company`: Đảm bảo xe phân công thuộc đúng `company_id` của tuyến chuyến xe.
   - `trg_trip_driver_same_company`: Đảm bảo `driver_profiles` phân công thuộc đúng `company_id` của tuyến chuyến xe.
   - `trg_trips_company_unique_code`: Đảm bảo `trip_code` (không phân biệt hoa thường) là duy nhất trên toàn nhà xe.
   - `trg_driver_profiles_single_company`: Đảm bảo thành viên có role `DRIVER` và mỗi `user_id` chỉ có tối đa 1 `driver_profiles` trên toàn hệ thống.
