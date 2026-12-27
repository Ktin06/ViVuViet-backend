# Feature 02: Khu vực, Tuyến đường, Chuyến xe & Tìm kiếm Công khai

- **Sprint:** Sprint 1 (Nền tảng & Quản lý danh mục)
- **Mã công việc:** `1.4` (`1.4.1`, `1.4.2`, `1.4.3`)
- **Story Points:** 10 | **Thời gian:** 03/11 – 06/11
- **Phụ thuộc:** Database (`1.2` — `V3`, `V5`), Feature 01
- **Frontend tích hợp:** `ViVuViet-frontend-admin` (`/tuyen-duong`, `/chuyen`), `ViVuViet-frontend-user` (`/`, `/ket-qua-tim-chuyen`, `/chi-tiet-chuyen`)

---

## 1. Đầu việc Backend cần code

- **Entities:** `Area` (`areas`), `Route` (`routes`), `Trip` (`trips`), `TripHistoryEvent` (`trip_history_events`).
- **Observer Pattern (Lịch sử chuyến):**
  - `TripStateChangedEvent(Trip trip, TripHistoryEvent.EventType eventType, OffsetDateTime occurredAt, UserAccount actor, String description)`.
  - `TripHistoryEventListener` (`@EventListener`) tự động ghi bản ghi append-only vào `trip_history_events` mỗi khi Service gọi `applicationEventPublisher.publishEvent(...)`.
- **Repositories:** `AreaRepository`, `RouteRepository` (kèm projection đếm `tripCount`), `TripRepository` (kèm query tổng hợp `assignment` + `seatSummary` chống N+1), `TripHistoryEventRepository`.
- **Controllers & Services:**
  - `AreaController` (`GET /areas`)
  - `RouteController` (`GET/POST/PATCH /bus-companies/{companyId}/routes`)
  - `CompanyTripController` (`GET/POST/PATCH/DELETE /bus-companies/{companyId}/trips`, `GET .../trips/form-options`, `GET .../trips/{tripId}`, `POST .../publish`, `POST .../cancel`)
  - `PublicTripController` (`GET /trips`, `GET /trips/{tripId}?includeSeats=true`, `GET /trips/{tripId}/seats`)

---

## 2. Hợp đồng API (Tối ưu 1–2 API / màn hình)

| Method & Path | Mục đích | Điểm tối ưu |
|---|---|---|
| `GET /areas` | Danh mục tỉnh/huyện `ACTIVE` (`keyword`, `parentId`, `type`) | Cache toàn app |
| `GET /bus-companies/{id}/routes` | Danh sách tuyến của hãng | Trả sẵn `tripCount` trong 1 query `GROUP BY` |
| `POST / PATCH .../routes` | Tạo / sửa / tạm dừng tuyến | Validate điểm đi ≠ điểm đến |
| `GET /bus-companies/{id}/trips` | Danh sách chuyến quản trị (`date`, `status`, `routeId`, `assignmentStatus`) | **Gộp sẵn `assignment` + `seatSummary`** → giảm từ ~70 API xuống **1 API** |
| `GET /bus-companies/{id}/trips/form-options` | Nạp dropdown Tạo/Gán chuyến | Gộp `routes[] + vehicles[] + drivers[]` vào **1 API** |
| `GET /bus-companies/{id}/trips/{tripId}` | Chi tiết chuyến Admin (`TripDetailResponse`) | Trả trọn `seats`, `assignment`, `passengers[]`, `history[]`, `actions` (**1 API**) |
| `POST / PATCH / DELETE .../trips` | Tạo / sửa / xóa chuyến nháp | `fareAmount` mặc định lấy từ `route.baseFareAmount` |
| `POST .../trips/{tripId}/publish` | Mở bán chuyến | Snapshot `trip_seats` + chuyển `SCHEDULED/OPEN` |
| `POST .../trips/{tripId}/cancel` | Hủy chuyến (`reason`, `description?`) | Hủy đồng loạt toàn bộ booking/ticket còn hiệu lực |
| `GET /trips` | Tìm chuyến công khai (`origin_area_id`, `destination_area_id`, `departure_date`) | Trả kèm `availableSeats`, `totalSeats` (**1 API**) |
| `GET /trips/{tripId}?includeSeats=true` | Chi tiết chuyến + sơ đồ ghế khách hàng | Gộp `/trips/{id}` + `/trips/{id}/seats` thành **1 API** |

---

## 3. Quy tắc nghiệp vụ (Business Rules)

