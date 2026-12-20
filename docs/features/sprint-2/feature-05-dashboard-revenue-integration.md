# Feature 05: Dashboard Tổng quan, Báo cáo Doanh thu, Đối soát & Tích hợp Demo Sprint 2

- **Sprint:** Sprint 2 (Nghiệp vụ Đặt vé & Điều hành)
- **Mã công việc:** `2.3`
- **Story Points:** 10 | **Thời gian:** 21/11 – 23/11
- **Phụ thuộc:** Setup & Architecture (`1.1`), Database (`1.2`), Feature 01 → Feature 04
- **Frontend tích hợp:** `ViVuViet-frontend-admin` (`/tong-quan`, `/doanh-thu`) + Toàn bộ 3 Frontend (`ViVuViet-frontend-user`, `ViVuViet-frontend-admin`, `ViVuViet-frontend-driver`)

---

## 1. Đầu việc Backend cần code

- **Repositories:** `DashboardRepository` (query tổng hợp thuần SQL/JPQL theo `company_id` qua `routes`, có index hỗ trợ, không kéo entity lên RAM).
- **Services & Controllers:**
  - `DashboardController` + `DashboardServiceImpl`: `GET /bus-companies/{companyId}/dashboard/overview` (gộp 6 API thành **1 API**).
  - `RevenueController` + `RevenueAnalyticsService`: `GET /bus-companies/{companyId}/reports/revenue/overview` (gộp 3 API thành **1 API**).
- **Mở rộng `DemoDataSeeder`:** Seed thêm dữ liệu Sprint 2 (đơn `HOLDING`, `CONFIRMED`, `CANCELLED`, `EXPIRED`; vé đã đón/trả; biên nhận thu tiền mặt trong `ticket_collections` có chuyến khớp và chuyến lệch tiền để demo bảng đối soát; sự cố `OPEN` để demo Dashboard).
- **Kiểm thử tổng thể Sprint 2 & Đóng gói Deploy:**
  - `BookingConcurrencyTests`, `DriverOperationIntegrationTests`, `DashboardAndRevenueIntegrationTests`.
  - Hoàn thiện `Dockerfile`, `compose.yaml`, `README.md` (hướng dẫn chạy, tài khoản demo, Swagger URL).

---

## 2. Hợp đồng API (Tối ưu 1 API / màn hình)

### 2.1. Dashboard Tổng quan (`GET /bus-companies/{companyId}/dashboard/overview`) — **6 API → 1 API**
- **Query:** `from?` (`yyyy-MM-dd`), `to?` (`yyyy-MM-dd`), `topLimit?` (mặc định `5`, tối đa `20`).
- **Response gồm 6 khối:**
  1. **`summary`:** KPI số chuyến theo trạng thái (`totalTrips`, `draft`, `scheduled`, `inProgress`, `completed`, `cancelled`), `confirmedTickets`, `confirmedTicketValue`, dữ liệu kỳ liền trước (`previous*`), `% thay đổi` (`*ChangePct`), `currency`, `actualCollected`, `ticketValueNote`.
  2. **`tripPoints[]`:** Thống kê theo từng ngày khởi hành (`date`, `totalTrips`, `revenue`, `ticketCount`, `byStatus`).
  3. **`todayTrips[]`:** Danh sách chuyến trong ngày hôm nay theo timezone hãng (`tripId`, `tripCode`, `routeName`, `originAreaName`, `destinationAreaName`, `departureAt`, `actualDepartureAt`, `tripStatus`, `vehicleId`, `vehiclePlate`, `driverId`, `driverName`, `assignmentStatus`, `lateMinutes`).
  4. **`topDrivers[]`:** Top tài xế theo số chuyến phân công (`driverId = users.id`, `driverName`, `assignedTrips`, `completedTrips`, `inProgressTrips`, `scheduledTrips`, `cancelledTrips`, `revenue`, `rating`).
  5. **`topRoutes[]`:** Top tuyến theo giá trị vé `CONFIRMED` (`routeId`, `routeCode`, `routeName`, `tripCount`, `passengerCount`, `revenue`, `seatCount`, `occupancyRate`).
  6. **`openIncidents[]`:** Sự cố đang `OPEN` / `IN_PROGRESS` (`incidentId`, `incidentCode`, `tripId`, `tripCode`, `type`, `typeLabel`, `description`, `driverId`, `driverName`, `reportedAt`, `ageMinutes`, `status`).

