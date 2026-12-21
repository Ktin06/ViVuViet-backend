# Đặc Tả API Tối Ưu (1–2 API / Màn Hình) Cho Cả 3 Frontend (`ViVuViet-frontend-user`, `ViVuViet-frontend-admin`, `ViVuViet-frontend-driver`)

**Mục tiêu:** Tổng hợp đầy đủ toàn bộ các trường Request / Response mà cả **3 repo Frontend** (Khách hàng `ViVuViet-frontend-user`, Quản trị Nhà xe `ViVuViet-frontend-admin`, Tài xế `ViVuViet-frontend-driver`) đang cần, đồng thời **tái thiết kế gom API (BFF / Composite Read Endpoints)** sao cho **mỗi màn hình chỉ cần gọi tối đa 1–2 API** thay vì 3–70+ API như hiện tại, tương thích hoàn toàn với thiết kế Database chuẩn **4NF (22 bảng)**.

---

## 0. Quy ước giao tiếp chung (Envelope & Phân trang)

Cả 2 repo Frontend (`ViVuViet-frontend-user` và `ViVuViet-frontend-admin`) đều đang dùng chung quy ước:

- **Request Body (`POST / PUT / PATCH`):**
  ```json
  { "wsRequest": { ... } }
  ```
- **Response Envelope:**
  ```json
  { "code": 0, "message": "SUCCESS", "wsResponse": { ... } }
  ```
  - `code = 0`: Thành công (`SUCCESS`); `1`: Lỗi chung; `2`: Tài khoản bị khóa; `3`: Đã tồn tại; `4`: Dữ liệu không hợp lệ; `5`: Sai mật khẩu; `6`: Token không hợp lệ/hết hạn; `7`: Quá nhiều yêu cầu (`TOO_MANY_REQUESTS` — HTTP `429` khi đăng nhập sai quá ngưỡng, kèm header `Retry-After`). **Lỗi HTTP (v4):** `400` dữ liệu vào sai/rỗng (`@Valid`, `@Pattern` SĐT, thiếu query param bắt buộc, body hủy thiếu/`{}`/blank) · `404` không tìm thấy (hoặc không thuộc sở hữu) · `405` sai method · `415` sai Content-Type · `406` không chấp nhận được · `429` đăng nhập sai quá ngưỡng (code 7, `Retry-After: 900`) · `500` lỗi hệ thống (body `BaseResponse` chung, không lộ chi tiết). Mọi response 5xx có header `X-Request-Id` (echo từ client nếu gửi, ngược lại tự sinh) để đối chiếu log ERROR đã sanitize.
- **Giới hạn đăng nhập sai (`POST /auth/login`, F-14):** mỗi cặp `identifier` (không phân biệt hoa thường) + IP client (`X-Forwarded-For` phần đầu, nếu không có dùng `remoteAddr`) được sai tối đa **5 lần trong 15 phút** (`app.auth.login.max-failed`, `app.auth.login.lock-minutes`); đủ ngưỡng → khóa **15 phút**, mọi yêu cầu tiếp theo (kể cả đúng mật khẩu) trả `429` với body `BaseResponse` `code = 7` và header `Retry-After: 900`. Đăng nhập thành công reset bộ đếm. Gọi `/auth/register`, `/auth/refresh` không bị đếm.
- **Phân trang chuẩn (`PageResponse<T>`):**
  `{ content: T[], page: number (từ 0), size: number, totalElements: number, totalPages: number, first: boolean, last: boolean }`
- **Định dạng thời gian:** ISO-8601 có múi giờ (`TIMESTAMPTZ`, ví dụ `2026-12-10T08:00:00+07:00`). Ngày không kèm giờ dùng `yyyy-MM-dd`.

---

## 1. Bảng tổng hợp tối ưu số lượng API theo từng màn hình

