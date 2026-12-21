# Đặc Tả Yêu Cầu, Quy Tắc Nghiệp Vụ & Ma Trận Truy Xuất 2 Chiều (RTM)

Tài liệu này tổ chức toàn bộ yêu cầu hệ thống **ViVuViet** theo cấu trúc định danh phân cấp chuẩn để hỗ trợ **truy xuất xuôi** (`FN → UC → US → AC / BR → TC`) khi thiết kế/kiểm thử và **truy xuất ngược** (`TC → AC → US → BR/BS`) khi phân tích lỗi.

- Sơ đồ Use Case đối chiếu: [use-case-diagram.md](diagrams/use-case-diagram.md) (`UC01`–`UC18`)
- Sơ đồ luồng xử lý: [activity-diagram.md](diagrams/activity-diagram.md), [sequence-diagram.md](diagrams/sequence-diagram.md)
- Đặc tả ca kiểm thử tự động: [functional-and-e2e.md](../tests/cases/functional-and-e2e.md)
- Tài liệu tổng hợp Business Rules gốc: [BACKEND_FEATURES_AND_BUSINESS_RULES.md](../BACKEND_FEATURES_AND_BUSINESS_RULES.md)

---

## 1. Quy ước hệ thống mã ID & Cơ chế truy xuất

| Cấp độ | Định dạng ID | Ý nghĩa | Ví dụ |
|---|---|---|---|
| **Chức năng (Function / Module)** | `FN-XX` | Nhóm chức năng nghiệp vụ cấp cao | `FN-02` (Tìm chuyến & Đặt vé) |
| **Use Case** | `UC-XX` | Ca sử dụng khớp 1-1 với sơ đồ `UC01..UC18` | `UC-06` (Giữ ghế & Đặt vé) |
| **User Story** | `US-XX.Y` | Câu chuyện người dùng `Y` thuộc `UC-XX` | `US-06.1` (Tạo đơn giữ chỗ 5 phút) |
| **Acceptance Criteria** | `AC-XX.Y.Z` | Tiêu chí chấp nhận `Z` của `US-XX.Y`, ghi rõ `[Happy Path]` hoặc `[Edge Case]` | `AC-06.1.1`, `AC-06.1.2` |
| **Business Rule / Business Spec** | `BR-XX` *(BS-XX)* | Quy tắc nghiệp vụ / đặc tả ràng buộc dữ liệu dùng chung hoặc riêng cho US | `BR-13` (Chống double-booking 2 lớp) |
| **Test Case** | `TC-XX.Y.Z` | Ca kiểm thử tương ứng với `AC-XX.Y.Z`, ánh xạ tới `TC-UT-*` / `E2E-*` | `TC-06.1.2` → `E2E-02` |

### Luồng truy xuất 2 chiều
- **Truy xuất xuôi (Thiết kế & Độ phủ kiểm thử):** `FN-XX` → `UC-XX` → `US-XX.Y` → `AC-XX.Y.Z` + `BR-XX` → `TC-XX.Y.Z`
- **Truy xuất ngược (Phân tích nguyên nhân khi Test fail / Bug production):** `TC-XX.Y.Z` → `AC-XX.Y.Z` → `US-XX.Y` → `BR-XX (BS)` → `UC-XX`

---

## 2. Danh mục Quy tắc nghiệp vụ (Business Rules — `BR` / `BS`)

### Nhóm A — Xác thực, Phân quyền & Hồ sơ (`FN-01`)
| Mã BR (BS) | Tên quy tắc | Mô tả đặc tả nghiệp vụ | Tầng bảo vệ |
|---|---|---|---|
| **BR-01** | Định danh duy nhất & chuẩn hóa | `email` chuẩn hóa chữ thường, `phone` bỏ khoảng trắng/dấu gạch (≥ 9 chữ số), duy nhất toàn bảng `users`. Trùng trả `409 Conflict` (`USER_EXITS`). | App + DB `UNIQUE` |
| **BR-02** | Bảo mật mật khẩu, trạng thái & khóa đăng nhập sai | Mật khẩu hash bằng `BCrypt`; chỉ cho đăng nhập khi `account_status = ACTIVE` (khác trả `403 USER_DEACTIVATE`). Sai quá 5 lần trong 15 phút bị khóa tạm thời 15 phút (`429 TOO_MANY_REQUESTS` + `Retry-After: 900` qua `LoginAttemptService`). | App (`AuthServiceImpl`, `LoginAttemptService`) |
| **BR-03** | Refresh Token Rotation, Logout Blacklist & Khóa ký an toàn | Refresh token chỉ lưu SHA-256 hash trong `auth_sessions`; mỗi lần refresh thu hồi phiên cũ (`revoked_at = now`). Logout đưa hash access token vào `blacklist_tokens`. Không đặt cứng secret JWT công khai: nếu `AUTH_JWT_SECRET` để trống hoặc trùng chuỗi mẫu công khai, `JwtService` tự sinh khóa ngẫu nhiên 256-bit bằng `SecureRandom` trong RAM. | App + DB (`auth_sessions`, `blacklist_tokens`) |
| **BR-04** | Cô lập Multi-Tenant (Chống BOLA) | Mọi API `/bus-companies/{companyId}/...` yêu cầu authority `COMPANY_ADMIN:<companyId>` kèm `users`, `company_members`, `bus_companies` đều `ACTIVE`; khác hãng trả `403`. | Spring Security (`@companyAuth`) |
| **BR-05** | Cập nhật hồ sơ & xác minh SĐT | Đổi `phone` phải không trùng user khác và reset `phone_verified_at = null`. | App (`MeService`) |