### 2.2. Báo cáo & Đối soát Doanh thu (`GET /bus-companies/{companyId}/reports/revenue/overview`) — **3 API → 1 API**
- **Query:** `from?` (`yyyy-MM-dd`), `to?` (`yyyy-MM-dd`), `status?` (`TicketStatus`, mặc định `CONFIRMED`), `routeId?`.
- **Response gồm 3 khối:**
  1. **`report`:** Tổng hợp giá trị vé theo ngày (`periods[]`), so sánh kỳ trước (`previousRevenue`, `revenueChangePct`, `ticketsChangePct`), kèm khối `analytics` thực thu từ `ticket_collections` (`collectedRevenue`, `previousCollectedRevenue`, `collectedRevenueChangePct`, `bookedTickets`, `collectedTickets`, `collectionRate`, `cancelledTickets`, `daily[]`).
  2. **`byRoute[]`:** Thực thu nhóm theo tuyến (`routeId`, `routeName`, `collectedRevenue`).
  3. **`reconciliation`:** Đối soát theo từng chuyến (`mismatchedTrips`, `totals: { bookedTickets, collectedTickets, collectedRevenue, driverWages }`, `trips[]: { tripId, tripCode, routeId, routeName, departureAt, bookedTickets, collectedTickets, expectedRevenue, collectedRevenue, driverWage, difference }`).

---

## 3. Quy tắc nghiệp vụ (Business Rules)

1. **Múi giờ báo cáo:** Toàn bộ ranh giới ngày `from` / `to` và "hôm nay" (`todayTrips`) được quy đổi theo `bus_companies.timezone` (`Asia/Ho_Chi_Minh`). Nếu `from > to` → `400 Bad Request`.
2. **So sánh kỳ liền trước:** Nếu khoảng lọc dài `D` ngày (`[from, to]`), kỳ trước là `[from - D ngày, from - 1 ngày]`. Khi giá trị kỳ trước = `0` → `*ChangePct = null` (tránh chia cho 0).
3. **Tính `lateMinutes` trên `todayTrips`:**
   - Nếu đã xuất bến (`actualDepartureAt != null`): `max(0, actualDepartureAt - departureAt)` tính theo phút.
   - Nếu chưa xuất bến (`SCHEDULED`) và `now > departureAt`: `now - departureAt` tính theo phút.
4. **Tính `occupancyRate` trên `topRoutes`:** `totalSeats == 0 ? null : round(confirmedTickets * 100.0 / totalSeats)`.
5. **Tách bạch "Giá trị vé" và "Thực thu":**
   - `expectedRevenue` = `SUM(tickets.fare_amount)` của vé `CONFIRMED`.
   - `collectedRevenue` = `SUM(ticket_collections.collected_amount)` thực tế tài xế đã bấm thu tiền trên toàn bộ vé thuộc chuyến trong kỳ (bao gồm cả vé/chuyến chuyển sang `CANCELLED` sau khi đã thu tiền để đối soát hoàn trả).
   - `difference = collectedRevenue - expectedRevenue`; chuyến có `difference != 0` được tính vào `mismatchedTrips` để kế toán đối soát.
6. **Chống rò rỉ dữ liệu Multi-Tenant:** Mọi query tổng hợp bắt buộc lọc `routes.company_id = :companyId` và xác thực quyền `COMPANY_ADMIN:<companyId>`.

---

## 4. User Flow

### `UC-17`: Xem Dashboard Tổng quan & Đối soát Doanh thu (`GET .../dashboard/overview`, `GET .../reports/revenue/overview`)
- **Happy Path:**
  1. Admin mở màn Tổng quan → `GET .../dashboard/overview` nhận kỳ `[from, to]` (mặc định theo timezone nhà xe), tự động tính kỳ liền trước và trả gộp 6 khối (`summary`, `tripPoints`, `todayTrips` kèm `lateMinutes`, `topDrivers`, `topRoutes` kèm `occupancyRate`, `openIncidents` kèm `ageMinutes`) trong 1 API (`BR-26`).
  2. Admin mở màn Doanh thu → `GET .../reports/revenue/overview` trả gộp `report` (giá trị vé `CONFIRMED`), `analytics` & `byRoute` (thực thu từ `ticket_collections`), và `reconciliation` (`expectedRevenue`, `collectedRevenue`, `driverWage`, `difference`, `mismatchedTrips`).
- **Edge Cases:**
  - Truyền `from > to` → trả `400 Bad Request`.
  - Kỳ liền trước có tổng giá trị = `0` → trả `*ChangePct = null` (tránh lỗi chia cho 0).
  - Tuyến có `totalSeats = 0` → `occupancyRate = null`.
  - Tài xế thu tiền lệch với tổng giá vé `CONFIRMED` → `difference != 0` và chuyến được cộng vào `mismatchedTrips`.
  - Admin hãng A gọi Dashboard/Doanh thu của hãng B → chặn `403 Forbidden` (`BR-04`).

---

## 5. Acceptance Criteria

- [ ] `GET .../dashboard/overview` trả đủ 6 khối với đúng số liệu so sánh kỳ trước, `lateMinutes`, `occupancyRate`, `ageMinutes`.
- [ ] `GET .../reports/revenue/overview` phản ánh đúng `difference` và `mismatchedTrips` ngay sau khi tài xế thu tiền lệch giá vé.
- [ ] Toàn bộ test suite (`./mvnw test`) pass 100% không lỗi.
- [ ] Chạy sạch bằng 1 lệnh `docker compose up --build`, kết nối đồng thời cả 3 Frontend (`ViVuViet-frontend-user`, `ViVuViet-frontend-admin`, `ViVuViet-frontend-driver`) hoạt động trơn tru mọi luồng.