| Ứng dụng | Màn hình | Số API cũ (Khi mở/lọc) | Số API tối ưu mới | Cách gộp tối ưu |
|---|---|---:|---:|---|
| **Khách hàng** | Đăng nhập (`/dang-nhap`) | 2 (`login` + `/me`) | **1 API** | `POST /auth/login` trả luôn `tokens` + `user` |
| **Khách hàng** | Trang chủ (`/`) | 1 (`GET /areas`) | **1 API** | Cache danh mục khu vực |
| **Khách hàng** | Kết quả tìm chuyến | 2 (`areas` + `trips`) | **1 API** | `GET /trips` (dùng cache `areas`) |
| **Khách hàng** | Chi tiết chuyến & chọn ghế | 2 (`trip` + `seats`) | **1 API** | `GET /trips/{id}?includeSeats=true` trả kèm `seats[]` |
| **Khách hàng** | Đặt chỗ thành công / Chuyến của tôi / Hồ sơ | 1 API / màn | **1 API** | Giữ gọn 1 endpoint |
| **Admin** | Đăng nhập Admin (`/(auth)`) | 3 (`login` + `/me` + `/me/companies`) | **1 API** | `POST /auth/login` trả luôn `tokens` + `user` + `companies[]` |
| **Admin** | **Tổng quan (`/tong-quan`)** | **6 API** song song | **1 API** | Gộp thành `GET .../dashboard/overview` |
| **Admin** | **Quản lý Chuyến (`/chuyen`)** | **`4 + 2N + M` (~70+ API)** | **1–2 API** | `GET .../trips` trả sẵn `assignment` + `seatSummary`; thêm 1 API `options` (route/vehicle/driver) nếu mở modal tạo/gán |
| **Admin** | **Quản lý Đơn đặt (`/don-dat`)** | **3 API** mỗi lần lọc | **1 API** | `GET .../bookings` trả kèm `statusCounts` + `statistics` |
| **Admin** | **Quản lý Tuyến (`/tuyen-duong`)** | 2 (`routes` + `areas`) | **1–2 API** | `GET .../routes` (kèm `tripCount`) + cache `GET /areas` |
| **Admin** | **Quản lý Xe (`/xe`)** | **2 API** trùng + gọi riêng docs/seats | **1 API** | `GET .../vehicles` trả `{ items, summary }`; mở chi tiết gọi 1 API `GET .../vehicles/{id}` kèm `seatLayout` + `documents[]` |
| **Admin** | **Quản lý Tài xế (`/tai-xe`)** | 1 + 2 khi mở chi tiết | **1 API** | `GET .../drivers` (list) và `GET .../drivers/{id}` (trả kèm `recentTrips[]`) |
| **Admin** | **Quản lý Khách hàng (`/khach-hang`)** | 1 + 1 | **1 API** | `GET .../customers` (list) và `GET .../customers/{id}` (kèm `bookings[]`) |
| **Admin** | **Doanh thu (`/doanh-thu`)** | **3 API** song song | **1 API** | Gộp thành `GET .../reports/revenue/overview` |
| **Tài xế** | Đăng nhập (`/dang-nhap`) | 2 (`login` + `/me`) | **1 API** | `POST /auth/login` trả luôn `tokens` + `user` |
| **Tài xế** | Lịch chạy (`/lich-chay`) | 1 (`GET /me/driver-trips`) | **1 API** | Giữ 1 API (kèm `vehicle` + `passengerCount`) |
| **Tài xế** | Chi tiết chuyến (`/chuyen`) & Điều hành (`/dieu-hanh`) | 1 (`GET /me/driver-trips/{id}`) | **1 API** | Giữ 1 API (trả đầy đủ `trip`, `vehicle`, `passengers[]`) |
| **Tài xế** | **Xe được giao (`/xe`)** | **3 API** song song (`vehicle` + `documents` + `recent-trips`) | **1 API** | `GET /me/driver-vehicle` trả gộp `{ vehicle, documents[], recentTrips[] }` |
| **Tài xế** | Hồ sơ tài xế (`/ho-so`) | 1 (`GET /me/driver-profile`) | **1 API** | Giữ 1 API (`GET` / `PATCH /me/driver-profile`) |

---

## Phần A — Frontend Khách hàng (`ViVuViet-frontend-user` — 8 màn hình)

### A1. Xác thực (`/dang-nhap`, `/dang-ky`, Refresh & Logout) — **1 API / thao tác**

1. **`POST /auth/login`** *(Gộp `/auth/login` + `/me` + `/me/companies` → **1 API duy nhất** cho cả Khách lẫn Admin!)*
   - **Request:** `identifier` (SĐT hoặc email), `password`
   - **Response:**
     ```json
     {
       "tokenType": "Bearer",
       "accessToken": "...",
       "refreshToken": "...",
       "expiresIn": 3600,
       "user": {
         "id": "uuid", "fullName": "...", "phone": "09...", "email": "...",
         "accountStatus": "ACTIVE", "createdAt": "ISO", "authorities": ["COMPANY_ADMIN:<id>"]
       },
       "companies": [
         {
           "companyId": "uuid", "companyName": "...", "companySlug": "...",
           "hotline": "...", "timezone": "Asia/Ho_Chi_Minh",
           "companyStatus": "ACTIVE", "membershipStatus": "ACTIVE",
           "joinedAt": "ISO", "roles": ["COMPANY_ADMIN"]
         }
       ]
     }
     ```
2. **`POST /auth/register`**
   - **Request:** `fullName`, `phone`, `email`, `password`
   - **Response:** `id`, `fullName`, `phone`, `email`, `accountStatus`, `createdAt`, `authorities[]`
3. **`POST /auth/refresh`**
   - **Request:** `refreshToken`
   - **Response:** `tokenType`, `accessToken`, `refreshToken`, `expiresIn`
4. **`POST /auth/logout`**
   - **Request:** `refreshToken` → **Response:** `void`
5. **`GET /me`** *(chỉ dùng khi reload trang F5 khôi phục phiên — nên trả kèm `companies[]` để Admin F5 cũng chỉ tốn **1 API**)*
   - **Response:** `id`, `fullName`, `phone`, `email`, `accountStatus`, `createdAt`, `authorities[]`, `companies[]`

---

### A2. Trang chủ (`/`) & Kết quả tìm chuyến (`/ket-qua-tim-chuyen`) — **1–2 API**

