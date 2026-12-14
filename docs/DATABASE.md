# Thiết Kế Cơ Sở Dữ Liệu (4NF — PostgreSQL 16)

Cơ sở dữ liệu ViVuViet được chuẩn hóa đạt chuẩn **4NF (Fourth Normal Form)**, quản lý phiên bản tự động bằng **Flyway (`V1__..` → `V8__..`)**, gồm **22 bảng**, **5 Trigger toàn vẹn dữ liệu**, và **Partial Unique Index** chống đặt trùng ghế (anti-double-booking) ở tầng Database.

---

## 1. Danh mục Flyway Migrations (`V1..V8`)

| Migration | Module | Các bảng / đối tượng tạo ra |
|---|---|---|
| `V1__init_auth_module.sql` | Xác thực & Phiên | `users`, `auth_sessions`, `blacklist_tokens` |
| `V2__init_company_hr_module.sql` | Nhà xe, Nhân sự & Tài xế | `bus_companies`, `company_members`, `company_member_roles`, `driver_profiles` |
| `V3__init_area_route_module.sql` | Khu vực & Tuyến đường | `areas`, `routes` |
| `V4__init_vehicle_seat_layout_module.sql` | Xe, Giấy tờ & Sơ đồ ghế | `vehicles`, `vehicle_documents`, `seat_layouts`, `seat_layout_seats` |
| `V5__init_trip_operation_module.sql` | Chuyến xe, Phân công, Lịch sử & Sự cố | `trips`, `trip_vehicle_assignments`, `trip_driver_assignments`, `trip_history_events`, `trip_incidents` |
| `V6__init_booking_ticket_module.sql` | Ghế chuyến, Đặt vé, Vé & Thu tiền | `trip_seats`, `bookings`, `tickets`, `ticket_collections`, Partial Unique Index `uk_tickets_active_seat` |
| `V7__init_integrity_triggers.sql` | Toàn vẹn liên bảng | 5 Trigger PostgreSQL (`trg_tickets_same_trip`, `trg_trip_vehicle_same_company`, `trg_trip_driver_same_company`, `trg_trips_company_unique_code`, `trg_driver_profiles_single_company`) |
| `V8__extend_trip_incidents_handling.sql` | Xử lý sự cố (Sprint 3) | Mở rộng `trip_incidents`: `assigned_to`, `planned_action`, `handling_note`, `started_at`, `actual_action`, `resolution_note`, `resolved_by` |

---

## 2. Sơ đồ ERD Tổng Thể (22 Bảng)

### 2.1. Module 1 & 2: Xác thực, Nhà xe & Nhân sự (`V1`, `V2`)

```mermaid
erDiagram
    users {
        uuid id PK
        varchar full_name
        varchar phone UK
        varchar email UK
        varchar password_hash
        varchar account_status
        timestamptz phone_verified_at
        timestamptz password_reset_at
        varchar password_reset_note
        timestamptz created_at
        timestamptz updated_at
    }
    auth_sessions {
        uuid id PK
        uuid user_id FK
        varchar refresh_token_hash UK
        varchar device_info
        timestamptz expires_at
        timestamptz revoked_at
        timestamptz created_at
    }
    blacklist_tokens {
        uuid id PK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz created_at
    }
    bus_companies {
        uuid id PK
        varchar name
        varchar slug UK
        varchar hotline
        varchar timezone
        varchar status
        timestamptz created_at
        timestamptz updated_at
    }
    company_members {
        uuid id PK
        uuid company_id FK
        uuid user_id FK
        varchar status
        timestamptz joined_at
        timestamptz created_at
        timestamptz updated_at
    }
    company_member_roles {
        uuid membership_id PK,FK
        varchar role PK
        timestamptz created_at
    }
    driver_profiles {
        uuid id PK
        uuid membership_id UK,FK
        varchar employee_code
        varchar license_number UK
        varchar license_class
        date license_expires_on
        varchar status
        varchar status_note
        timestamptz created_at
        timestamptz updated_at
    }

    users ||--o{ auth_sessions : "owns"
    users ||--o{ company_members : "belongs_to"
    bus_companies ||--o{ company_members : "employs"
    company_members ||--|{ company_member_roles : "has_roles"
    company_members ||--o| driver_profiles : "has_driver_profile"
```

