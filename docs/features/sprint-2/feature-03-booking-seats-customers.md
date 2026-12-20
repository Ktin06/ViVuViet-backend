# Feature 03: Đặt vé, Giữ chỗ chống Trùng ghế, Quản lý Đơn đặt & Khách hàng

- **Sprint:** Sprint 2 (Nghiệp vụ Đặt vé & Điều hành)
- **Mã công việc:** `2.1` (`2.1.1`, `2.1.2`, `2.1.3`, `2.1.4`)
- **Story Points:** 15 | **Thời gian:** 10/11 – 15/11
- **Phụ thuộc:** Database (`1.2` — `V6`, `V7`), Feature 02
- **Frontend tích hợp:** `ViVuViet-frontend-user` (`/chi-tiet-chuyen`, `/dat-cho-thanh-cong`, `/chuyen-cua-toi`), `ViVuViet-frontend-admin` (`/don-dat`, `/khach-hang`)

---

## 1. Đầu việc Backend cần code

- **Entities:** `TripSeat` (`trip_seats`), `Booking` (`bookings`), `Ticket` (`tickets`), `TicketCollection` (`ticket_collections`).
- **Strategy Pattern (2 nhóm chiến lược):**
  1. **`FarePricingStrategy`:** Interface tính giá vé theo chính sách (`TripFarePricingStrategy` dùng `trips.fare_amount`, dễ mở rộng `HolidaySurchargeFareStrategy` / `WeekendFareStrategy` không sửa `BookingServiceImpl`).
  2. **`BookingViewFilterStrategy`:** 7 strategy ứng với 7 tab `BookingViewStatus` (`BOOKED`, `PICKED_UP`, `COMPLETED`, `NO_SHOW`, `CANCELLED`, `HOLDING`, `EXPIRED`) trả về `Specification<Booking>` tương ứng, loại bỏ chuỗi `switch` dài.
- **Repositories:** `TripSeatRepository`, `BookingRepository` (có `PESSIMISTIC_WRITE`, `JpaSpecificationExecutor`), `TicketRepository`, `TicketCollectionRepository`.
- **Services & Controllers:**
  - `CustomerBookingController` (`POST /me/bookings`, `GET /me/bookings`, `GET /me/bookings/{id}`, `POST .../confirm`, `POST .../cancel`)
  - `CompanyBookingController` (`GET /bus-companies/{companyId}/bookings` gộp `page + statusCounts + statistics`, `GET .../bookings/{id}`, `POST .../bookings/{id}/cancel`)
  - `CompanyCustomerController` (`GET /bus-companies/{companyId}/customers`, `GET .../customers/{customerId}`)

---

## 2. Hợp đồng API (Tối ưu 1 API / màn hình)

| Method & Path | Mục đích | Điểm tối ưu |
|---|---|---|
| `POST /me/bookings` | Tạo đơn giữ chỗ 5 phút | Trả trọn `BookingResponse` (`trip` + `tickets[]` + `quotedTotalAmount`) |
| `POST /me/bookings/{id}/confirm` | Xác nhận giữ chỗ | Idempotent; trả `BookingResponse` |
| `POST /me/bookings/{id}/cancel` | Khách tự hủy đơn | Giải phóng ghế ngay; trả `BookingResponse` |
| `GET /me/bookings` | Lịch sử đặt vé của khách (`status`, `routeId`, `q`, `page`, `size`) | `PageResponse<BookingResponse>` (**1 API**) |
| `GET /me/bookings/{id}` | Chi tiết vé điện tử | Trả `BookingResponse` (**1 API**) |
| `GET /bus-companies/{id}/bookings` | Quản lý đơn toàn hãng (`viewStatus`, `routeId`, `tripId`, `customerId`, `fromDate`/`toDate`, `departureFrom`/`departureTo`, `q`, `page`, `size`) | **Gộp 3 API → 1 API:** trả `{ page, statusCounts (7 tab theo bộ lọc nền), statistics (hôm nay) }` |
| `GET /bus-companies/{id}/bookings/{bookingId}` | Chi tiết đơn Admin | Trả trọn `trip`, `tickets[]` (kèm `ticket_collections`), `assignment`, `history[]` (**1 API**) |
| `POST /bus-companies/{id}/bookings/{bookingId}/cancel` | Admin hủy đơn (`reason` bắt buộc) | Lưu `cancelled_by` + `cancellation_reason` |
| `GET /bus-companies/{id}/customers` | Danh sách khách của hãng | Trả kèm `bookingCount`, `lastBookingAt` (**1 API**) |
| `GET /bus-companies/{id}/customers/{customerId}` | Chi tiết khách + lịch sử booking tại hãng | **1 API** |

---

## 3. Quy tắc nghiệp vụ (Business Rules)