1. **`GET /areas`** *(Query tùy chọn: `keyword`, `parentId`, `type` — cache toàn app)*
   - **Response (`AreaResponse[]`):** `id`, `parentId`, `code`, `name`, `type`
2. **`GET /trips`** *(Query bắt buộc: `originAreaId`, `destinationAreaId`, `departureDate` dạng `yyyy-MM-dd`; tương thích ngược cả `origin_area_id`, `destination_area_id`, `departure_date` — thiếu trả `400`)*
   - **Response (`PublicTripResponse[]` — KHÔNG có `driverWage`, `assignedBy`, `assignedByName`, `driverPhone`, `cancelledBy`, `collectedBy` — xem bảng đối chiếu dưới):**
     - `id`, `companyId`, `companyName`, `routeId`, `routeCode`, `routeName`
     - `originAreaId`, `originAreaName`, `destinationAreaId`, `destinationAreaName`
     - `tripCode`, `departureAt`, `expectedArrivalAt`, `actualDepartureAt`, `actualArrivalAt`, `bookingCutoffAt`
     - `baseFareAmount` *(lấy từ `trips.fare_amount`)*, `status`, `salesStatus`
     - **Bổ sung để hiển thị ngay thẻ tìm kiếm:** `availableSeats`, `totalSeats`
     - `createdAt`, `updatedAt`

#### Bảng đối chiếu `PublicTripResponse` (khách) vs `TripResponse` (admin)

| Trường | `PublicTripResponse` (`GET /trips`, `GET /trips/{tripId}`) | `TripResponse` admin (`GET /bus-companies/{id}/trips`, `/trips/{tripId}`, response write) |
|---|---|---|
| `id`, `companyId`, `companyName`, `routeId`, `routeCode`, `routeName`, `originAreaId/Name`, `destinationAreaId/Name` | Có | Có |
| `tripCode`, `departureAt`, `expectedArrivalAt`, `actualDepartureAt`, `actualArrivalAt`, `bookingCutoffAt` | Có | Có |
| `baseFareAmount`, `currency`, `status`, `salesStatus`, `cancelledAt`, `cancellationReason`, `cancellationDescription` | Có | Có |
| `totalSeats`, `availableSeats` (sống theo vé HOLDING/CONFIRMED, tự dọn hold hết hạn) | Có | Có (kèm `seatSummary`) |
| `seats[]` (chỉ khi `includeSeats=true`) | Có | – |
| **`driverWage`** | **KHÔNG** (bỏ khỏi JSON bằng `@JsonInclude(NON_NULL)` khi set `null` ở `toPublicTripResponse`) | **CÓ** |
| **`assignment`** (xe + tài xế + `assignedBy`/`assignedByName`/`driverPhone`) | **KHÔNG** | **CÓ** |
| `activeIncident`, `seatSummary`, `assignment` | Không | Có |
| `createdAt`, `updatedAt` | Có | Có |

Test minh chứng: `PublicTripResponseSecurityTest` (BE-P08 — F-08, F-22, TC-SEC-05).

---

### A3. Chi tiết chuyến & Chọn ghế (`/chi-tiet-chuyen`) — **1 API khi mở trang + 1 API khi đặt**

1. **`GET /trips/{tripId}?includeSeats=true`** *(Gộp `/trips/{id}` + `/trips/{id}/seats` thành **1 API**!)*
   - **Response:** Toàn bộ trường của `PublicTripResponse` + mảng `seats[]`:
     ```json
     "seats": [
       { "id": "uuid", "seatCode": "A1", "seatClass": "STANDARD", "deck": 1, "rowNo": 1, "columnNo": 1, "available": true }
     ]
     ```
   - *(Vẫn giữ `GET /trips/{tripId}/seats` cho nút làm mới trạng thái ghế nhẹ nếu cần.)*
2. **`POST /me/bookings`** *(Tạo đơn giữ chỗ 5 phút)*
   - **Request:**
     - `tripId`, `contactName`, `contactPhone`, `contactEmail?` — **Validate SĐT (v4, BUG-10):** `contactPhone` (bắt buộc) và `passengerPhone` (nếu có) phải khớp `@Pattern ^\+?[0-9]{9,15}$` sau trim; sai → `400` `INPUT_INVALID` message "Số điện thoại không hợp lệ" (field error từ `@Valid`), KHÔNG còn `409` trùng ghế; `contactName` rỗng/body thiếu → `400`; trùng ghế trong cùng đơn hoặc ghế chuyến khác → `400`
     - `passengers[]`: `{ passengerName, passengerPhone?, pickupAddress, dropoffAddress, seatId }`
   - **Response (`BookingResponse`):**
     - `id`, `tripId`, `bookingCode`, `contactName`, `contactPhone`, `contactEmail`, `status`, `holdExpiresAt`
     - `quotedTotalAmount` *(tính từ `SUM(tickets.fare_amount)`)*, `currency`, `confirmedAt`, `cancelledAt`, `cancellationReason`, `createdAt`, `updatedAt` *(không lộ UUID nội bộ `cancelledBy` / `collectedBy` trên API phía Khách hàng)*
     - `trip`: `{ id, tripCode, status, departureAt, expectedArrivalAt, companyId, companyName, companyHotline, timezone, routeId, routeCode, routeName, originAreaId, originAreaName, destinationAreaId, destinationAreaName }`
     - `tickets[]`: `{ id, ticketCode, passengerName, passengerPhone, pickupAddress, dropoffAddress, seatId, seatCode, seatClass, fareAmount, status, passengerTripStatus, createdAt }`

