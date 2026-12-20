# Feature 04: Quản lý Xe, Sơ đồ ghế, Giấy tờ, Tài xế, Phân công & Điều hành Tài xế

- **Sprint:** Sprint 2 (Nghiệp vụ Đặt vé & Điều hành)
- **Mã công việc:** `2.2` (`2.2.1`, `2.2.2`, `2.2.3`, `2.2.4`)
- **Story Points:** 15 | **Thời gian:** 16/11 – 20/11
- **Phụ thuộc:** Database (`1.2` — `V2`, `V4`, `V5`, `V6`, `V7`), Feature 02, Feature 03
- **Frontend tích hợp:** `ViVuViet-frontend-admin` (`/xe`, `/tai-xe`, `/chuyen`), `ViVuViet-frontend-driver` (`/lich-chay`, `/chuyen`, `/dieu-hanh`, `/xe`, `/ho-so`)

---

## 1. Đầu việc Backend cần code

- **Entities:** `Vehicle` (`vehicles`), `VehicleDocument` (`vehicle_documents`), `SeatLayout` (`seat_layouts`), `SeatLayoutSeat` (`seat_layout_seats`), `DriverProfile` (`driver_profiles` đã gộp GPLX + `employee_code`), `TripVehicleAssignment` (`trip_vehicle_assignments`), `TripDriverAssignment` (`trip_driver_assignments`), `TripIncident` (`trip_incidents`).
- **Repositories:** `VehicleRepository`, `VehicleDocumentRepository`, `SeatLayoutRepository`, `SeatLayoutSeatRepository`, `DriverProfileRepository`, `TripVehicleAssignmentRepository` (có query kiểm tra trùng lịch xe), `TripDriverAssignmentRepository` (có query kiểm tra trùng lịch tài xế), `TripIncidentRepository`.
- **Services & Controllers:**
  - `CompanyVehicleController` (`GET/POST/PATCH/DELETE .../vehicles`, `GET .../vehicles/{id}`, `PUT .../seats`, `PUT .../documents/{type}`)
  - `CompanyDriverController` (`GET/POST/PATCH .../drivers`, `GET .../drivers/{id}`, `PATCH .../status`, `POST .../reset-password`)
  - `CompanyTripController` (`PUT /bus-companies/{id}/trips/{tripId}/assignment`)
  - `DriverController` (`/me/driver-profile`, `/me/driver-trips`, `/me/driver-trips/{id}`, `/accept`, `/reject`, `/assignment-status`, `/status`, `/passengers/{ticketId}/status`, `/passengers/{ticketId}/collect-payment`, `/incidents`, `/me/driver-vehicle`)

---

## 2. Hợp đồng API (Tối ưu 1 API / màn hình)

### 2.1. Quản trị Xe & Tài xế (`ViVuViet-frontend-admin`)
| Method & Path | Mục đích | Điểm tối ưu |
|---|---|---|
| `GET /bus-companies/{id}/vehicles` | Danh sách xe (`q`, `status`) | Trả `{ items, summary: { total, active, maintenance, retired, capacities[] } }` (**2 API → 1 API**) |
| `GET /bus-companies/{id}/vehicles/{vehicleId}` | Chi tiết xe | **Gộp 3 API → 1 API:** trả `vehicle + seatLayout + documents[]` |
| `POST / PATCH / DELETE .../vehicles` | Tạo / sửa / xóa xe | Tự **upsert** `inspectionExpiresOn` sang `vehicle_documents (INSPECTION)` |
| `PUT .../vehicles/{vehicleId}/seats` | Cấu hình sơ đồ ghế | Cập nhật tại chỗ, 0 bản ghi mồ côi |
| `PUT .../vehicles/{vehicleId}/documents/{type}` | Upsert 1 trong 4 loại giấy tờ | Trả kèm trạng thái hiệu lực (`VALID/EXPIRED/NOT_YET_VALID/UNKNOWN`) |
| `GET /bus-companies/{id}/drivers` | Danh sách tài xế (`search`, `status`, `page`, `size`) | Trả kèm `tripCount30Days` (**1 API**) |
| `GET /bus-companies/{id}/drivers/{driverId}` | Chi tiết tài xế | **Gộp 2 API → 1 API:** trả `driver + recentTrips` |
| `POST / PATCH .../drivers`, `PATCH .../status`, `POST .../reset-password` | Tạo / sửa / khóa / reset MK tài xế | Sinh `temporaryPassword` 1 lần; reset MK thu hồi mọi session |
| `PUT /bus-companies/{id}/trips/{tripId}/assignment` | Gán / đổi xe & tài xế (`vehicleId`, `driverId = users.id`) | Tự map sang `trip_vehicle_assignments` + `trip_driver_assignments` |

