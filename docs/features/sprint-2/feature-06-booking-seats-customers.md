# Feature 6: Đặt vé, Giữ chỗ chống Trùng ghế, Quản lý Đơn đặt & Khách hàng

- **Sprint:** Sprint 2 (Nghiệp vụ Đặt vé & Điều hành)
- **Mã công việc:** `2.1` (`2.1.1`, `2.1.2`, `2.1.3`, `2.1.4`)
- **Story Points:** 15 | **Thời gian:** 10/11 – 15/11
- **Phụ thuộc:** Feature 2 (`V6`, `V7`), Feature 4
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
3. Mỗi hành khách bắt buộc `passengerName`, `pickupAddress`, `dropoffAddress`, `seatId`; thông tin liên hệ bắt buộc `contactName`, `contactPhone`.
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
- Nếu `status == HOLDING` và `hold_expires_at <= now` → chuyển `Booking` và `Tickets` sang `EXPIRED` (commit với `noRollbackFor = ResponseStatusException.class`) và trả `409 Conflict`.
- Idempotent: nếu đã `CONFIRMED` → trả về `BookingResponse` hiện tại.
- Nếu đang `HOLDING` còn hạn → chuyển `Booking` và toàn bộ `Tickets` sang `CONFIRMED`, ghi `confirmed_at = now`.

### 3.3. Hủy đơn đặt vé (Khách & Admin)
- Không hủy được đơn đã `EXPIRED` (`409`); idempotent nếu đã `CANCELLED`.
- Admin hủy đơn bắt buộc truyền `reason` (không rỗng, ≤ 500 ký tự); lưu `cancelled_by = currentUser`, `cancelled_at = now`, `cancellation_reason`.
- Chuyển đồng loạt `Booking` và `Tickets` sang `CANCELLED` → Partial Unique Index tự động giải phóng ghế cho khách khác đặt ngay.

### 3.4. Quy tắc tính 7 tab `BookingViewStatus` (Strategy Pattern)
- `HOLDING`: `booking.status = HOLDING` và `hold_expires_at > now`.
- `EXPIRED`: `booking.status = EXPIRED` hoặc (`booking.status = HOLDING` và `hold_expires_at <= now`).
- `CANCELLED`: `booking.status = CANCELLED`.
- `BOOKED`: `booking.status = CONFIRMED` và vé đang `WAITING_PICKUP`.
- `PICKED_UP`: `booking.status = CONFIRMED` và có vé `PICKED_UP`.
- `COMPLETED`: `booking.status = CONFIRMED` và toàn bộ vé đã `DROPPED_OFF` (hoặc chuyến `COMPLETED`).
- `NO_SHOW`: `booking.status = CONFIRMED` và vé `NO_SHOW`.

---

## 4. Test Cases bắt buộc

- [ ] Đặt 2 ghế hợp lệ → tạo 1 `Booking (HOLDING)` + 2 `Tickets (HOLDING)`, `hold_expires_at = now + 5p`, `quotedTotalAmount = 2 * fareAmount`.
- [ ] **Concurrency Test (Double-Booking):** 2 thread đồng thời gọi `POST /me/bookings` cho cùng 1 ghế → đúng 1 thread trả `200`, 1 thread trả `409 Conflict`.
- [ ] Giữ chỗ quá 5 phút rồi gọi `/confirm` → trả `409` và trạng thái trong DB chuyển thành `EXPIRED`, ghế mở bán lại cho người khác.
- [ ] Khách hủy đơn `CONFIRMED` → ghế trở về `available = true` trên `GET /trips/{id}?includeSeats=true`.
- [ ] Admin hãng A gọi `GET /bus-companies/{companyB}/bookings` → bị chặn `403`.