### 3.1. Khu vực & Tuyến đường
1. `areas`: chỉ trả `status = ACTIVE`; không cho phép `parent_id = id`.
2. `routes`:
   - `originAreaId != destinationAreaId`, cả 2 khu vực phải tồn tại và `ACTIVE`.
   - `code` chuẩn hóa in hoa, duy nhất trong phạm vi nhà xe (`uk_routes_company_code`).
   - `baseFareAmount > 0`, `distanceKm > 0`, `durationMinutes > 0`.
   - Không xóa vật lý tuyến; ngừng khai thác bằng `status = INACTIVE`.

### 3.2. Quản lý Chuyến xe (Admin)
1. **Tạo chuyến (`POST .../trips`):**
   - Tuyến phải thuộc nhà xe và đang `ACTIVE`.
   - `tripCode` chuẩn hóa in hoa, duy nhất trong toàn nhà xe (khóa thêm bằng Trigger `trg_trips_company_unique_code`).
   - `bookingCutoffAt` mặc định = `departureAt - 30 phút`. Bắt buộc `bookingCutoffAt < departureAt < expectedArrivalAt`.
   - `fareAmount`: nếu không gửi thì tự copy `route.baseFareAmount` (`> 0`). Khi trả `TripResponse`, map `baseFareAmount = trip.fareAmount`.
   - Khởi tạo `status = DRAFT`, `salesStatus = CLOSED`, `driverWage = request.driverWage ?? 0` (`>= 0`). Bắn Observer event `CREATED`.
2. **Sửa chuyến (`PATCH .../trips/{tripId}`):**
   - Chỉ cho sửa chuyến đang `DRAFT + CLOSED`.
   - Nếu đổi `departureAt` mà không gửi `expectedArrivalAt`/`bookingCutoffAt` → tự tịnh tiến theo độ lệch `Duration.between(oldDeparture, newDeparture)`.
   - Nếu chuyến nháp đã phân công xe/tài xế, khung giờ sau khi sửa không được chồng lấn với chuyến `SCHEDULED / IN_PROGRESS` khác của xe/tài xế đó (`409 Conflict`).
   - Gửi kèm `vehicleId`/`driverId` thì xét trùng lịch theo giờ mới với xe, tài xế **mới**, rồi lưu giờ và phân công trong cùng một transaction; lỗi ở bước nào cũng không lưu dở dang.
3. **Mở bán chuyến (`POST .../trips/{tripId}/publish`):**
   - Idempotent: đã `SCHEDULED + OPEN` thì hết hạn giữ chỗ quá hạn và trả về trạng thái kèm `availableSeats` / `seatSummary` thực tế hiện tại.
   - Chỉ mở bán từ `DRAFT + CLOSED`; bắt buộc `bookingCutoffAt > now`, `fareAmount > 0`, đã có `trip_vehicle_assignments (ACTIVE)` với xe `ACTIVE` đã cấu hình sơ đồ ghế khớp `passengerCapacity`, đã có `trip_driver_assignments (PRIMARY)` đang `ACTIVE`, và không chồng lấn lịch chạy với chuyến `SCHEDULED / IN_PROGRESS` khác của cùng xe hoặc tài xế (`409 Conflict`).
   - Snapshot ghế từ `seat_layout_seats` sang `trip_seats`, chuyển `SCHEDULED + OPEN`, bắn event `PUBLISHED`.
4. **Hủy chuyến (`POST .../trips/{tripId}/cancel`):**
   - Bắt buộc gửi body hợp lệ có `reason` không rỗng (≤ 500 ký tự; thiếu/rỗng trả `400 Bad Request`), tùy chọn `description` (≤ 2000 ký tự).
   - Idempotent nếu đã `CANCELLED`; chỉ hủy được khi `status IN (DRAFT, SCHEDULED)` và `actual_departure_at IS NULL`.
   - Khóa `Trip` và toàn bộ `Booking` liên quan: đơn `HOLDING` quá hạn chuyển `EXPIRED`, đơn `HOLDING`/`CONFIRMED` còn hạn chuyển `CANCELLED` (đồng bộ xuống toàn bộ `tickets`).
   - Set `status = CANCELLED`, `salesStatus = CLOSED`, `cancelled_at = now`, bắn event `CANCELLED`.
5. **Xóa chuyến (`DELETE .../trips/{tripId}`):**
   - Chỉ cho xóa chuyến `DRAFT + CLOSED` chưa có `bookings`, `tickets`, hay `trip_incidents`.