---

### A4. Đặt chỗ thành công (`/dat-cho-thanh-cong`) & Chuyến của tôi (`/chuyen-cua-toi`) — **1 API / màn**

1. **`GET /me/bookings/{bookingId}`** → Trả về `BookingResponse` (đầy đủ `trip` + `tickets[]`).
2. **`POST /me/bookings/{bookingId}/confirm`** → Xác nhận giữ chỗ, trả về `BookingResponse`.
3. **`POST /me/bookings/{bookingId}/cancel`** → Hủy đơn, trả về `BookingResponse`.
4. **`GET /me/bookings`** *(Query: `status?`, `routeId?`, `q?`, `page?`, `size?`)* → Trả về `PageResponse<BookingResponse>`.

---

### A5. Hồ sơ khách hàng (`/ho-so`) — **1 API**

1. **`GET /me/profile`**
   - **Response:** `id`, `fullName`, `email`, `phone`, `accountStatus`, `phoneVerifiedAt`, `createdAt`, `updatedAt`
2. **`PATCH /me/profile`**
   - **Request:** `fullName?`, `email?`, `phone?` → **Response:** `ProfileResponse`

---

## Phần B — Frontend Quản trị Nhà xe (`ViVuViet-frontend-admin` — 9 màn hình)

> Mọi endpoint dưới đây đều có tiền tố `/bus-companies/{companyId}`.

### B1. Tổng quan (`/tong-quan`) — **Gộp từ 6 API xuống 1 API**

- **Endpoint mới:** **`GET /bus-companies/{companyId}/dashboard/overview`**
  - **Query:** `from?` (`yyyy-MM-dd`), `to?` (`yyyy-MM-dd`), `topLimit?` (mặc định `5`)
  - **Response (gồm trọn 6 khối trong 1 lần gọi):**
    1. **`summary`:** `from`, `to`, `totalTrips`, `scheduledTrips`, `inProgressTrips`, `completedTrips`, `cancelledTrips`, `draftTrips`, `confirmedTickets`, `confirmedTicketValue`, `previousFrom`, `previousTo`, `previousTotalTrips`, `previousScheduledTrips`, `previousInProgressTrips`, `previousCompletedTrips`, `previousCancelledTrips`, `previousConfirmedTickets`, `previousRevenue`, `totalTripsChangePct`, `scheduledTripsChangePct`, `inProgressTripsChangePct`, `completedTripsChangePct`, `cancelledTripsChangePct`, `confirmedTicketsChangePct`, `revenueChangePct`, `currency`, `actualCollected`, `ticketValueNote`
    2. **`tripPoints[]`:** `{ date, totalTrips, revenue, ticketCount, byStatus: Record<TripStatus, number> }`
    3. **`todayTrips[]`:** `{ tripId, tripCode, routeName, originAreaName, destinationAreaName, departureAt, actualDepartureAt, tripStatus, vehicleId, vehiclePlate, driverId, driverName, assignmentStatus, lateMinutes }`
    4. **`topDrivers[]`:** `{ driverId, driverName, assignedTrips, completedTrips, inProgressTrips, scheduledTrips, cancelledTrips, revenue, rating }`
    5. **`topRoutes[]`:** `{ routeId, routeCode, routeName, tripCount, passengerCount, revenue, seatCount, occupancyRate }`
    6. **`openIncidents[]`:** `{ incidentId, incidentCode, tripId, tripCode, type, typeLabel, description, driverId, driverName, reportedAt, ageMinutes, status }`

---

### B2. Quản lý Chuyến (`/chuyen`) — **Gộp từ ~70+ API xuống 1–2 API**

1. **`GET /bus-companies/{companyId}/trips`** *(Loại bỏ hoàn toàn 3 vòng lặp N+1: `useTripAssignments`, `useDriverTripStatuses`, `useTripBookingCounts`!)*
   - **Query:** `date?`, `status?`, `routeId?`, `assignmentStatus?` (`ASSIGNED | UNASSIGNED`), `page?`, `size?`
   - **Response (`CompanyTripSummaryResponse[]` hoặc `PageResponse`):**
     - Thông tin chuyến: `id`, `companyId`, `companyName`, `routeId`, `routeCode`, `routeName`, `originAreaId`, `originAreaName`, `destinationAreaId`, `destinationAreaName`, `tripCode`, `departureAt`, `expectedArrivalAt`, `actualDepartureAt`, `actualArrivalAt`, `bookingCutoffAt`, `baseFareAmount`, `driverWage`, `status`, `salesStatus`, `cancelledAt`, `cancellationReason`, `cancellationDescription`, `createdAt`, `updatedAt`
     - **Gộp sẵn phân công (`assignment | null`):** `{ vehicleId, plateNumber, vehicleModel, passengerCapacity, driverId, driverName, driverPhone, assignmentStatus, assignedAt }`
     - **Gộp sẵn đếm ghế (`seatSummary`):** `{ totalSeats, confirmedSeats, heldSeats, bookedSeats, availableSeats, occupancyRate }`