### Nhóm B — Tìm kiếm & Đặt vé Khách hàng (`FN-02`)
| Mã BR (BS) | Tên quy tắc | Mô tả đặc tả nghiệp vụ | Tầng bảo vệ |
|---|---|---|---|
| **BR-06** | Điều kiện hiển thị & bảo mật chuyến công khai | `GET /trips` bắt buộc đủ điểm đi, điểm đến, ngày khởi hành (thiếu trả `400`); chỉ trả chuyến `status = SCHEDULED`, `sales_status = OPEN`, hãng `ACTIVE`, `bookingCutoffAt > now`, lọc `departureDate` theo timezone hãng (`Asia/Ho_Chi_Minh`) và **không lộ trường nội bộ `driverWage`**. | App (`TripServiceImpl`) |
| **BR-07** | Hết hạn giữ chỗ tự động (5 phút) | Trước khi trả sơ đồ ghế hoặc tạo đơn mới, hệ thống chạy `expireHolds(tripId, now)`: chuyển toàn bộ đơn `HOLDING` có `hold_expires_at <= now` cùng vé con sang `EXPIRED`. | App (`BookingServiceImpl`) |
| **BR-08** | Giới hạn hành khách & thông tin bắt buộc | Mỗi đơn có **1 ≤ số hành khách ≤ 8**, không trùng `seatId` trong cùng 1 đơn; bắt buộc `contactName`, `contactPhone` (chuẩn hóa đạt 9–15 chữ số; sai định dạng trả `400`), `passengerName`, `pickupAddress`, `dropoffAddress`, `seatId`. | Bean Validation + App |
| **BR-09** | Chống đặt trùng ghế 2 lớp (Anti-Double-Booking) | Lớp 1: khóa `Trip` bằng `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`), kiểm tra toàn bộ ghế chưa có vé `HOLDING`/`CONFIRMED` (lỗi rollback toàn bộ → `409`). Lớp 2: Partial Unique Index `uk_tickets_active_seat` và Trigger `trg_tickets_same_trip`. | App Lock + PostgreSQL Index & Trigger |
| **BR-10** | Tính giá vé server-side (Strategy) | Giá từng vé lấy từ `FarePricingStrategy` (`TripFarePricingStrategy` — luôn bằng `trips.fare_amount`, không có phụ thu lễ; không tin giá client), lưu snapshot vào `tickets.fare_amount`; `quotedTotalAmount` tính động từ `SUM(fare_amount)`. | App (`FarePricingStrategy`) |
| **BR-11** | Xác nhận giữ chỗ idempotent, hết hạn & kiểm tra trạng thái chuyến | Chỉ chủ đơn được xác nhận. Nếu đã `CONFIRMED` → idempotent trả kết quả cũ. Chặn `409` nếu chuyến đã xuất bến hoặc không còn `SCHEDULED + OPEN`. Nếu `HOLDING` đã quá `hold_expires_at` → commit trạng thái `EXPIRED` (`noRollbackFor`) và trả `409 Conflict`. | App (`BookingServiceImpl`) |
| **BR-12** | Hủy đơn, giới hạn vòng đời & giải phóng ghế tức thì | Không hủy được đơn `EXPIRED` (`409`); idempotent nếu đã `CANCELLED`. Chặn hủy (`409`) khi chuyến đã xuất bến/hoàn thành (`IN_PROGRESS`/`COMPLETED`) hoặc khách đã lên xe (`PICKED_UP`/`DROPPED_OFF`); chặn Khách tự hủy (`409`) khi đơn đã thu tiền mặt (`ticket_collections`). Lý do hủy tối đa 500 ký tự (`400` nếu vượt); Admin hủy bắt buộc có `reason`. API phía khách không lộ UUID nội bộ (`cancelledBy`, `collectedBy`). | App + Partial Unique Index |

### Nhóm C — Tác nghiệp Tài xế (`FN-03`)
| Mã BR (BS) | Tên quy tắc | Mô tả đặc tả nghiệp vụ | Tầng bảo vệ |
|---|---|---|---|
| **BR-13** | Quy tắc 1 tài xế – 1 nhà xe & phạm vi hồ sơ | Mỗi `user_id` chỉ có tối đa 1 `driver_profiles` trên toàn hệ thống. Tài xế chỉ được tự sửa `employeeCode`; cấm tự sửa thông tin GPLX (`403 Forbidden`). | DB Trigger `trg_driver_profiles_single_company` + App |
| **BR-14** | Phản hồi & chuẩn bị phân công chuyến | Chỉ nhận/từ chối khi chuyến `SCHEDULED` và phân công `ASSIGNED` (từ chối bắt buộc nhập `reason`). Chuẩn bị chuyển tuần tự `ACCEPTED → PREPARING → ARRIVED` trước khi xuất bến. | App (`DriverServiceImpl`) |
| **BR-15** | Vòng đời khởi hành & hoàn thành chuyến | `actualAt <= now + 1 phút`. Xuất bến `SCHEDULED → IN_PROGRESS` (đã nhận lệnh, không khởi hành quá sớm > 60 phút); hoàn thành `IN_PROGRESS → COMPLETED` với `actual_arrival_at >= actual_departure_at`. Tự động ghi `trip_history_events` (Observer). | App + Observer (`TripHistoryEventListener`) |
| **BR-16** | Điểm danh đón/trả hành khách | Chỉ thao tác khi chuyến `IN_PROGRESS` và vé `CONFIRMED`. Chuyển hợp lệ: `WAITING_PICKUP → PICKED_UP | NO_SHOW`; `PICKED_UP → DROPPED_OFF`; ghi `boarded_at` / `completed_at`. | App (`DriverServiceImpl`) |
| **BR-17** | Xác nhận thu tiền mặt 1 lần (Idempotent) | `collectedAmount > 0` trên vé `CONFIRMED` thuộc chuyến `SCHEDULED/IN_PROGRESS/COMPLETED`. Lưu `ticket_collections` đúng 1 lần: gọi lặp cùng số tiền → idempotent; gọi lại khác số tiền → `409 Conflict`. | App + DB `PK(ticket_id)` |
| **BR-18** | Báo cáo sự cố dọc đường | Chỉ tài xế đang được phân công hiệu lực trên chuyến mới được báo sự cố; trạng thái khởi tạo `OPEN`, hỗ trợ đủ enum loại sự cố. | App (`DriverServiceImpl`) |