### 2.2. App Tài xế (`ViVuViet-frontend-driver`)
| Method & Path | Mục đích | Điểm tối ưu |
|---|---|---|
| `GET /me/driver-trips` | Lịch chạy tuần (`from`, `to`, `status`) | **1 API** (kèm `vehicle`, `assignmentStatus`, `passengerCount`) |
| `GET /me/driver-trips/{tripId}` | Chi tiết & màn điều hành chuyến | **1 API** (kèm `passengers[]`, `expectedRevenue`, `distanceKm`, `durationMinutes`) |
| `POST .../accept`, `POST .../reject` | Nhận / từ chối lệnh (`reason`) | Bắn Observer event `ACCEPTED` / `REJECTED` |
| `PATCH .../assignment-status` | Chuyển `PREPARING` / `ARRIVED` | Chỉ trước khi xuất bến |
| `PATCH .../status` | Xuất bến (`IN_PROGRESS`) / Hoàn thành (`COMPLETED`) | Ghi `actual_departure_at` / `actual_arrival_at`, bắn Observer event |
| `PATCH .../passengers/{ticketId}/status` | Đón (`PICKED_UP`) / Trả (`DROPPED_OFF`) / Vắng (`NO_SHOW`) | Ghi `boarded_at` / `completed_at` |
| `POST .../passengers/{ticketId}/collect-payment` | Xác nhận thu tiền mặt (`collectedAmount`) | Ghi vào `ticket_collections` đúng 1 lần |
| `POST .../incidents` | Báo sự cố dọc đường (`type`, `description`) | Hỗ trợ cả `PASSENGER_NO_SHOW` |
| `GET /me/driver-vehicle` | Màn Xe của tài xế | **Gộp 3 API → 1 API:** trả `{ vehicle, documents[], recentTrips[] }` |
| `GET / PATCH /me/driver-profile` | Xem & tự sửa `employeeCode` | Cấm tài xế tự sửa GPLX (`403`) |

---

## 3. Quy tắc nghiệp vụ (Business Rules)

### 3.1. Xe, Sơ đồ ghế & Giấy tờ xe
1. Biển số chuẩn hóa (`plate_normalized`: bỏ dấu gạch/khoảng trắng, in hoa), duy nhất trong phạm vi nhà xe.
2. **1 nguồn sự thật cho hạn đăng kiểm:** Nếu `CreateVehicle` / `UpdateVehicle` gửi `inspectionExpiresOn`, Backend tự upsert `vehicle_documents (document_type = 'INSPECTION', expires_on = ...)`; khi trả `VehicleResponse` thì `LEFT JOIN` đọc ngược ra.
3. **Sơ đồ ghế (`seat_layouts` + `seat_layout_seats`):**
   - Không cấu hình ghế cho xe `RETIRED`.
   - `rowNo >= 1`, `columnNo >= 1`; không trùng `seatCode` và không trùng `(rowNo, columnNo)`.
   - Cập nhật trên đúng `seat_layouts` duy nhất của xe (`vehicle_id UNIQUE`) → xóa sạch ghế cũ, ghi ghế mới, cập nhật `vehicles.passenger_capacity = seats.size()`.
4. **Giấy tờ xe (`vehicle_documents`):** 4 loại `REGISTRATION`, `INSPECTION`, `LIABILITY_INSURANCE`, `PHYSICAL_DAMAGE_INSURANCE`; `expiresOn >= issuedOn`; trạng thái động: `UNKNOWN` (null `expiresOn`), `NOT_YET_VALID` (`issuedOn > today`), `EXPIRED` (`expiresOn < today`), `VALID` (còn lại).
5. **Xóa xe:** Cấm xóa nếu xe đã xuất hiện trong `trip_vehicle_assignments` → trả `409`, yêu cầu chuyển `RETIRED`.