### 2.2. Module 3 & 4: Khu vực, Tuyến đường, Xe, Giấy tờ & Sơ đồ ghế (`V3`, `V4`)

```mermaid
erDiagram
    bus_companies {
        uuid id PK
        varchar name
        varchar slug UK
    }
    areas {
        uuid id PK
        uuid parent_id FK
        varchar code UK
        varchar name
        varchar area_type
        varchar status
    }
    routes {
        uuid id PK
        uuid company_id FK
        varchar code
        varchar name
        uuid origin_area_id FK
        uuid destination_area_id FK
        numeric distance_km
        int duration_minutes
        bigint base_fare_amount
        varchar status
    }
    vehicles {
        uuid id PK
        uuid company_id FK
        varchar plate_normalized
        varchar vehicle_model
        int passenger_capacity
        varchar vehicle_type
        int manufacturing_year
        varchar fuel_type
        varchar color
        varchar status
    }
    vehicle_documents {
        uuid id PK
        uuid vehicle_id FK
        varchar document_type
        varchar document_number
        varchar issuer
        varchar description
        date issued_on
        date expires_on
    }
    seat_layouts {
        uuid id PK
        uuid vehicle_id UK,FK
        varchar name
    }
    seat_layout_seats {
        uuid id PK
        uuid seat_layout_id FK
        varchar seat_code
        int row_no
        int column_no
    }

    areas ||--o{ areas : "parent_of"
    bus_companies ||--o{ routes : "operates"
    areas ||--o{ routes : "origin_of"
    areas ||--o{ routes : "destination_of"
    bus_companies ||--o{ vehicles : "owns"
    vehicles ||--o{ vehicle_documents : "has_docs"
    vehicles ||--o| seat_layouts : "has_layout"
    seat_layouts ||--|{ seat_layout_seats : "contains"
```

### 2.3. Module 5 & 6: Chuyến xe, Điều hành, Sự cố & Đặt vé (`V5`, `V6`, `V8`)

```mermaid
erDiagram
    trips {
        uuid id PK
        uuid route_id FK
        varchar trip_code
        bigint fare_amount
        varchar currency
        timestamptz departure_at
        timestamptz expected_arrival_at
        timestamptz booking_cutoff_at
        timestamptz actual_departure_at
        timestamptz actual_arrival_at
        bigint driver_wage
        varchar status
        varchar sales_status
        timestamptz cancelled_at
        varchar cancellation_reason
        varchar cancellation_description
        uuid created_by FK
    }
    trip_vehicle_assignments {
        uuid id PK
        uuid trip_id FK
        uuid vehicle_id FK
        varchar status
        uuid assigned_by FK
        timestamptz assigned_at
        timestamptz unassigned_at
        varchar change_reason
    }
    trip_driver_assignments {
        uuid id PK
        uuid trip_id FK
        uuid driver_profile_id FK
        varchar duty_role
        varchar assignment_status
        uuid assigned_by FK
        timestamptz assigned_at
        timestamptz accepted_at
        varchar rejection_reason
    }
    trip_history_events {
        uuid id PK
        uuid trip_id FK
        varchar event_type
        timestamptz occurred_at
        uuid actor_user_id FK
        varchar description
    }
    trip_incidents {
        uuid id PK
        uuid trip_id FK
        uuid reported_by FK
        varchar incident_type
        varchar description
        varchar status
        timestamptz opened_at
        uuid assigned_to FK
        varchar planned_action
        varchar handling_note
        timestamptz started_at
        varchar actual_action
        varchar resolution_note
        uuid resolved_by FK
        timestamptz resolved_at
    }
    trip_seats {
        uuid id PK
        uuid trip_id FK
        varchar seat_code
        int row_no
        int column_no
    }
    bookings {
        uuid id PK
        uuid trip_id FK
        uuid customer_user_id FK
        varchar booking_code UK
        varchar contact_name
        varchar contact_phone
        varchar contact_email
        varchar status
        timestamptz hold_expires_at
        timestamptz confirmed_at
        timestamptz cancelled_at
        uuid cancelled_by FK
        varchar cancellation_reason
    }
    tickets {
        uuid id PK
        uuid booking_id FK
        uuid trip_seat_id FK
        varchar ticket_code UK
        varchar passenger_name
        varchar passenger_phone
        varchar pickup_address
        varchar dropoff_address
        bigint fare_amount
        varchar status
        varchar passenger_trip_status
        timestamptz boarded_at
        timestamptz completed_at
    }
    ticket_collections {
        uuid ticket_id PK,FK
        bigint collected_amount
        timestamptz collected_at
        uuid collected_by FK
    }

    trips ||--o{ trip_vehicle_assignments : "assigned_vehicle"
    trips ||--o{ trip_driver_assignments : "assigned_driver"
    trips ||--o{ trip_history_events : "audit_trail"
    trips ||--o{ trip_incidents : "has_incidents"
    trips ||--o{ trip_seats : "has_seats"
    trips ||--o{ bookings : "receives"
    bookings ||--|{ tickets : "issues"
    trip_seats ||--o{ tickets : "reserved_by"
    tickets ||--o| ticket_collections : "collected_via"
```