### Nhóm D — Quản trị & Điều hành Nhà xe (`FN-04`)
| Mã BR (BS) | Tên quy tắc | Mô tả đặc tả nghiệp vụ | Tầng bảo vệ |
|---|---|---|---|
| **BR-19** | Ràng buộc Tuyến đường | `originAreaId != destinationAreaId`, cả 2 khu vực phải `ACTIVE`; `code` in hoa duy nhất trong hãng; `baseFareAmount, distanceKm, durationMinutes > 0`; không xóa vật lý (ngừng bằng `INACTIVE`). | App + DB `uk_routes_company_code` |
| **BR-20** | Vòng đời & thời gian Chuyến xe | `bookingCutoffAt < departureAt < expectedArrivalAt` (mặc định cutoff = departure - 30p). Chỉ sửa/xóa khi `DRAFT + CLOSED` và chưa có booking/ticket/incident. Publish yêu cầu `bookingCutoffAt > now`, `fareAmount > 0`, đã gán xe có sơ đồ ghế khớp sức chứa & tài xế `PRIMARY`, không trùng lịch chuyến `SCHEDULED/IN_PROGRESS` khác, snapshot `trip_seats` (gọi lại idempotent trả đúng số ghế trống thực tế). Hủy chuyến chỉ khi `DRAFT/SCHEDULED` chưa xuất bến, bắt buộc body & `reason` không rỗng (`400`), tự động hủy/hết hạn toàn bộ đơn con. | App + Trigger `trg_trips_company_unique_code` + Observer |
| **BR-21** | Quản lý Xe, Sơ đồ ghế & Giấy tờ 4NF | Biển số chuẩn hóa (`plate_normalized`) duy nhất trong hãng. Không cấu hình ghế cho xe `RETIRED`; không trùng `seatCode` hay `(rowNo, columnNo)`; cập nhật tại chỗ `seat_layouts` duy nhất của xe. Giấy tờ `expiresOn >= issuedOn`, tính hiệu lực động (`VALID`/`EXPIRED`/`NOT_YET_VALID`/`UNKNOWN`). Cấm xóa xe đã từng phân công chuyến. | App + DB `UNIQUE` |
| **BR-22** | Quản lý Tài xế & Thu hồi phiên | Tạo tài xế sinh mật khẩu tạm `SecureRandom` trả 1 lần duy nhất; kiểm tra trùng SĐT, email, `licenseNumber` toàn hệ thống. Reset mật khẩu thu hồi ngay toàn bộ `auth_sessions` của tài xế. | App (`CompanyDriverService`) |
| **BR-23** | Phân công Xe/Tài xế chống trùng lịch toàn vòng đời | Cấm phân công chuyến `COMPLETED`/`CANCELLED`. Khoảng `[departureAt, expectedArrivalAt]` được kiểm tra không chồng lấn chuyến `SCHEDULED/IN_PROGRESS` khác của cùng xe hoặc tài xế ở cả 3 bước: `PUT assignment`, `PATCH` dời giờ chuyến nháp đã gán, và `POST publish` (`409 Conflict`). Đổi xe khi chuyến đã có booking yêu cầu sơ đồ ghế giống hệt. Đánh dấu phân công cũ `REPLACED`, ghi Observer `ASSIGNED`. | App + DB 4NF (`trip_vehicle_assignments`, `trip_driver_assignments`) |
| **BR-24** | Lọc Đơn đặt 7 tab Strategy & Cô lập Khách hàng | `GET /bus-companies/{id}/bookings` hỗ trợ lọc `viewStatus`, `routeId`, `tripId`, `customerId`, `fromDate`/`toDate` (`createdAt`), `departureFrom`/`departureTo` (`departureAt`), `q` kèm phân trang; `statusCounts` (7 tab) tính trên cùng tập lọc nền (`baseSpec`). Danh sách/chi tiết khách chỉ trả dữ liệu thuộc đúng `companyId`. | App (`BookingViewFilterRegistry`, `BookingServiceImpl`) |
| **BR-25** | Luồng xử lý Sự cố Admin | Chỉ nhận xử lý (`start`) từ `OPEN → IN_PROGRESS` với `assignedToUserId` là `COMPANY_ADMIN` `ACTIVE` cùng hãng và `plannedAction` không rỗng. Đóng (`resolve`) sang `RESOLVED` bắt buộc `actualAction`, `resolutionNote`; sự cố đã `RESOLVED` không cho sửa/mở lại (`409`). | App (`CompanyIncidentService`) |
| **BR-26** | Thống kê Dashboard & Đối soát Doanh thu | Mốc `from`/`to` theo `bus_companies.timezone` (`from > to` → `400`). So sánh kỳ trước trả `null` nếu kỳ trước = `0`. Tách bạch giá trị vé `CONFIRMED` (`expectedRevenue`) và tổng thực thu từ toàn bộ `ticket_collections` của chuyến trong kỳ (`collectedRevenue`, bao gồm cả vé/chuyến chuyển sang `CANCELLED` sau khi thu tiền để đối soát hoàn tiền), tính `difference = collectedRevenue - expectedRevenue` và đếm `mismatchedTrips`. | App (`DashboardService`, `RevenueService`) |
| **BR-27** | Quản lý Admin Nhà xe & Anti-Lockout | Không cho tự khóa chính mình (`adminId == currentUser.id`) và không cho khóa `COMPANY_ADMIN` hoạt động cuối cùng của hãng (`409 Conflict`). Khi khóa (`SUSPENDED`) hoặc reset mật khẩu → thu hồi ngay toàn bộ `auth_sessions`. | App (`CompanyAdminService`) |

---

## 3. Tổ chức Chi tiết theo cây `FN → UC → US → AC (Happy Path & Edge Case) → BR → TC`

---

### `FN-01`: Xác thực, Phân quyền & Hồ sơ (`Feature 01` — Sprint 1)

#### `UC-01`: Đăng ký tài khoản
- **`US-01.1`**: Là Khách vãng lai, tôi muốn đăng ký tài khoản bằng họ tên, SĐT, email và mật khẩu để có thể đặt vé ngay.
  - **Business Rules liên quan:** `BR-01`, `BR-02`
  - **Acceptance Criteria:**
    - `AC-01.1.1` `[Happy Path]`: Nhập đủ `fullName`, `phone` hợp lệ (≥ 9 số), `email` đúng định dạng, `password` hợp lệ → tạo user `ACTIVE`, hash BCrypt, trả `200/201`. (`TC-01.1.1`)
    - `AC-01.1.2` `[Edge Case]`: SĐT hoặc Email đã tồn tại (kể cả khác định dạng hoa/thường hoặc có khoảng trắng/dấu gạch) → chuẩn hóa và từ chối `409 Conflict` (`USER_EXITS`). (`TC-01.1.2`)
    - `AC-01.1.3` `[Edge Case]`: Thiếu trường bắt buộc hoặc SĐT/Email sai định dạng → trả `400 Bad Request`. (`TC-01.1.3`)

#### `UC-02`: Đăng nhập, Refresh Token & Đăng xuất Blacklist
- **`US-02.1`**: Là Người dùng (Khách hàng / Tài xế / Admin), tôi muốn đăng nhập bằng SĐT hoặc Email trong 1 API để nhận token, quyền và danh sách nhà xe.
  - **Business Rules liên quan:** `BR-01`, `BR-02`, `BR-03`
  - **Acceptance Criteria:**
    - `AC-02.1.1` `[Happy Path]`: Đăng nhập đúng `identifier` (SĐT hoặc Email) và `password` với tài khoản `ACTIVE` → trả `accessToken`, `refreshToken`, `user` (kèm `authorities[]`), `companies[]`, lưu SHA-256 hash vào `auth_sessions`. (`TC-02.1.1`)
    - `AC-02.1.2` `[Edge Case]`: Sai mật khẩu hoặc không tìm thấy tài khoản → trả `401 Unauthorized`. (`TC-02.1.2`)
    - `AC-02.1.3` `[Edge Case]`: Tài khoản có `account_status != ACTIVE` (đã khóa/đình chỉ) → từ chối `403 Forbidden` (`USER_DEACTIVATE`). (`TC-02.1.3`)
    - `AC-02.1.4` `[Edge Case]`: Đăng nhập sai quá 5 lần trong 15 phút → khóa tạm thời 15 phút, trả `429 Too Many Requests` (`Retry-After: 900`); đăng nhập thành công đặt lại bộ đếm. (`TC-02.1.4`)