2. **`GET /bus-companies/{companyId}/trips/form-options`** *(Tùy chọn 1 API gọn nhẹ nạp dropdown khi mở modal Tạo/Gán chuyến, thay vì gọi riêng 3 API `routes` + `vehicles` + `drivers`)*
   - **Response:** `{ routes: [{ id, code, name, durationMinutes, baseFareAmount }], vehicles: [{ id, plateNumber, vehicleModel, passengerCapacity, hasSeatLayout }], drivers: [{ driverId, fullName, licenseClass }] }`
3. **`GET /bus-companies/{companyId}/trips/{tripId}`** *(Mở ngăn chi tiết chuyến — **1 API**)*
   - **Response (`TripDetailResponse`):** `TripResponse` + `timezone`, `currency`, `seats` (`TripSeatSummary`), `assignment` (`TripDetailAssignment`), `ticketCount`, `activeTicketCount`, `passengers[]` (`TripDetailPassenger`), `history[]` (`TripDetailHistoryItem`), `historyComplete`, `actions` (`canEdit, canAssign, canPublish, canCancel`).
4. **Các API thao tác ghi (1 API / thao tác):**
   - `POST .../trips` — Request: `routeId`, `tripCode`, `departureAt`, `expectedArrivalAt`, `bookingCutoffAt?`, `driverWage?`, `fareAmount?`
   - `PATCH .../trips/{tripId}` — Request: `tripCode?`, `departureAt?`, `expectedArrivalAt?`, `bookingCutoffAt?`, `fareAmount?`
   - `PUT .../trips/{tripId}/assignment` — Request: `vehicleId`, `driverId`
   - `POST .../trips/{tripId}/publish`
   - `POST .../trips/{tripId}/cancel` — Request: `reason`, `description?`
   - `DELETE .../trips/{tripId}`

---

### B3. Quản lý Đơn đặt (`/don-dat`) — **Gộp từ 3 API xuống 1 API**

1. **`GET /bus-companies/{companyId}/bookings`** *(Gộp `list-bookings` + `status-counts` + `statistics` thành **1 API**!)*
   - **Query:** `viewStatus?`, `routeId?`, `tripId?`, `customerId?`, `fromDate?`, `toDate?` *(lọc theo `createdAt`, `yyyy-MM-dd`)*, `departureFrom?`, `departureTo?` *(lọc theo `departureAt`, `yyyy-MM-dd`)*, `q?`, `page?`, `size?`
   - **Response:**
     ```json
     {
       "page": { "content": [ /* CompanyBookingSummaryResponse */ ], "page": 0, "size": 20, "totalElements": 100, "totalPages": 5, "first": true, "last": false },
       "statusCounts": { "all": 100, "booked": 40, "pickedUp": 10, "completed": 30, "noShow": 2, "cancelled": 10, "holding": 3, "expired": 5 },
       "statistics": { "date": "2026-12-10", "timezone": "Asia/Ho_Chi_Minh", "todayBookings": 12, "bookedTickets": 25, "totalTicketAmount": 5000000, "currency": "VND" }
     }
     ```
   - **Các trường của `CompanyBookingSummaryResponse`:** `id`, `bookingCode`, `companyId`, `customerId`, `contactName`, `contactPhone`, `contactEmail`, `tripId`, `tripCode`, `tripStatus`, `departureAt`, `expectedArrivalAt`, `timezone`, `routeId`, `routeName`, `originAreaName`, `destinationAreaName`, `ticketCount`, `seatCodes[]`, `quotedTotalAmount`, `currency`, `status`, `viewStatus`, `passengerTripStatus`, `holdExpiresAt`, `createdAt`, `confirmedAt`, `cancelledAt`, `updatedAt`.
2. **`GET /bus-companies/{companyId}/bookings/{bookingId}`** *(Mở chi tiết đơn — **1 API**)*
   - **Response (`CompanyBookingResponse`):** Đầy đủ `trip`, `tickets[]` (gồm `paymentCollected, collectedAmount, collectedAt, collectedBy`), `assignment`, `pickupAddress`, `dropoffAddress`, `cancellationReason`, `cancelledBy`, `boardedAt`, `completedAt`, `history[]`, `historyComplete`.
3. **`POST /bus-companies/{companyId}/bookings/{bookingId}/cancel`**
   - **Request:** `reason` → **Response:** `CompanyBookingResponse`

---

### B4. Quản lý Tuyến đường (`/tuyen-duong`) — **1–2 API**