### 3.3. Tìm kiếm công khai (Khách hàng)
- `GET /trips` bắt buộc đủ điểm đi, điểm đến và ngày khởi hành (thiếu trả `400 Bad Request`), và **không trả trường nội bộ `driverWage`** trên cả `GET /trips` lẫn `GET /trips/{tripId}`.
- Chỉ trả chuyến thỏa mãn đồng thời: `status = SCHEDULED`, `sales_status = OPEN`, `bus_companies.status = ACTIVE`, `booking_cutoff_at > now`, và `departure_at` thuộc ngày `departure_date` (quy đổi theo `bus_companies.timezone`).
- Khi trả `seats[]`, chạy `expireHolds(tripId, now)` trước để giải phóng ghế hết hạn giữ 5 phút, và trả kèm `deck = 1`, `seatClass = "STANDARD"` cho `toSeatRows()` của `ViVuViet-frontend-user`.

---

## 4. User Flow

### `UC-04` & `UC-05`: Tra cứu khu vực, Tìm kiếm chuyến & Xem sơ đồ ghế công khai (`GET /areas`, `GET /trips/**`)
- **Happy Path:**
  1. Khách chọn điểm đi, điểm đến (từ `GET /areas` chỉ gồm khu vực `ACTIVE`) và ngày khởi hành.
  2. Hệ thống trả danh sách chuyến `SCHEDULED + OPEN` của hãng `ACTIVE` có `booking_cutoff_at > now` (`BR-06`).
  3. Khách bấm xem chi tiết chuyến (`GET /trips/{id}?includeSeats=true`) → hệ thống chạy `expireHolds` rồi trả sơ đồ ghế thời gian thực (`BR-07`).
- **Edge Cases:**
  - Từ khóa tìm kiếm chứa ký tự wildcard SQL LIKE (`%`, `_`, `!`) → được escape an toàn, không trả dư kết quả.
  - Chuyến đang `DRAFT`, `CANCELLED`, hãng bị khóa, hoặc đã qua `booking_cutoff_at` → bị loại khỏi danh sách công khai.
  - Ghế đang `HOLDING` nhưng đã quá 5 phút → tự động hết hạn sang `EXPIRED` và hiển thị `available = true`.

### `UC-12`: Quản lý Tuyến đường & Vòng đời Chuyến xe (`GET/POST/PATCH/DELETE .../routes`, `.../trips`)
- **Happy Path:**
  1. Admin tạo tuyến mới (`originAreaId != destinationAreaId`, `code` duy nhất, `baseFareAmount > 0`) → danh sách tuyến trả kèm `tripCount` (`BR-19`).
  2. Admin tạo chuyến nháp (`DRAFT + CLOSED`), gán xe có sơ đồ ghế khớp sức chứa và tài xế `PRIMARY`, sau đó bấm mở bán (`POST .../publish`) → snapshot `trip_seats`, chuyển `SCHEDULED + OPEN` và ghi Observer `TripHistoryEvent` (`BR-20`).
  3. Khi cần hủy chuyến chưa xuất bến (`POST .../cancel` kèm `reason`) → chuyển chuyến sang `CANCELLED + CLOSED`, tự động chuyển đơn/vé con sang `CANCELLED` (hoặc `EXPIRED` nếu hold đã quá hạn).
- **Edge Cases:**
  - Tạo tuyến có `originAreaId == destinationAreaId` hoặc khu vực không `ACTIVE` → `400`; trùng `code` trong hãng → `409`.
  - Tạo/sửa chuyến vi phạm `bookingCutoffAt < departureAt < expectedArrivalAt` → `400`.
  - Sửa hoặc xóa chuyến không còn `DRAFT + CLOSED`, hoặc xóa chuyến đã phát sinh `bookings`/`tickets`/`trip_incidents` → `409`.
  - Publish chuyến khi chưa gán xe/tài xế hoặc `bookingCutoffAt <= now` → `400`/`409` (gọi publish lại trên chuyến đã `SCHEDULED + OPEN` → idempotent `200`).
  - Hủy chuyến thiếu `reason` hoặc chuyến đã xuất bến (`actual_departure_at != null`) → `400`/`409`.
  - Admin hãng A thao tác trên tuyến/chuyến hãng B → `403 Forbidden` (`BR-04`).

---

## 5. Acceptance Criteria

- [ ] Tạo tuyến trùng `code` trong cùng hãng → `409`; trùng `originAreaId == destinationAreaId` → `400`.
- [ ] Tạo chuyến có `departureAt >= expectedArrivalAt` hoặc `bookingCutoffAt >= departureAt` → `400`.
- [ ] Publish chuyến chưa phân xe/tài xế → `400`; phân công xong publish → sinh đúng `N` dòng `trip_seats` và 1 dòng `PUBLISHED` trong `trip_history_events` qua Observer.
- [ ] Hủy chuyến đang có booking `CONFIRMED` → booking & tickets tự động chuyển `CANCELLED`.
- [ ] `GET /bus-companies/{id}/trips` trả đầy đủ `assignment` + `seatSummary` không phát sinh N+1 query (kiểm chứng bằng Hibernate `Statistics`).