- **`US-02.2`**: Là Người dùng đã đăng nhập, tôi muốn làm mới phiên (Refresh Rotation) và đăng xuất an toàn (Blacklist) để bảo vệ tài khoản.
  - **Business Rules liên quan:** `BR-03`, `BR-04`
  - **Acceptance Criteria:**
    - `AC-02.2.1` `[Happy Path]`: Gọi `/auth/refresh` với refresh token hợp lệ chưa thu hồi → đánh dấu `revoked_at` phiên cũ, phát cặp token mới. (`TC-02.2.1`)
    - `AC-02.2.2` `[Edge Case]`: Gọi `/auth/refresh` bằng refresh token đã thu hồi, hết hạn hoặc bị sửa → trả `401 Unauthorized`. (`TC-02.2.2`)
    - `AC-02.2.3` `[Happy Path]`: Gọi `/auth/logout` → thu hồi `auth_sessions` và ghi access token vào `blacklist_tokens`; request sau dùng lại access token đó bị chặn `401`. (`TC-02.2.3`)
    - `AC-02.2.4` `[Edge Case]`: Access token bị sửa chữ ký, sai secret, hết hạn hoặc sai định dạng → bị chặn `401`. (`TC-02.2.4`)

#### `UC-03`: Quản lý hồ sơ cá nhân
- **`US-03.1`**: Là Người dùng đã đăng nhập, tôi muốn xem và cập nhật thông tin cá nhân (`/me/profile`).
  - **Business Rules liên quan:** `BR-01`, `BR-05`
  - **Acceptance Criteria:**
    - `AC-03.1.1` `[Happy Path]`: Cập nhật `fullName`, `email`, `phone` hợp lệ → lưu thành công; nếu đổi `phone` thì reset `phone_verified_at = null`. (`TC-03.1.1`)
    - `AC-03.1.2` `[Edge Case]`: Đổi `phone` hoặc `email` trùng với tài khoản khác → trả `409 Conflict`. (`TC-03.1.2`)

---

### `FN-02`: Tìm kiếm Chuyến & Đặt vé Khách hàng (`Feature 02`, `Feature 03` — Sprint 1 & 2)

#### `UC-04`: Tra cứu khu vực & Tìm kiếm chuyến xe công khai
- **`US-04.1`**: Là Khách vãng lai/Khách hàng, tôi muốn tra cứu danh mục khu vực và tìm chuyến xe theo điểm đi, điểm đến, ngày khởi hành.
  - **Business Rules liên quan:** `BR-06`
  - **Acceptance Criteria:**
    - `AC-04.1.1` `[Happy Path]`: Tìm chuyến theo `originAreaId`, `destinationAreaId`, `departureDate` → chỉ trả các chuyến `SCHEDULED + OPEN` của hãng `ACTIVE` còn hạn `bookingCutoffAt > now`. (`TC-04.1.1`)
    - `AC-04.1.2` `[Edge Case]`: Tìm kiếm với ký tự đặc biệt SQL LIKE (`%`, `_`, `!`) → được escape an toàn, không trả nhầm toàn bộ dữ liệu. (`TC-04.1.2`)
    - `AC-04.1.3` `[Edge Case]`: Chuyến đang `DRAFT`, đã `CANCELLED` hoặc đã qua giờ `bookingCutoffAt` → không xuất hiện trong kết quả công khai. (`TC-04.1.3`)

#### `UC-05`: Xem chi tiết chuyến & Sơ đồ ghế thời gian thực
- **`US-05.1`**: Là Khách vãng lai/Khách hàng, tôi muốn xem chi tiết chuyến kèm trạng thái ghế trống/đã đặt theo thời gian thực.
  - **Business Rules liên quan:** `BR-06`, `BR-07`
  - **Acceptance Criteria:**
    - `AC-05.1.1` `[Happy Path]`: Gọi `GET /trips/{id}?includeSeats=true` → tự động chạy `expireHolds`, trả sơ đồ ghế chính xác (`available = true` khi không có vé `HOLDING`/`CONFIRMED`). (`TC-05.1.1`)
    - `AC-05.1.2` `[Edge Case]`: Ghế từng bị giữ chỗ nhưng đã quá 5 phút chưa xác nhận → tự động chuyển `EXPIRED` và hiển thị `available = true`. (`TC-05.1.2`)

#### `UC-06`: Giữ ghế & Đặt vé (Anti-Double-Booking)
- **`US-06.1`**: Là Khách hàng đã đăng nhập, tôi muốn chọn 1–8 ghế để tạo đơn giữ chỗ 5 phút mà không bị trùng ghế.
  - **Business Rules liên quan:** `BR-07`, `BR-08`, `BR-09`, `BR-10`
  - **Acceptance Criteria:**
    - `AC-06.1.1` `[Happy Path]`: Chọn 1–8 ghế trống hợp lệ trên chuyến `SCHEDULED + OPEN` → tạo `Booking (HOLDING)` + `Tickets (HOLDING)`, `hold_expires_at = now + 5p`, giá vé tính từ `FarePricingStrategy`. (`TC-06.1.1`)
    - `AC-06.1.2` `[Edge Case — Concurrency]`: 2 luồng đặt đồng thời cùng 1 `seatId` → nhờ `PESSIMISTIC_WRITE` + `uk_tickets_active_seat`, đúng 1 luồng thành công (`200/201`), luồng còn lại nhận `409 Conflict` (không bán trùng, không giữ một phần). (`TC-06.1.2`)
    - `AC-06.1.3` `[Edge Case]`: Chọn > 8 hành khách, trùng `seatId` trong cùng request, hoặc `seatId` thuộc chuyến khác → bị từ chối `400`/`409`. (`TC-06.1.3`)
- **`US-06.2`**: Là Khách hàng, tôi muốn xác nhận đơn giữ chỗ trong vòng 5 phút để hoàn tất đặt vé.
  - **Business Rules liên quan:** `BR-11`
  - **Acceptance Criteria:**
    - `AC-06.2.1` `[Happy Path]`: Xác nhận đơn `HOLDING` còn hạn → chuyển `Booking` + `Tickets` sang `CONFIRMED`, ghi `confirmed_at`; gọi lại lần 2 vẫn trả kết quả cũ (idempotent). (`TC-06.2.1`)
    - `AC-06.2.2` `[Edge Case]`: Xác nhận khi `hold_expires_at <= now` → cập nhật đơn & vé sang `EXPIRED` (commit DB), giải phóng ghế và trả `409 Conflict`. (`TC-06.2.2`)
    - `AC-06.2.3` `[Edge Case]`: User khác cố xác nhận đơn không thuộc về mình → trả `404`/`403`. (`TC-06.2.3`)