1. **`GET /bus-companies/{companyId}/routes`** *(Query: `status?`, `q?` — kèm `GET /areas` cache toàn app cho modal tạo/sửa)*
   - **Response (`RouteResponse[]`):** `id`, `companyId`, `code`, `name`, `originAreaId`, `originAreaCode`, `originAreaName`, `destinationAreaId`, `destinationAreaCode`, `destinationAreaName`, `distanceKm`, `durationMinutes`, `baseFareAmount`, `tripCount`, `status`, `createdAt`, `updatedAt`
2. **Thao tác ghi:**
   - `POST .../routes` — Request: `code`, `name`, `originAreaId`, `destinationAreaId`, `distanceKm`, `durationMinutes`, `baseFareAmount`
   - `PATCH .../routes/{routeId}` — Request: `code?`, `name?`, `originAreaId?`, `destinationAreaId?`, `distanceKm?`, `durationMinutes?`, `baseFareAmount?`, `status?`

---

### B5. Quản lý Xe, Sơ đồ ghế & Giấy tờ xe (`/xe`) — **Gộp từ 2 API danh sách xuống 1 API; chi tiết 1 API**

1. **`GET /bus-companies/{companyId}/vehicles`** *(Gộp `filtered` + `fleetQuery` thành **1 API**!)*
   - **Query:** `q?`, `status?`
   - **Response:**
     ```json
     {
       "items": [
         {
           "id": "uuid", "companyId": "uuid", "plateNumber": "51B12345",
           "vehicleModel": "...", "passengerCapacity": 16,
           "inspectionExpiresOn": "2027-06-01", "vehicleType": "...",
           "manufacturingYear": 2024, "fuelType": "Dầu", "color": "Trắng",
           "seatLayoutId": "uuid|null", "status": "ACTIVE",
           "createdAt": "ISO", "updatedAt": "ISO"
         }
       ],
       "summary": { "total": 20, "active": 16, "maintenance": 3, "retired": 1, "capacities": [9, 16, 29, 45] }
     }
     ```
2. **`GET /bus-companies/{companyId}/vehicles/{vehicleId}`** *(Mở chi tiết xe — gộp `vehicle` + `seats` + `documents` thành **1 API**!)*
   - **Response:** `VehicleResponse` + `seatLayout: { seatLayoutId, name, seats: [{ id, seatCode, rowNo, columnNo }] } | null` + `documents: [{ id, type, documentNumber, issuer, description, issuedOn, expiresOn, status, updatedAt }]`.
3. **Thao tác ghi (1 API / thao tác):**
   - `POST .../vehicles` — Request: `plateNumber`, `vehicleModel`, `passengerCapacity`, `inspectionExpiresOn?`, `vehicleType?`, `manufacturingYear?`, `fuelType?`, `color?`
   - `PATCH .../vehicles/{vehicleId}` — Request: các trường trên (tùy chọn) + `status?`
   - `DELETE .../vehicles/{vehicleId}`
   - `PUT .../vehicles/{vehicleId}/seats` — Request: `name`, `seats: [{ seatCode, rowNo, columnNo }]`
   - `PUT .../vehicles/{vehicleId}/documents/{type}` — `type ∈ {REGISTRATION, INSPECTION, LIABILITY_INSURANCE, PHYSICAL_DAMAGE_INSURANCE}`; Request: `documentNumber`, `issuer`, `description`, `issuedOn`, `expiresOn`

---

### B6. Quản lý Tài xế (`/tai-xe`) — **1 API danh sách, 1 API chi tiết**

1. **`GET /bus-companies/{companyId}/drivers`** *(Query: `search?`, `status?`, `page?`, `size?`)*
   - **Response (`PageResponse<CompanyDriverResponse>`):** `driverId`, `companyId`, `profileId`, `fullName`, `phone`, `email`, `licenseNumber`, `licenseClass`, `licenseExpiresOn`, `status` (`ACTIVE | LOCKED`), `statusNote`, `tripCount30Days`, `createdAt`, `updatedAt`
2. **`GET /bus-companies/{companyId}/drivers/{driverId}`** *(Gộp `get-driver` + `list-driver-trips` thành **1 API** khi mở modal chi tiết!)*
   - **Response:** `CompanyDriverResponse` + `recentTrips: PageResponse<{ tripId, tripCode, routeName, departureAt, expectedArrivalAt, status, assignmentStatus, assignedAt }>`
3. **Thao tác ghi (1 API / thao tác):**
   - `POST .../drivers` — Request: `fullName`, `phone`, `email?`, `licenseNumber`, `licenseClass`, `licenseExpiresOn` → Response: `{ driverId, fullName, login, temporaryPassword }`
   - `PATCH .../drivers/{driverId}` — Request: các trường trên (tùy chọn)
   - `PATCH .../drivers/{driverId}/status` — Request: `status` (`ACTIVE | LOCKED`), `note?`
   - `POST .../drivers/{driverId}/reset-password` — Request: `note?` → Response: `{ driverId, fullName, login, temporaryPassword }`

---

### B7. Quản lý Khách hàng (`/khach-hang`) — **1 API danh sách, 1 API chi tiết**