### 3.2. Tài xế (1 tài xế – 1 nhà xe)
1. **Ràng buộc 1 hãng duy nhất:** Trigger `trg_driver_profiles_single_company` chặn 1 `user_id` có 2 `driver_profiles` ở 2 nhà xe khác nhau, và bắt buộc membership phải có role `DRIVER`.
2. **GPLX:** `licenseNumber` bắt buộc và duy nhất toàn hệ thống (`uk_driver_profiles_license_number`); `licenseClass ∈ {B1, B2, C1, C, D1, D2, E}`.
3. **Tạo tài xế & Reset mật khẩu:** Sinh mật khẩu tạm bằng `SecureRandom`, hash BCrypt, chỉ trả plaintext 1 lần. Khi reset mật khẩu → cập nhật `users.password_reset_at/note` và thu hồi ngay toàn bộ `auth_sessions` của tài xế.
4. **Khóa / Mở khóa:** `ACTIVE ↔ ACTIVE`, `LOCKED ↔ SUSPENDED`. Không cho mở khóa nếu `users.account_status != ACTIVE` hoặc `company_members.status != ACTIVE`.

### 3.3. Phân công chuyến (4NF — Tách xe & tài xế)
1. Không phân công cho chuyến `COMPLETED` hoặc `CANCELLED`.
2. Kiểm tra xe `ACTIVE` thuộc hãng; tài xế `ACTIVE` thuộc hãng; **không trùng khoảng thời gian `[departureAt, expectedArrivalAt]`** với chuyến `SCHEDULED / IN_PROGRESS` khác của cùng xe hoặc cùng tài xế (kiểm tra đồng bộ ở cả 3 bước: `PUT assignment`, `PATCH` dời giờ chuyến nháp đã phân công, và `POST publish`).
3. **Giữ 100% lịch sử thay thế:** Khi đổi xe → dòng `ACTIVE` cũ trong `trip_vehicle_assignments` chuyển `REPLACED` (`unassigned_at = now`), tạo dòng `ACTIVE` mới. Khi đổi tài xế `PRIMARY` → dòng hiệu lực cũ trong `trip_driver_assignments` chuyển `REPLACED`, tạo dòng mới `ASSIGNED`.
4. **Bảo vệ ghế đã bán khi đổi xe:** Nếu chuyến đã có `bookings`, chỉ cho đổi sang xe mới có **sơ đồ ghế giống hệt** (cùng tập `seatCode`, `rowNo`, `columnNo`); nếu khác → trả `409 Conflict`.

### 3.4. Vận hành của Tài xế (`ViVuViet-frontend-driver`)
1. **Nhận / Từ chối:** Chỉ khi `trip.status == SCHEDULED` và `assignment_status == ASSIGNED`; từ chối bắt buộc có `reason`.
2. **Chuẩn bị:** Chỉ khi `trip.status == SCHEDULED`, chuyển tuần tự `ACCEPTED → PREPARING → ARRIVED`.
3. **Tiến độ chuyến:** `SCHEDULED → IN_PROGRESS` (chỉ cho phép xuất bến trước `departureAt` tối đa `app.trip.max-early-departure-minutes` phút, mặc định `60` phút; nếu sớm hơn trả `409 Conflict`; ghi `actual_departure_at`) → `COMPLETED` (ghi `actual_arrival_at >= actual_departure_at`; `actualAt <= now + 1 phút`). Lưu ý: khi `trip.status == COMPLETED`, DTO vẫn trả `assignmentStatus = "COMPLETED"` cho FE tương thích.
4. **Đón/trả khách:** Chỉ khi `trip.status == IN_PROGRESS` và `ticket.status == CONFIRMED`. Luồng hợp lệ: `WAITING_PICKUP → PICKED_UP | NO_SHOW`; `PICKED_UP → DROPPED_OFF`.
5. **Thu tiền mặt (`ticket_collections`):** `collectedAmount > 0`; chỉ thu trên vé `CONFIRMED` của chuyến `SCHEDULED / IN_PROGRESS / COMPLETED`. Mỗi vé chỉ ghi **1 biên nhận duy nhất** (gọi lặp cùng số tiền → trả lại kết quả cũ; gọi khác số tiền → `409 Conflict`).
6. **Hồ sơ tài xế:** Tài xế chỉ được tự sửa `employeeCode`; gửi `licenseNumber / licenseClass / licenseExpiresOn` → `403 Forbidden`.

---

## 4. User Flow

### `UC-13`: Quản lý Xe, Sơ đồ ghế, Giấy tờ & Tài xế (`.../vehicles`, `.../drivers`)
- **Happy Path:**
  1. Admin tạo xe (tự động upsert giấy tờ `INSPECTION` nếu gửi `inspectionExpiresOn`), cấu hình sơ đồ ghế 1 tầng tại chỗ trên `seat_layouts`, cập nhật đủ 4 loại giấy tờ (`BR-21`).
  2. Admin tạo tài xế mới → sinh mật khẩu tạm `SecureRandom` trả 1 lần duy nhất (`BR-22`), khóa/mở khóa hoặc đặt lại mật khẩu (tự thu hồi toàn bộ `auth_sessions`).