#### `UC-07`: Xem lịch sử đặt vé & Hủy vé (Khách hàng)
- **`US-07.1`**: Là Khách hàng, tôi muốn xem lịch sử đặt vé của mình và hủy đơn để giải phóng ghế.
  - **Business Rules liên quan:** `BR-12`
  - **Acceptance Criteria:**
    - `AC-07.1.1` `[Happy Path]`: Xem `GET /me/bookings` (lọc `status`, `routeId`, `q`) và hủy đơn `HOLDING`/`CONFIRMED` của chính mình → chuyển `CANCELLED`, ghế lập tức trở về `available = true`. (`TC-07.1.1`)
    - `AC-07.1.2` `[Edge Case]`: Hủy đơn đã `EXPIRED` → trả `409 Conflict`; hủy lại đơn đã `CANCELLED` → idempotent trả `200 OK`. (`TC-07.1.2`)

---

### `FN-03`: Tác nghiệp Tài xế (`Feature 04` — Sprint 2)

#### `UC-08`: Xem lịch chạy & Thông tin xe được giao
- **`US-08.1`**: Là Tài xế, tôi muốn xem danh sách chuyến được phân công, thông tin xe kèm giấy tờ và cập nhật mã nhân viên của mình.
  - **Business Rules liên quan:** `BR-04`, `BR-13`
  - **Acceptance Criteria:**
    - `AC-08.1.1` `[Happy Path]`: Gọi `/me/driver-trips` và `/me/driver-vehicle` (1 API gộp `vehicle + documents + recentTrips`) → trả đúng dữ liệu chuyến/xe thuộc tài xế. (`TC-08.1.1`)
    - `AC-08.1.2` `[Edge Case]`: Tài xế cố tự sửa thông tin GPLX (`licenseNumber/Class/ExpiresOn`) qua `/me/driver-profile` → bị chặn `403 Forbidden`. (`TC-08.1.2`)

#### `UC-09`: Chấp nhận / Từ chối phân công chuyến
- **`US-09.1`**: Là Tài xế, tôi muốn chấp nhận hoặc từ chối lệnh phân công chuyến và cập nhật trạng thái chuẩn bị.
  - **Business Rules liên quan:** `BR-14`
  - **Acceptance Criteria:**
    - `AC-09.1.1` `[Happy Path]`: Chấp nhận phân công `ASSIGNED` trên chuyến `SCHEDULED` → chuyển `ACCEPTED`, cập nhật tiếp `PREPARING → ARRIVED`, ghi `TripHistoryEvent`. (`TC-09.1.1`)
    - `AC-09.1.2` `[Edge Case]`: Từ chối phân công nhưng bỏ trống `reason`, hoặc thao tác khi phân công không ở trạng thái `ASSIGNED` → trả `400`/`409`. (`TC-09.1.2`)

#### `UC-10`: Khởi hành, Đón khách, Thu tiền & Hoàn thành chuyến
- **`US-10.1`**: Là Tài xế, tôi muốn khởi hành, điểm danh đón/trả khách, xác nhận thu tiền mặt và hoàn thành chuyến.
  - **Business Rules liên quan:** `BR-15`, `BR-16`, `BR-17`
  - **Acceptance Criteria:**
    - `AC-10.1.1` `[Happy Path]`: Khởi hành (`SCHEDULED → IN_PROGRESS`) → điểm danh `WAITING_PICKUP → PICKED_UP → DROPPED_OFF` → thu tiền mặt (`ticket_collections`) → hoàn thành (`IN_PROGRESS → COMPLETED`) + Observer ghi `trip_history_events`. (`TC-10.1.1`)
    - `AC-10.1.2` `[Edge Case]`: Gọi thu tiền lặp lại **cùng số tiền** → idempotent trả biên nhận cũ; gọi lặp lại **khác số tiền** → chặn `409 Conflict`. (`TC-10.1.2`)
    - `AC-10.1.3` `[Edge Case]`: Khởi hành sớm quá 60 phút, `actualAt > now + 1p`, hoàn thành với `actual_arrival_at < actual_departure_at`, hoặc điểm danh khi chuyến chưa `IN_PROGRESS` → chặn `400`/`409`. (`TC-10.1.3`)

#### `UC-11`: Báo cáo sự cố chuyến xe
- **`US-11.1`**: Là Tài xế, tôi muốn gửi báo cáo sự cố dọc đường gắn với chuyến đang chạy để Admin tiếp nhận xử lý.
  - **Business Rules liên quan:** `BR-18`
  - **Acceptance Criteria:**
    - `AC-11.1.1` `[Happy Path]`: Tài xế đang được phân công hiệu lực gửi `POST /me/driver-trips/{tripId}/incidents` → tạo `TripIncident` trạng thái `OPEN`. (`TC-11.1.1`)
    - `AC-11.1.2` `[Edge Case]`: Tài xế không được phân công trên chuyến cố gửi báo cáo sự cố → bị chặn `403`/`404`. (`TC-11.1.2`)

---

### `FN-04`: Quản trị & Điều hành Nhà xe (`Feature 02` – `Feature 07` — Sprint 1, 2 & 3)

#### `UC-12`: Quản lý Tuyến đường & Chuyến xe
- **`US-12.1`**: Là Admin Nhà xe, tôi muốn tạo, sửa, ngừng khai thác tuyến đường và quản lý vòng đời chuyến xe (Tạo nháp, Sửa, Mở bán, Hủy, Xóa).
  - **Business Rules liên quan:** `BR-04`, `BR-19`, `BR-20`
  - **Acceptance Criteria:**
    - `AC-12.1.1` `[Happy Path]`: CRUD tuyến hợp lệ (trả kèm `tripCount`), tạo chuyến `DRAFT + CLOSED`, gán xe/tài xế, mở bán (`publish` → snapshot `trip_seats`, chuyển `SCHEDULED + OPEN`), tự động ghi `TripHistoryEvent`. (`TC-12.1.1`)
    - `AC-12.1.2` `[Edge Case]`: Tạo tuyến trùng điểm đi/đến hoặc trùng `code`; tạo chuyến sai thứ tự `bookingCutoffAt < departureAt < expectedArrivalAt`; xóa chuyến đã có booking/ticket/incident; hủy chuyến không có `reason` hoặc đã xuất bến → trả `400`/`409`. (`TC-12.1.2`)
    - `AC-12.1.3` `[Edge Case — Multi-Tenant]`: Admin hãng A truy cập/sửa tuyến hoặc chuyến của hãng B → chặn `403 Forbidden`. (`TC-12.1.3`)

#### `UC-13`: Quản lý Xe, Sơ đồ ghế, Giấy tờ & Tài xế
- **`US-13.1`**: Là Admin Nhà xe, tôi muốn quản lý đội xe, cấu hình sơ đồ ghế 1 tầng, cập nhật 4 loại giấy tờ xe và quản lý tài khoản tài xế.
  - **Business Rules liên quan:** `BR-04`, `BR-21`, `BR-22`
  - **Acceptance Criteria:**
    - `AC-13.1.1` `[Happy Path]`: Tạo xe + cấu hình sơ đồ ghế tại chỗ + cập nhật giấy tờ (`expiresOn >= issuedOn`) + tạo tài xế trả `temporaryPassword` 1 lần + khóa/mở/reset mật khẩu thu hồi `auth_sessions`. (`TC-13.1.1`)
    - `AC-13.1.2` `[Edge Case]`: Trùng biển số chuẩn hóa, cấu hình ghế cho xe `RETIRED`, trùng `seatCode`/`(rowNo, columnNo)`, xóa xe đã phân công chuyến, hoặc trùng `licenseNumber` → trả `400`/`409`. (`TC-13.1.2`)