### 3.1. Tạo đơn giữ chỗ (`POST /me/bookings`)
1. Bắt buộc đăng nhập (`customer_user_id` lấy từ JWT).
2. Số hành khách: **1 ≤ `passengers.size()` ≤ 8**; không chọn trùng `seatId` trong cùng 1 đơn.
3. Mỗi hành khách bắt buộc `passengerName`, `pickupAddress`, `dropoffAddress`, `seatId` (`passengerPhone` nếu có phải đạt 9–15 chữ số); thông tin liên hệ bắt buộc `contactName`, `contactPhone` (chuẩn hóa đạt 9–15 chữ số; sai định dạng trả `400 Bad Request`).
4. **Luồng Transaction chống bán trùng ghế (2 lớp bảo vệ):**
   - **Lớp 1 (Application Lock):** Khóa `Trip` bằng `PESSIMISTIC_WRITE`, xác minh chuyến đang `SCHEDULED + OPEN`, hãng `ACTIVE`, `bookingCutoffAt > now`, `departureAt > now`.
   - Chạy `expireHolds(tripId, now)`: chuyển toàn bộ đơn `HOLDING` có `hold_expires_at <= now` (cùng vé con) sang `EXPIRED`.
   - Xác minh mọi `seatId` thuộc đúng `tripId` và không có vé nào mang `status IN (HOLDING, CONFIRMED)`. Nếu có dù chỉ 1 ghế bận → rollback toàn bộ, trả `409 Conflict`.
   - Tính giá từ `FarePricingStrategy` (không tin giá từ client), lưu vào `tickets.fare_amount`.
   - Sinh `bookingCode` (`BK` + 12 hex) và `ticketCode` (`TK` + 12 hex), set `hold_expires_at = now + 5 phút`, lưu `Booking` và `Tickets` trạng thái `HOLDING`.
   - **Lớp 2 (Database Constraint):** Partial Unique Index `uk_tickets_active_seat ON tickets (trip_seat_id) WHERE status IN ('HOLDING', 'CONFIRMED')` và Trigger `trg_tickets_same_trip` chặn tuyệt đối double-booking và chọn nhầm ghế chuyến khác.
5. `quotedTotalAmount` ở Response được tính động từ `SUM(tickets.fare_amount)`, `currency` lấy từ `trips.currency` (không lưu cột dẫn xuất trong `bookings`).

### 3.2. Xác nhận giữ chỗ (`POST /me/bookings/{id}/confirm`)
- Chỉ chủ sở hữu (`customer_user_id == currentUser.id`) mới được xác nhận.
- Khóa dòng `Booking` (`PESSIMISTIC_WRITE`).
- Idempotent: nếu đã `CONFIRMED` → trả về `BookingResponse` hiện tại.
- Chặn `409 Conflict` nếu chuyến xe đã xuất bến hoặc không còn ở trạng thái `SCHEDULED + OPEN`.
- Nếu `status == HOLDING` và `hold_expires_at <= now` → chuyển `Booking` và `Tickets` sang `EXPIRED` (commit với `noRollbackFor = ApplicationException.class`) và trả `409 Conflict`.
- Nếu đang `HOLDING` còn hạn trên chuyến `SCHEDULED + OPEN` → chuyển `Booking` và toàn bộ `Tickets` sang `CONFIRMED`, ghi `confirmed_at = now`.

### 3.3. Hủy đơn đặt vé (Khách & Admin)
- Không hủy được đơn đã `EXPIRED` (`409`); idempotent nếu đã `CANCELLED`.
- Lý do hủy (`reason`) của cả Khách lẫn Admin tối đa 500 ký tự (`400 Bad Request` nếu vượt); Admin hủy đơn bắt buộc truyền `reason` không rỗng.
- Chặn hủy đơn (`409 Conflict`) khi chuyến xe đã xuất bến/hoàn thành (`IN_PROGRESS`, `COMPLETED`, `actual_departure_at != null`) hoặc hành khách đã lên xe (`PICKED_UP`, `DROPPED_OFF`).
- Chặn Khách tự hủy (`409 Conflict`) khi đơn đã thu tiền mặt (`ticket_collections`); Admin vẫn được phép hủy trước giờ xuất bến để xử lý hoàn tiền.
- Chuyển đồng loạt `Booking` và `Tickets` sang `CANCELLED` → Partial Unique Index tự động giải phóng ghế cho khách khác đặt ngay. API phía Khách hàng không lộ UUID nội bộ (`cancelledBy`, `collectedBy`).

### 3.4. Quy tắc tính 7 tab `BookingViewStatus` (Strategy Pattern)
- `HOLDING`: `booking.status = HOLDING` và `hold_expires_at > now`.
- `EXPIRED`: `booking.status = EXPIRED` hoặc (`booking.status = HOLDING` và `hold_expires_at <= now`).
- `CANCELLED`: `booking.status = CANCELLED`.
- `BOOKED`: `booking.status = CONFIRMED` và vé đang `WAITING_PICKUP`.
- `PICKED_UP`: `booking.status = CONFIRMED` và có vé `PICKED_UP`.
- `COMPLETED`: `booking.status = CONFIRMED` và toàn bộ vé đã `DROPPED_OFF` (hoặc chuyến `COMPLETED`).
- `NO_SHOW`: `booking.status = CONFIRMED` và vé `NO_SHOW`.

---

## 4. User Flow