1. **`GET /bus-companies/{companyId}/customers`** *(Query: `q?`, `accountStatus?`, `bookingStatus?`, `page?`, `size?`)*
   - **Response (`CompanyCustomerResponse[]`):** `id`, `fullName`, `email`, `phone`, `accountStatus`, `bookingCount`, `lastBookingAt`
2. **`GET /bus-companies/{companyId}/customers/{customerId}`**
   - **Response (`CompanyCustomerDetailResponse`):** `id`, `fullName`, `email`, `phone`, `accountStatus`, `phoneVerifiedAt`, `createdAt`, `updatedAt`, `bookings[]` (`CompanyCustomerBookingResponse` kèm `trip` + `tickets[]`)

---

### B8. Báo cáo & Đối soát Doanh thu (`/doanh-thu`) — **Gộp từ 3 API xuống 1 API**

- **Endpoint mới:** **`GET /bus-companies/{companyId}/reports/revenue/overview`**
  - **Query:** `from?` (`yyyy-MM-dd`), `to?` (`yyyy-MM-dd`), `status?` (`TicketStatus`), `routeId?`
  - **Response (gồm trọn 3 khối trong 1 lần gọi):**
    1. **`report`:** `from`, `to`, `currency`, `totalRevenue`, `totalTickets`, `previousRevenue`, `previousTickets`, `revenueChangePct`, `ticketsChangePct`, `periods: [{ date, revenue, tickets }]`, `analytics: { collectedRevenue, previousCollectedRevenue, collectedRevenueChangePct, bookedTickets, collectedTickets, cancelledCollectedRevenue, cancelledCollectedTickets, collectionRate, cancelledTickets, daily: [{ date, expectedRevenue, collectedRevenue, bookedTickets, collectedTickets }] }`
       - **`collectedRevenue` / `collectedTickets`** (thực thu): tổng **mọi** bản ghi `ticket_collections` của các chuyến trong kỳ — **gồm cả vé sau đó bị `CANCELLED`** do hủy chuyến/hủy đơn (BR-26). Đây là số cho thẻ "Doanh thu thực thu" / "Vé đã thu".
       - **`cancelledCollectedRevenue` / `cancelledCollectedTickets`** (mới, F-01/F-04 backend): phần trong thực thu thuộc về các vé có `status = CANCELLED` mà vẫn có collection — tách riêng để đối soát hoàn tiền thủ công ("Trong đó vé đã hủy: … chờ hoàn"). Bất biến: `0 <= cancelledCollectedRevenue <= collectedRevenue`, `0 <= cancelledCollectedTickets <= collectedTickets`.
       - `collectedTickets` = số collection trong kỳ (mọi trạng thái vé); `collectionRate` = phần trăm vé `CONFIRMED` thuộc kỳ đã có collection (1 chữ số thập phân).
       - `daily` cộng đúng bằng tổng kỳ (`collectedRevenue`, `collectedTickets`).
    2. **`byRoute[]`:** `[{ routeId, routeCode, routeName, collectedRevenue, expectedRevenue, collectedTickets }]`
    3. **`reconciliation`:** `{ mismatchedTrips, totals: { bookedTickets, collectedTickets, collectedRevenue, driverWages }, trips: [{ tripId, tripCode, routeId, routeName, departureAt, bookedTickets, collectedTickets, expectedRevenue, collectedRevenue, driverWage, difference }] }`

---

## Phần C — Frontend Tài xế (`ViVuViet-frontend-driver` — 6 màn hình)

> Mọi endpoint của Tài xế đều dùng tiền tố `/me/driver-*` (khớp với `ViVuViet-frontend-driver/src/api/driver/*`).

### C1. Lịch chạy (`/lich-chay`) — **1 API**

1. **`GET /me/driver-trips`** *(Query tùy chọn: `from?`, `to?`, `status?`)*
   - **Response (`DriverTripListItem[]`):**
     ```json
     [
       {
         "trip": {
           "id": "uuid", "tripCode": "...", "status": "SCHEDULED",
           "routeId": "uuid", "routeCode": "...", "routeName": "...",
           "originAreaName": "...", "destinationAreaName": "...",
           "departureAt": "ISO", "expectedArrivalAt": "ISO",
           "actualDepartureAt": "ISO|null", "actualArrivalAt": "ISO|null",
           "baseFareAmount": 180000
         },
         "vehicle": {
           "id": "uuid", "plateNumber": "51B12345", "vehicleModel": "...",
           "passengerCapacity": 16, "inspectionExpiresOn": "2027-06-01",
           "vehicleType": "...", "manufacturingYear": 2024, "fuelType": "...",
           "color": "...", "status": "ACTIVE"
         },
         "assignmentStatus": "ASSIGNED",
         "passengerCount": 12
       }
     ]
     ```
2. **Thao tác nhận/từ chối/chuẩn bị chuyến (1 API / thao tác):**
   - `POST /me/driver-trips/{tripId}/accept` → Response: `{ trip, assignmentStatus }`
   - `POST /me/driver-trips/{tripId}/reject` — Request: `{ reason }` → Response: `{ trip, vehicle, assignmentStatus, passengerCount }`
   - `PATCH /me/driver-trips/{tripId}/assignment-status` — Request: `{ status: "PREPARING" | "ARRIVED" }` → Response: `{ trip, assignmentStatus }`