#### `UC-14`: Phân công Xe & Tài xế (Chống trùng lịch)
- **`US-14.1`**: Là Admin Nhà xe, tôi muốn phân công hoặc thay đổi xe và tài xế cho chuyến mà không bị trùng lịch chạy.
  - **Business Rules liên quan:** `BR-04`, `BR-23`
  - **Acceptance Criteria:**
    - `AC-14.1.1` `[Happy Path]`: Phân công xe `ACTIVE` + tài xế `ACTIVE` cùng hãng không trùng giờ → lưu 2 bảng 4NF (`trip_vehicle_assignments`, `trip_driver_assignments`), thay thế phân công cũ sang `REPLACED`, ghi Observer `ASSIGNED`. (`TC-14.1.1`)
    - `AC-14.1.2` `[Edge Case]`: Xe hoặc tài xế bị chồng lấn khung giờ `[departureAt, expectedArrivalAt]` với chuyến `SCHEDULED/IN_PROGRESS` khác, hoặc đổi xe có sơ đồ ghế khác khi chuyến đã có booking → trả `409 Conflict`. (`TC-14.1.2`)

#### `UC-15`: Quản lý Đơn đặt 7 tab & Danh sách Khách hàng
- **`US-15.1`**: Là Admin Nhà xe, tôi muốn xem, tìm kiếm, lọc đơn đặt theo 7 tab trạng thái, khách hàng, ngày tạo, ngày khởi hành và hủy đơn khi cần.
  - **Business Rules liên quan:** `BR-04`, `BR-12`, `BR-24`
  - **Acceptance Criteria:**
    - `AC-15.1.1` `[Happy Path]`: Gọi `GET /bus-companies/{companyId}/bookings` với `viewStatus`, `customerId`, `departureFrom`/`departureTo`, `fromDate`/`toDate`, `routeId`, `tripId`, `q` → trả gộp `{ page, statusCounts (7 tab scope theo baseSpec), statistics }` trong 1 API. (`TC-15.1.1`)
    - `AC-15.1.2` `[Edge Case]`: Lọc theo `customerId` cụ thể (deep link từ màn Khách hàng) → cả `page` và `statusCounts` chỉ tính đơn của khách đó trong hãng; Admin hủy đơn bỏ trống `reason` → `400 Bad Request`; hủy đơn `EXPIRED` → `409 Conflict`. (`TC-15.1.2`)
    - `AC-15.1.3` `[Edge Case]`: Phân loại chính xác 7 tab `BookingViewStatus` (kể cả đơn `HOLDING` đã quá `hold_expires_at` phải rơi vào tab `EXPIRED`). (`TC-15.1.3`)

#### `UC-16`: Tiếp nhận & Xử lý Sự cố chuyến xe (Admin)
- **`US-16.1`**: Là Admin Nhà xe, tôi muốn xem sự cố gắn trên chuyến, nhận xử lý (`OPEN → IN_PROGRESS`) và đóng sự cố (`IN_PROGRESS → RESOLVED`).
  - **Business Rules liên quan:** `BR-04`, `BR-25`
  - **Acceptance Criteria:**
    - `AC-16.1.1` `[Happy Path]`: `PATCH .../incidents/{id}/start` lưu `assignedTo`, `plannedAction`, `startedAt` (`IN_PROGRESS`); `PATCH .../resolve` lưu `actualAction`, `resolutionNote`, `resolvedAt` (`RESOLVED`) và tự giảm `openIncidents` trên Dashboard. (`TC-16.1.1`)
    - `AC-16.1.2` `[Edge Case]`: Chọn `assignedToUserId` không phải Admin `ACTIVE` của hãng → `400`; gọi `resolve` hoặc `start` lại trên sự cố đã `RESOLVED` → `409 Conflict`. (`TC-16.1.2`)

#### `UC-17`: Xem Dashboard & Đối soát Doanh thu
- **`US-17.1`**: Là Admin Nhà xe, tôi muốn xem tổng quan vận hành (7 khối) và báo cáo đối soát doanh thu (giá vé vs thực thu vs tiền công tài xế) trong 1 API mỗi màn.
  - **Business Rules liên quan:** `BR-04`, `BR-26`
  - **Acceptance Criteria:**
    - `AC-17.1.1` `[Happy Path]`: `GET .../dashboard/overview` trả đủ 7 khối (gồm `accountStats`, `openIncidents`); `GET .../reports/revenue/overview` trả `report`, `analytics`, `byRoute`, `reconciliation` với `difference` và `mismatchedTrips` chính xác. (`TC-17.1.1`)
    - `AC-17.1.2` `[Edge Case]`: Truyền `from > to` → `400 Bad Request`; giá trị kỳ trước = `0` → `*ChangePct = null` (không chia cho 0). (`TC-17.1.2`)

#### `UC-18`: Quản lý Tài khoản Admin Nhà xe (Anti-Lockout)
- **`US-18.1`**: Là Admin Nhà xe, tôi muốn tạo, sửa, khóa/mở khóa và đặt lại mật khẩu tài khoản Admin khác trong hãng mà không làm mất quyền truy cập toàn hãng.
  - **Business Rules liên quan:** `BR-01`, `BR-04`, `BR-27`
  - **Acceptance Criteria:**
    - `AC-18.1.1` `[Happy Path]`: Tạo Admin mới trả `temporaryPassword` 1 lần (đăng nhập được ngay); reset mật khẩu hoặc khóa Admin phụ thu hồi toàn bộ `auth_sessions` cũ (refresh token cũ trả `401`). (`TC-18.1.1`)
    - `AC-18.1.2` `[Edge Case — Anti-Lockout]`: Tự khóa chính mình (`selfId`) hoặc khóa `COMPANY_ADMIN` hoạt động cuối cùng của hãng → chặn `409 Conflict`. (`TC-18.1.2`)

---

## 4. Ma trận Truy xuất 2 chiều (Requirements Traceability Matrix — RTM)

### 4.1. Bảng Truy xuất Xuôi (`FN → UC → US → AC → BR → TC`)