### `UC-06`: Giữ chỗ 5 phút & Xác nhận đặt vé (`POST /me/bookings`, `POST /me/bookings/{id}/confirm`)
- **Happy Path:**
  1. Khách đã đăng nhập chọn 1–8 ghế trống, nhập thông tin liên hệ + từng hành khách và gửi `POST /me/bookings`.
  2. Hệ thống khóa `Trip` (`PESSIMISTIC_WRITE`), chạy `expireHolds`, kiểm tra tất cả ghế trống, tính giá qua `FarePricingStrategy` (`BR-09`, `BR-10`), tạo `Booking (HOLDING)` + `Tickets (HOLDING)` với `hold_expires_at = now + 5 phút`.
  3. Trong vòng 5 phút, khách gọi `POST /me/bookings/{id}/confirm` → hệ thống khóa `Booking`, chuyển đơn & vé sang `CONFIRMED`, ghi `confirmed_at = now` (`BR-11`).
- **Edge Cases:**
  - **Concurrency (Double-Booking):** 2 luồng đặt đồng thời cùng 1 ghế → đúng 1 luồng thành công (`200/201`), luồng còn lại nhận `409 Conflict` (nhờ `PESSIMISTIC_WRITE` + Partial Unique Index `uk_tickets_active_seat`), không giữ một phần.
  - Chọn > 8 hành khách, trùng `seatId` trong cùng request, hoặc `seatId` không thuộc chuyến → `400`/`409` (`BR-08`).
  - Xác nhận khi đã quá 5 phút (`hold_expires_at <= now`) → commit trạng thái `EXPIRED` cho đơn & vé (`noRollbackFor`), giải phóng ghế và trả `409 Conflict`.
  - Gọi `/confirm` lặp lại trên đơn đã `CONFIRMED` → idempotent trả về kết quả cũ.
  - User khác cố xác nhận đơn không phải của mình → `404`/`403`.

### `UC-07`: Xem lịch sử đặt vé & Hủy vé Khách hàng (`GET /me/bookings`, `POST /me/bookings/{id}/cancel`)
- **Happy Path:**
  1. Khách mở danh sách đơn (`GET /me/bookings`) và xem chi tiết vé điện tử (`GET /me/bookings/{id}`).
  2. Khách bấm hủy đơn đang `HOLDING`/`CONFIRMED` → hệ thống chuyển `Booking` & `Tickets` sang `CANCELLED`, ghế lập tức trở về `available = true` (`BR-12`).
- **Edge Cases:**
  - Hủy đơn đã `EXPIRED` → trả `409 Conflict`.
  - Hủy lại đơn đã `CANCELLED` → idempotent trả `200 OK`.

### `UC-15`: Quản lý Đơn đặt 7 tab & Khách hàng Admin (`GET /bus-companies/{id}/bookings`, `.../customers`)
- **Happy Path:**
  1. Admin mở màn Đơn đặt → `GET /bus-companies/{id}/bookings` trả gộp `{ page, statusCounts (7 tab), statistics }` trong 1 API (`BR-24`).
  2. Admin lọc theo `viewStatus`, `customerId` (từ màn Khách hàng), `departureFrom`/`departureTo`, `fromDate`/`toDate`, `routeId`, `tripId`, `q` → cả `page` và `statusCounts` đều lọc đồng bộ theo `baseSpec`.
  3. Admin hủy đơn kèm `reason` bắt buộc → ghi `cancelled_by`, `cancelled_at`, `cancellation_reason` và giải phóng ghế.
- **Edge Cases:**
  - Lọc theo `customerId` → chỉ hiển thị đơn và số đếm tab của đúng khách hàng đó trong hãng.
  - Đơn `HOLDING` đã quá `hold_expires_at` → Strategy tự động xếp vào tab `EXPIRED` thay vì `HOLDING`.
  - Admin hủy đơn bỏ trống `reason` hoặc quá 500 ký tự → `400 Bad Request`; hủy đơn `EXPIRED` → `409 Conflict`.
  - Admin hãng A gọi API đơn đặt/khách hàng của hãng B → `403 Forbidden` (`BR-04`).

---

## 5. Acceptance Criteria

- [ ] Đặt 2 ghế hợp lệ → tạo 1 `Booking (HOLDING)` + 2 `Tickets (HOLDING)`, `hold_expires_at = now + 5p`, `quotedTotalAmount = 2 * fareAmount`.
- [ ] **Concurrency Test (Double-Booking):** 2 thread đồng thời gọi `POST /me/bookings` cho cùng 1 ghế → đúng 1 thread trả `200`, 1 thread trả `409 Conflict`.
- [ ] Giữ chỗ quá 5 phút rồi gọi `/confirm` → trả `409` và trạng thái trong DB chuyển thành `EXPIRED`, ghế mở bán lại cho người khác.
- [ ] Khách hủy đơn `CONFIRMED` → ghế trở về `available = true` trên `GET /trips/{id}?includeSeats=true`.
- [ ] Admin hãng A gọi `GET /bus-companies/{companyB}/bookings` → bị chặn `403`.