---

### C2. Chi tiết chuyến (`/chuyen`) & Điều hành chuyến (`/dieu-hanh`) — **1 API mở trang + 1 API / thao tác**

1. **`GET /me/driver-trips/{tripId}`**
   - **Response (`DriverTripDetail`):** Toàn bộ trường của `DriverTripListItem` +:
     - `acceptedAt`, `rejectionReason`, `expectedRevenue`, `distanceKm`, `durationMinutes`, `originProvince`, `destinationProvince`
     - `passengers[]`: `{ id, ticketCode, passengerName, passengerPhone, pickupAddress, dropoffAddress, seatCode, fareAmount, paymentCollected, collectedAmount, status, passengerTripStatus, createdAt }`
2. **Thao tác vận hành (1 API / thao tác):**
   - `PATCH /me/driver-trips/{tripId}/status` — Request: `{ status: "IN_PROGRESS" | "COMPLETED", actualAt? }`
   - `PATCH /me/driver-trips/{tripId}/passengers/{ticketId}/status` — Request: `{ status: "PICKED_UP" | "DROPPED_OFF" | "NO_SHOW" }` → Response: `{ id, ticketCode, status, passengerTripStatus }`
   - `POST /me/driver-trips/{tripId}/passengers/{ticketId}/collect-payment` — Request: `{ collectedAmount }` → Response: `DriverCollectPaymentResponse` (ghi vào bảng `ticket_collections`). **Quy tắc D6 (v4, BR-17):** `collectedAmount` **bắt buộc bằng `tickets.fare_amount`**; lệch giá → `409` (không tạo collection); gọi lại đúng số tiền đã thu → `200` idempotent (trả collection cũ); khoá bản ghi `PESSIMISTIC_WRITE` khi thu; `0`/số âm → `400` validation; không có bảng refund — hoàn tiền thủ công (BR-12).
   - `POST /me/driver-trips/{tripId}/incidents` — Request: `{ type, description }` → Response: `{ id, tripId, type, description, status, openedAt }`
     - **Lưu ý đồng bộ Enum sự cố:** FE Tài xế (`ViVuViet-frontend-driver`) đang gửi `type ∈ { VEHICLE_BREAKDOWN, TRAFFIC, PASSENGER_NO_SHOW, OTHER }`, trong khi Admin FE nhận `{ VEHICLE_BREAKDOWN, ACCIDENT, TRAFFIC, PASSENGER, HEALTH, OTHER }` → Backend mới cần **hỗ trợ cả `PASSENGER_NO_SHOW`** (hoặc thống nhất chung giữa 2 FE).

---

### C3. Xe được phân công (`/xe`) — **Gộp từ 3 API xuống 1 API**

- **Endpoint tối ưu:** **`GET /me/driver-vehicle`** *(Gộp `getVehicleAPI` + `listVehicleDocumentsAPI` + `listVehicleRecentTripsAPI` thành **1 API duy nhất**!)*
  - **Response:**
    ```json
    {
      "vehicle": {
        "id": "uuid", "companyId": "uuid", "plateNumber": "51B12345",
        "vehicleModel": "...", "passengerCapacity": 16,
        "inspectionExpiresOn": "2027-06-01", "vehicleType": "...",
        "manufacturingYear": 2024, "fuelType": "...", "color": "...",
        "status": "ACTIVE", "createdAt": "ISO", "updatedAt": "ISO"
      },
      "documents": [
        { "id": "uuid", "type": "INSPECTION", "documentNumber": "...", "issuer": "...", "description": "...", "issuedOn": "yyyy-MM-dd", "expiresOn": "yyyy-MM-dd", "status": "VALID", "updatedAt": "ISO" }
      ],
      "recentTrips": [
        { "trip": { "id": "uuid", "tripCode": "...", "status": "COMPLETED", "routeName": "...", "departureAt": "ISO", "expectedArrivalAt": "ISO" }, "vehicle": { "id": "uuid", "plateNumber": "51B12345" }, "assignmentStatus": "COMPLETED", "passengerCount": 14 }
      ]
    }
    ```

---

### C4. Hồ sơ tài xế (`/ho-so`) — **1 API**

1. **`GET /me/driver-profile`**
   - **Response (`DriverProfileResponse`):** `id`, `companyId`, `companyName`, `userId`, `fullName`, `phone`, `email`, `employeeCode`, `licenseNumber`, `licenseClass`, `licenseExpiresOn`, `status`
2. **`PATCH /me/driver-profile`**
   - **Request:** `companyId?`, `employeeCode?` *(lưu ý: `ViVuViet-frontend-driver` CÓ dùng trường `employeeCode` trên màn hồ sơ tài xế → nên giữ cột `employee_code VARCHAR(50)` trên `driver_profiles` ở Backend mới)* → **Response:** `DriverProfileResponse`