| FN | UC | US | AC (Happy Path / Edge Case) | BR (BS) | TC | Suite kiểm thử tự động (54 file / 50 suite / 347 lượt thực thi; trước V4: 27 suite / 141 `@Test`) |
|---|---|---|---|---|---|---|
| `FN-01` | `UC-01` | `US-01.1` | `AC-01.1.1`, `AC-01.1.2`, `AC-01.1.3` | `BR-01`, `BR-02` | `TC-01.1.1..3` | `UT-01` (`NormalizationUtilsTest`), `UT-07` (`AuthServiceImplTest`), `E2E-01` (`AuthAndTripIntegrationTests`) |
| `FN-01` | `UC-02` | `US-02.1`, `US-02.2` | `AC-02.1.1..4`, `AC-02.2.1..4` | `BR-01`, `BR-02`, `BR-03`, `BR-04` | `TC-02.1.1..4`, `TC-02.2.1..4` | `UT-02` (`JwtServiceTest`), `UT-07` (`AuthServiceImplTest`), `LoginAttemptServiceTest`, `AuthLoginThrottleIntegrationTests`, `E2E-01`, `E2E-04` (`AuthRbacNegativeIntegrationTests`) |
| `FN-01` | `UC-03` | `US-03.1` | `AC-03.1.1`, `AC-03.1.2` | `BR-01`, `BR-05` | `TC-03.1.1..2` | `UT-08` (`ProfileServiceImplTest`), `E2E-01` (`AuthAndTripIntegrationTests`) |
| `FN-02` | `UC-04` | `US-04.1` | `AC-04.1.1..3` | `BR-06` | `TC-04.1.1..3` | `UT-01`, `UT-09` (`AreaServiceImplTest`), `E2E-01` (`AuthAndTripIntegrationTests`) |
| `FN-02` | `UC-05` | `US-05.1` | `AC-05.1.1`, `AC-05.1.2` | `BR-06`, `BR-07` | `TC-05.1.1..2` | `E2E-02` (`Sprint2BookingDriverDashboardTests`), `E2E-05` (`TripBookingEdgeIntegrationTests`) |
| `FN-02` | `UC-06` | `US-06.1`, `US-06.2` | `AC-06.1.1..3`, `AC-06.2.1..3` | `BR-07`..`BR-11` | `TC-06.1.1..4`, `TC-06.2.1..3` | `UT-03` (`FarePricingStrategyTest`), `UT-06` (`GlobalExceptionHandlerTest`), `UT-12` (`BookingServiceImplTest`), `PostgresSchemaIntegrationTest`, `PostgresTriggerIntegrationTest`, `PostgresConcurrencyIntegrationTest`, `E2E-02`, `E2E-05` |
| `FN-02` | `UC-07` | `US-07.1` | `AC-07.1.1`, `AC-07.1.2` | `BR-12` | `TC-07.1.1..3` | `UT-12` (`BookingServiceImplTest`), `BookingCancelRulesIntegrationTests`, `BookingCancelEdgeIntegrationTests`, `E2E-02`, `E2E-05` |
| `FN-03` | `UC-08` | `US-08.1` | `AC-08.1.1`, `AC-08.1.2` | `BR-04`, `BR-13` | `TC-08.1.1..2` | `UT-16` (`DriverServiceImplTest`), `E2E-02` (`Sprint2BookingDriverDashboardTests`) |
| `FN-03` | `UC-09` | `US-09.1` | `AC-09.1.1`, `AC-09.1.2` | `BR-14` | `TC-09.1.1..2` | `UT-16` (`DriverServiceImplTest`), `E2E-02`, `E2E-06` (`DriverIncidentLifecycleIntegrationTests`) |
| `FN-03` | `UC-10` | `US-10.1` | `AC-10.1.1..3` | `BR-15`, `BR-16`, `BR-17` | `TC-10.1.1..4` | `UT-05` (`TripHistoryEventListenerTest`), `UT-16` (`DriverServiceImplTest`), `PaymentCollectionConcurrencyTests`, `E2E-02`, `E2E-06` |
| `FN-03` | `UC-11` | `US-11.1` | `AC-11.1.1`, `AC-11.1.2` | `BR-18` | `TC-11.1.1..2` | `UT-16` (`DriverServiceImplTest`), `E2E-03` (`Sprint3AdminAndIncidentIntegrationTests`), `E2E-06` |
| `FN-04` | `UC-12` | `US-12.1` | `AC-12.1.1..3` | `BR-04`, `BR-19`, `BR-20` | `TC-12.1.1..3` | `UT-05`, `UT-06`, `UT-10` (`RouteServiceImplTest`), `UT-11` (`TripServiceImplTest`), `E2E-01`, `E2E-04`, `E2E-05` |
| `FN-04` | `UC-13` | `US-13.1` | `AC-13.1.1`, `AC-13.1.2` | `BR-04`, `BR-21`, `BR-22` | `TC-13.1.1..2` | `UT-14` (`VehicleServiceImplTest`), `UT-15` (`CompanyDriverServiceImplTest`), `E2E-02` |
| `FN-04` | `UC-14` | `US-14.1` | `AC-14.1.1`, `AC-14.1.2` | `BR-04`, `BR-23` | `TC-14.1.1..3` | `UT-11` (`TripServiceImplTest`), `TripAssignmentOverlapIntegrationTests`, `TripPublishConflictIntegrationTests`, `TripPublishIdempotencyTest`, `E2E-02` (`Sprint2BookingDriverDashboardTests`) |
| `FN-04` | `UC-15` | `US-15.1` | `AC-15.1.1..3` | `BR-04`, `BR-12`, `BR-24` | `TC-15.1.1..3` | `UT-04` (`BookingViewFilterRegistryTest`), `UT-12`, `UT-13` (`CompanyCustomerServiceImplTest`), `E2E-02` |
| `FN-04` | `UC-16` | `US-16.1` | `AC-16.1.1`, `AC-16.1.2` | `BR-04`, `BR-25` | `TC-16.1.1..2` | `UT-20` (`CompanyIncidentServiceImplTest`), `E2E-03`, `E2E-06` |
| `FN-04` | `UC-17` | `US-17.1` | `AC-17.1.1`, `AC-17.1.2` | `BR-04`, `BR-26` | `TC-17.1.1..3` | `UT-17` (`DashboardServiceImplTest`), `UT-18` (`RevenueServiceImplTest`), `RevenueCancelledCollectedTest`, `E2E-02`, `E2E-03` |
| `FN-04` | `UC-18` | `US-18.1` | `AC-18.1.1`, `AC-18.1.2` | `BR-01`, `BR-04`, `BR-27` | `TC-18.1.1..2` | `UT-19` (`CompanyAdminServiceImplTest`), `E2E-03` (`Sprint3AdminAndIncidentIntegrationTests`) |

### 4.2. Bảng Truy xuất Ngược khi phát sinh lỗi (`TC → AC → US → BR/BS`)