---

## 3. Ràng buộc chuẩn 4NF & Toàn vẹn dữ liệu (`V6`, `V7`)

1. **Chuẩn 4NF:**
   - Tách `company_member_roles` khỏi `company_members` để loại bỏ phụ thuộc đa trị (một thành viên có thể giữ đồng thời nhiều vai trò `COMPANY_ADMIN`, `DRIVER`).
   - Quan hệ `1–1` tại chỗ `vehicles` ↔ `seat_layouts` (`uk_seat_layouts_vehicle`) và `company_members` ↔ `driver_profiles` (`uk_driver_profiles_membership`).
   - Không lưu cột dẫn xuất dư thừa: `trips` không lưu `company_id` (lấy qua `route_id → routes.company_id`); `bookings` không lưu `company_id`, `total_amount` hay `payment_status`; `tickets` không lưu `trip_id`; `trip_seats` không lưu `status` (trạng thái trống/đã đặt suy ra trực tiếp từ bảng `tickets`, và 7 trạng thái tab `BookingViewStatus` tính nhất quán qua `BookingViewFilterStrategy`).
2. **Chống Double-Booking (Concurrency):**
   - Tầng Database (`V6`): `CREATE UNIQUE INDEX uk_tickets_active_seat ON tickets (trip_seat_id) WHERE status IN ('HOLDING', 'CONFIRMED');`
   - Tầng Application: Pessimistic Write Lock (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) trên `TripRepository.findPublishedTripByIdForUpdate(tripId)` kết hợp `expireHolds(tripId, now)` trước khi tạo vé.
3. **5 Trigger toàn vẹn (`V7__init_integrity_triggers.sql`):**
   - `trg_tickets_same_trip`: Đảm bảo `trip_seats.trip_id` của vé luôn trùng khớp `bookings.trip_id`.
   - `trg_trip_vehicle_same_company`: Đảm bảo xe phân công thuộc đúng `company_id` của tuyến chuyến xe.
   - `trg_trip_driver_same_company`: Đảm bảo `driver_profiles` phân công thuộc đúng `company_id` của tuyến chuyến xe.
   - `trg_trips_company_unique_code`: Đảm bảo `trip_code` (không phân biệt hoa thường) là duy nhất trên toàn nhà xe.
   - `trg_driver_profiles_single_company`: Đảm bảo thành viên có role `DRIVER` và mỗi `user_id` chỉ có tối đa 1 `driver_profiles` trên toàn hệ thống.