- **Edge Cases:**
  - Trùng biển số chuẩn hóa (`plate_normalized`) trong hãng, cấu hình ghế cho xe `RETIRED`, trùng `seatCode` hoặc `(rowNo, columnNo)` → `400`/`409`.
  - Ngày hết hạn giấy tờ `expiresOn < issuedOn` → `400 Bad Request`.
  - Xóa xe đã từng được phân công chuyến → chặn `409` (hướng dẫn chuyển `RETIRED`).
  - Trùng SĐT, email, `licenseNumber` khi tạo tài xế, hoặc 1 user có > 1 `driver_profiles` → chặn `409` (`BR-13`).

### `UC-14`: Phân công Xe & Tài xế (`PUT .../trips/{tripId}/assignment`)
- **Happy Path:**
  1. Admin chọn xe `ACTIVE` và tài xế `ACTIVE` cùng hãng không trùng khung giờ `[departureAt, expectedArrivalAt]` (`BR-23`).
  2. Hệ thống đánh dấu phân công cũ (nếu có) sang `REPLACED`, lưu phân công mới vào 2 bảng 4NF và bắn Observer `ASSIGNED`.
- **Edge Cases:**
  - Phân công cho chuyến đã `COMPLETED`/`CANCELLED` → `409 Conflict`.
  - Xe hoặc tài xế bị trùng lịch với chuyến `SCHEDULED`/`IN_PROGRESS` khác → `409 Conflict`.
  - Đổi sang xe có sơ đồ ghế khác khi chuyến đã có `bookings` → `409 Conflict`.

### `UC-08`, `UC-09`, `UC-10`, `UC-11`: Vận hành của Tài xế (`GET/POST/PATCH /me/driver-*`)
- **Happy Path:**
  1. Tài xế xem danh sách chuyến (`/me/driver-trips`) và thông tin xe + giấy tờ (`/me/driver-vehicle`).
  2. Tài xế chấp nhận phân công (`ASSIGNED → ACCEPTED`), cập nhật chuẩn bị (`PREPARING → ARRIVED`) (`BR-14`).
  3. Tài xế bấm Khởi hành (`SCHEDULED → IN_PROGRESS`), điểm danh khách (`WAITING_PICKUP → PICKED_UP → DROPPED_OFF`), xác nhận thu tiền mặt (`ticket_collections`), báo sự cố nếu phát sinh (`OPEN`), và Hoàn thành chuyến (`IN_PROGRESS → COMPLETED`) (`BR-15`..`BR-18`).
- **Edge Cases:**
  - Tài xế tự sửa thông tin GPLX (`licenseNumber/Class/ExpiresOn`) qua `/me/driver-profile` → `403 Forbidden` (`BR-13`).
  - Từ chối phân công thiếu `reason`, hoặc nhận/từ chối khi không ở trạng thái `ASSIGNED` → `400`/`409`.
  - Khởi hành sớm quá 60 phút, `actualAt > now + 1p`, hoặc `actual_arrival_at < actual_departure_at` → `400`/`409`.
  - Thu tiền mặt lặp lại **cùng số tiền** → idempotent `200`; gọi lặp **khác số tiền** → `409 Conflict` (`BR-17`).
  - Điểm danh hành khách khi chuyến chưa `IN_PROGRESS` hoặc báo sự cố trên chuyến không được phân công → `403`/`409`.

---

## 5. Acceptance Criteria

- [ ] Cấu hình sơ đồ ghế 2 lần liên tiếp cho 1 xe → trong DB chỉ có đúng 1 `seat_layouts` (không sinh rác mồ côi).
- [ ] Tạo xe có `inspectionExpiresOn` → tự động tạo bản ghi `vehicle_documents (INSPECTION)` và trả khớp trên cả 2 API.
- [ ] Phân công 1 xe hoặc 1 tài xế cho 2 chuyến trùng khung giờ → trả `409 Conflict`.
- [ ] Tài xế từ chối (`REJECTED`), Admin phân tài xế mới → DB lưu đủ cả 2 bản ghi lịch sử trong `trip_driver_assignments`.
- [ ] Tài xế thu tiền mặt vé 180.000đ lần 1 → thành công; gọi lại 180.000đ → idempotent `200`; gọi lại 150.000đ → `409 Conflict`.
- [ ] Tài xế thử sửa `licenseNumber` qua `PATCH /me/driver-profile` → `403 Forbidden`.