| Suite kiểm thử tự động | Ca kiểm thử chi tiết (`TC`) | Khi fail → Kiểm tra `AC` | Thuộc `US` / `UC` | Quy tắc nghiệp vụ (`BR` / `BS`) | Thành phần Code chịu trách nhiệm |
|---|---|---|---|---|---|
| `UT-01` (`NormalizationUtilsTest`) | `TC-01.1.2`, `TC-04.1.2` | `AC-01.1.2`, `AC-04.1.2` | `US-01.1`, `US-04.1` | `BR-01`, `BR-06` | `NormalizationUtils` |
| `UT-02` (`JwtServiceTest`) | `TC-02.2.4` | `AC-02.2.4` | `US-02.2` (`UC-02`) | `BR-03` | `JwtService`, `JwtAuthenticationFilter` |
| `UT-03` (`FarePricingStrategyTest`) | `TC-06.1.1` | `AC-06.1.1` | `US-06.1` (`UC-06`) | `BR-10` | `FarePricingStrategy`, `TripFarePricingStrategy` |
| `UT-04` (`BookingViewFilterRegistryTest`) | `TC-15.1.3` | `AC-15.1.3` | `US-15.1` (`UC-15`) | `BR-24` | `BookingViewFilterRegistry`, `BookingServiceImpl` |
| `UT-05` (`TripHistoryEventListenerTest`) | `TC-10.1.1`, `TC-12.1.1` | `AC-10.1.1`, `AC-12.1.1` | `US-10.1`, `US-12.1` | `BR-15`, `BR-20`, `BR-23` | `TripHistoryEventListener` |
| `UT-06` (`GlobalExceptionHandlerTest`) | `TC-06.1.2`, `TC-12.1.3` | `AC-06.1.2`, `AC-12.1.3` | `US-06.1`, `US-12.1` | `BR-04`, `BR-09` | `GlobalExceptionHandler` |
| `UT-07..20` (14 `ServiceImplTest`) | `TC-01.1.1`..`TC-18.1.2` | `AC-01.1.1`..`AC-18.1.2` | `US-01.1`..`US-18.1` | `BR-01`..`BR-27` | 14 lớp `*ServiceImpl` tương ứng |
| `E2E-01` (`AuthAndTripIntegrationTests`) | `TC-01..04`, `TC-12` | `AC-01.1..04.1`, `AC-12.1` | `US-01.1`..`US-04.1`, `US-12.1` | `BR-01..06`, `BR-19`, `BR-20` | `AuthServiceImpl`, `RouteServiceImpl`, `TripServiceImpl` |
| `E2E-02` (`Sprint2BookingDriverDashboardTests`) | `TC-05..10`, `TC-13..15`, `TC-17` | `AC-05.1..10.1`, `AC-13.1..15.1`, `AC-17.1` | `US-05.1`..`US-10.1`, `US-13.1..15.1`, `US-17.1` | `BR-07..17`, `BR-21..24`, `BR-26` | `BookingServiceImpl`, `DriverServiceImpl`, `VehicleServiceImpl`, `DashboardServiceImpl`, `RevenueServiceImpl` |
| `E2E-03` (`Sprint3AdminAndIncidentIntegrationTests`) | `TC-11`, `TC-16..18` | `AC-11.1`, `AC-16.1..18.1` | `US-11.1`, `US-16.1..18.1` | `BR-04`, `BR-18`, `BR-25..27` | `CompanyAdminServiceImpl`, `CompanyIncidentServiceImpl`, `DashboardServiceImpl` |
| `E2E-04` (`AuthRbacNegativeIntegrationTests`) | `TC-02.2.4`, `TC-12.1.3` | `AC-02.2.4`, `AC-12.1.3` | `US-02.2`, `US-12.1` | `BR-03`, `BR-04` | `SecurityConfig`, `JwtAuthenticationFilter`, `CompanyAuthorization` |
| `E2E-05` (`TripBookingEdgeIntegrationTests`) | `TC-06.1.3`, `TC-07.1.2`, `TC-12.1.2` | `AC-06.1.3`, `AC-07.1.2`, `AC-12.1.2` | `US-06.1`, `US-07.1`, `US-12.1` | `BR-08`, `BR-12`, `BR-20` | `TripServiceImpl`, `BookingServiceImpl` |
| `E2E-06` (`DriverIncidentLifecycleIntegrationTests`) | `TC-09..11`, `TC-16` | `AC-09.1..11.1`, `AC-16.1` | `US-09.1..11.1`, `US-16.1` | `BR-14..18`, `BR-25` | `DriverServiceImpl`, `CompanyIncidentServiceImpl` |

### 4.3. Bổ sung v4 — 5 AC trước đây chỉ test tay nay có test tự động (F-16/F-24/F-35)

| AC | Hành vi | Test tự động (v4, chạy trên main) |
|---|---|---|
| `AC-14.1.2` | Gán/publish/đổi giờ trùng lịch xe/tài xế → `409`; 2 DRAFT trùng giờ chỉ 1 publish thành công | `TripAssignmentOverlapIntegrationTests` (`assignSameVehicleOverlappingScheduledTrip_returnsConflict`, `assignSameDriverOverlappingScheduledTrip_returnsConflict`, `twoDraftsSameWindowCanBothBeAssigned_thenOnlyOnePublishes`, `updateDraftScheduleIntoOverlap_returnsConflictAndKeepsOldTimes`) + `TripPublishConflictIntegrationTests.concurrentPublishOfTwoOverlappingDrafts_exactlyOneSucceeds` |
| `AC-06.2.2` | Xác nhận khi `hold_expires_at <= now` → `EXPIRED`, ghế mở, `409` | `BookingHoldConfirmIntegrationTests.confirmAfterHoldExpired_returnsConflictAndReleasesSeat` + `BookingExpiryPolicyIntegrationTests.confirmExactlyAtHoldExpiry_isRejected` |
| `AC-10.1.3` | Xuất bến sớm quá 60' → `409`; `actualAt > now+1'` → `400`; hoàn thành khi `actualArrival < actualDeparture` → `409` | `TripDepartureRulesIntegrationTests` (`departMoreThanSixtyMinutesEarly_returnsConflictAndStaysScheduled`, `departWithinSixtyMinuteWindow_succeedsAndRecordsActualDeparture`, `actualAtMoreThanOneMinuteInFuture_returnsBadRequest`, `completeBeforeActualDeparture_returnsConflictAndStaysInProgress`) |
| `AC-07.1.2` | Hủy đơn `EXPIRED` → `409`; hủy lần 2 idempotent giữ `cancelledAt` | `BookingHoldConfirmIntegrationTests` (`confirmWhenBookingExpired_returnsConflict`, `cancelTwice_isIdempotentAndKeepsCancelledAt`) |
| `AC-06.1.2` | Hai khách đặt đồng thời một ghế chỉ 1 thành công | `PostgresConcurrencyIntegrationTest.tenConcurrentBookingRequestsForOneSeat_exactlyOneSucceeds` + `PostgresSchemaIntegrationTest.ukTicketsActiveSeat_blocksSecondActiveTicketOnSameSeat` |
