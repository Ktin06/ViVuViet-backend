# Đặc Tả API Tối Ưu (1–2 API / Màn Hình) Cho Cả 3 Frontend (`Design/nmcnpm`, `nmcnpm-admin`, `locdz`)

**Mục tiêu:** Tổng hợp đầy đủ toàn bộ các trường Request / Response mà cả **3 repo Frontend** (Khách hàng `Design/nmcnpm`, Quản trị Nhà xe `nmcnpm-admin`, Tài xế `locdz`) đang cần, đồng thời **tái thiết kế gom API (BFF / Composite Read Endpoints)** sao cho **mỗi màn hình chỉ cần gọi tối đa 1–2 API** thay vì 3–70+ API như hiện tại, tương thích hoàn toàn với thiết kế Database chuẩn **4NF (22 bảng)**.

---

## 0. Quy ước giao tiếp chung (Envelope & Phân trang)

Cả 2 repo Frontend (`Design/nmcnpm` và `nmcnpm-admin`) đều đang dùng chung quy ước:

- **Request Body (`POST / PUT / PATCH`):**
  ```json
  { "wsRequest": { ... } }
  ```
- **Response Envelope:**
  ```json
  { "code": 0, "message": "SUCCESS", "wsResponse": { ... } }
  ```
  - `code = 0`: Thành công (`SUCCESS`); `1`: Lỗi chung; `2`: Tài khoản bị khóa; `3`: Đã tồn tại; `4`: Dữ liệu không hợp lệ; `5`: Sai mật khẩu; `6`: Token không hợp lệ/hết hạn.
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

## Phần A — Frontend Khách hàng (`Design/nmcnpm` — 8 màn hình)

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
2. **`GET /trips`** *(Query: `origin_area_id`, `destination_area_id`, `departure_date` dạng `yyyy-MM-dd`)*
   - **Response (`PublicTripResponse[]`):**
     - `id`, `companyId`, `companyName`, `routeId`, `routeCode`, `routeName`
     - `originAreaId`, `originAreaName`, `destinationAreaId`, `destinationAreaName`
     - `tripCode`, `departureAt`, `expectedArrivalAt`, `actualDepartureAt`, `actualArrivalAt`, `bookingCutoffAt`
     - `baseFareAmount` *(lấy từ `trips.fare_amount`)*, `status`, `salesStatus`
     - **Bổ sung để hiển thị ngay thẻ tìm kiếm:** `availableSeats`, `totalSeats`
     - `createdAt`, `updatedAt`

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
     - `tripId`, `contactName`, `contactPhone`, `contactEmail?`
     - `passengers[]`: `{ passengerName, passengerPhone?, pickupAddress, dropoffAddress, seatId }`
   - **Response (`BookingResponse`):**
     - `id`, `tripId`, `bookingCode`, `contactName`, `contactPhone`, `contactEmail`, `status`, `holdExpiresAt`
     - `quotedTotalAmount` *(tính từ `SUM(tickets.fare_amount)`)*, `currency`, `confirmedAt`, `cancelledAt`, `createdAt`, `updatedAt`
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

## Phần B — Frontend Quản trị Nhà xe (`nmcnpm-admin` — 9 màn hình)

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
    1. **`report`:** `from`, `to`, `status`, `tickets`, `ticketValue`, `previousFrom`, `previousTo`, `previousRevenue`, `previousTickets`, `revenueChangePct`, `ticketsChangePct`, `currency`, `actualCollected`, `note`, `periods: [{ date, tickets, ticketValue }]`, `analytics: { collectedRevenue, previousCollectedRevenue, collectedRevenueChangePct, bookedTickets, collectedTickets, collectionRate, cancelledTickets, daily: [{ date, collectedRevenue }] }`
    2. **`byRoute[]`:** `[{ routeId, routeName, collectedRevenue }]`
    3. **`reconciliation`:** `{ mismatchedTrips, totals: { bookedTickets, collectedTickets, collectedRevenue, driverWages }, trips: [{ tripId, tripCode, routeId, routeName, departureAt, bookedTickets, collectedTickets, expectedRevenue, collectedRevenue, driverWage, difference }] }`

---

