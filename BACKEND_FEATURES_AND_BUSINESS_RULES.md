# Đặc Tả Tính Năng, Đầu Việc Code & Quy Tắc Nghiệp Vụ Backend (Sprint 1, Sprint 2 & Sprint 3)

> **Tổ chức theo ID & Ma trận truy xuất 2 chiều (`FN → UC → US → AC / BR → TC`):** Xem bản đặc tả phân cấp đầy đủ kèm Happy Path / Edge Cases và truy xuất ngược tại [docs/REQUIREMENTS_TRACEABILITY.md](docs/REQUIREMENTS_TRACEABILITY.md).

Tài liệu này được tổng hợp trực tiếp từ cả **3 repo Frontend** (`ViVuViet-frontend-user` — Khách hàng, `ViVuViet-frontend-admin` — Admin Nhà xe, `ViVuViet-frontend-driver` — Tài xế), đối chiếu với lộ trình **3 Sprint (11 hạng mục)** của nhóm, thiết kế Database **4NF (22 bảng + 8 file Flyway `V1..V8`)** và đặc tả **API tối ưu (1–2 API / màn hình)**.

---

## 0. Bản đồ tổng thể 3 Sprint (Hạng mục ↔ Database ↔ Design Patterns)

| Sprint | Hạng mục | Trọng tâm Backend cần code | Flyway Migration | Design Pattern áp dụng |
|---|---|---|---|---|
| **Sprint 1** | **1.1** Setup & Architecture | Spring Boot 4, Java 17, PostgreSQL, Flyway, Docker, OpenAPI, `BaseResponse`, `GlobalExceptionHandler` | — | **Singleton**, **MVC** |
| **Sprint 1** | **1.2** Thiết kế CSDL (4NF) | 22 bảng chuẩn 4NF, Partial Unique Index, 5 Trigger toàn vẹn liên bảng | `V1` → `V7` | **Repository** |
| **Sprint 1** | **F1 (`1.3`)** Xác thực & Phân quyền | Đăng ký, Đăng nhập (gộp `user + companies`), Refresh Rotation, Logout + Blacklist, Profile, JWT Multi-Tenant | `V1`, `V2` | **Singleton**, **MVC** |
| **Sprint 1** | **F2 (`1.4`)** Tuyến đường & Chuyến xe | Khu vực (`areas`), CRUD Tuyến, CRUD/Publish/Cancel Chuyến, Tìm kiếm công khai, Nhật ký sự kiện chuyến | `V3`, `V5` | **Observer** (`ApplicationEventPublisher` → `trip_history_events`) |
| **Sprint 1** | **1.5** Tích hợp & Demo S1 | `DemoDataSeeder`, Integration Test cho Auth / Route / Trip | — | — |
| **Sprint 2** | **F3 (`2.1`)** Đặt vé & Chỗ ngồi | Giữ ghế 5 phút (lock chống trùng), Xác nhận, Hủy đơn (Khách & Admin), Quản lý Đơn đặt (7 tab), Khách hàng | `V6`, `V7` | **Strategy** (`FarePricingStrategy`, `BookingViewFilterStrategy`) |
| **Sprint 2** | **F4 (`2.2`)** Xe, Tài xế, Phân công & Điều hành | CRUD Xe + Sơ đồ ghế + 4 loại Giấy tờ, CRUD/Khóa/Reset MK Tài xế, Phân xe & Phân tài xế riêng biệt, App Tài xế (nhận/chạy/đón/trả/thu tiền/sự cố) | `V2`, `V4`, `V5`, `V6`, `V7` | **Observer**, **Repository** |
| **Sprint 2** | **F5 (`2.3`)** Tổng quan, Doanh thu & Demo S2 | Dashboard Overview (1 API), Doanh thu & Đối soát thực thu (1 API), Test toàn trình + Concurrency Test + Docker Deploy | — | **Strategy** |
| **Sprint 3** | **F6 (`3.1`)** Dashboard mở rộng & Quản lý Tài khoản Admin | Mở rộng khối `accountStats` (7 khối Dashboard), CRUD/Khóa/Mở khóa/Reset MK Admin nhà xe (Anti-Lockout + thu hồi `auth_sessions`) | `V1`, `V2`, `V5`, `V6` | **MVC**, **Repository** |
| **Sprint 3** | **F7 (`3.2`)** Xử lý & Đóng Sự cố Chuyến xe | Mở rộng `trip_incidents`, nhúng `activeIncident`/`incidents[]` vào Trip API, nhận xử lý (`OPEN → IN_PROGRESS`) & đóng sự cố (`RESOLVED`) | `V8` | **MVC**, **Repository** |
| **Sprint 3** | **3.3** Tích hợp 3 FE, Kiểm thử Hồi quy & Release | 54 file / 50 suite / 347 lượt thực thi (14/14 `ServiceImpl`, 16 ca PostgreSQL 16 Testcontainers & 20/20 Mutation), GitHub Actions CI, Docker & Render Deploy | `V1` → `V8` | — |

---

## PHẦN 1 — SPRINT 1: NỀN TẢNG & QUẢN LÝ DANH MỤC

### Setup & Database (`1.1` & `1.2`): Khởi tạo dự án, Hạ tầng & Database 4NF (`V1..V7`)

#### Cần code những gì
1. **Cấu hình Maven (`pom.xml`):** `spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-flyway` + `flyway-database-postgresql`, `postgresql`, `springdoc-openapi-starter-webmvc-ui`, `lombok`, `h2` (test).
2. **Cấu hình môi trường:** `application.properties` (`spring.flyway.enabled=true`, `spring.jpa.hibernate.ddl-auto=validate`), `application-docker.properties`, `application-test.properties` (`spring.flyway.enabled=false`, H2), `Dockerfile`, `compose.yaml`, `.env.example`.
3. **Khung API chuẩn:** `BaseRequest<T>` (`wsRequest`), `BaseResponse<T>` (`code`, `message`, `wsResponse`), `PageResponse<T>`, `ApplicationCode` (`0..6`), `ApplicationException`, `GlobalExceptionHandler`.
4. **7 file Flyway Migration** tại `src/main/resources/db/migration/` theo đúng [docs/DATABASE.md](docs/DATABASE.md):
   - `V1__init_auth_module.sql` (`users`, `auth_sessions`, `blacklist_tokens`)
   - `V2__init_company_hr_module.sql` (`bus_companies`, `company_members`, `company_member_roles`, `driver_profiles` đã gộp `license_*` và giữ `employee_code` cho màn hồ sơ `ViVuViet-frontend-driver`)
   - `V3__init_area_route_module.sql` (`areas`, `routes`)
   - `V4__init_vehicle_seat_layout_module.sql` (`vehicles`, `vehicle_documents`, `seat_layouts`, `seat_layout_seats`)
   - `V5__init_trip_operation_module.sql` (`trips`, `trip_vehicle_assignments`, `trip_driver_assignments`, `trip_history_events`, `trip_incidents`)
   - `V6__init_booking_ticket_module.sql` (`trip_seats`, `bookings`, `tickets`, `ticket_collections`)
   - `V7__init_integrity_triggers.sql` (5 Trigger toàn vẹn liên bảng)

---

### Feature 01 (`1.3`): Xác thực, Phân quyền & Hồ sơ (`Auth & Profile`)

#### Cần code những gì
- **Entities:** `UserAccount`, `AuthSession`, `BlacklistToken`, `BusCompany`, `CompanyMember`, `CompanyMemberRole`.
- **Security:** `JwtService` (ký/verify HS256), `JwtAuthenticationFilter` (check blacklist + nạp authorities), `CompanyAuthorization` (kiểm tra quyền `COMPANY_ADMIN:<companyId>` / `DRIVER:<companyId>`), `SecurityConfig`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`.
- **Services & Controllers:** `AuthController` (`/auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`), `MeController` (`/me`, `/me/companies`, `/me/profile`), `BlacklistCleanupService` (`@Scheduled` dọn token hết hạn).

#### Quy tắc nghiệp vụ (Business Rules)
1. **Đăng ký (`POST /auth/register`):**
   - Bắt buộc `fullName` (không rỗng), `password` (đủ độ dài, mã hóa bằng `BCryptPasswordEncoder`), `phone` (tối thiểu 9 chữ số, chuẩn hóa bỏ khoảng trắng/dấu gạch) và `email` (đúng định dạng, chuẩn hóa chữ thường).
   - Kiểm tra trùng `phone` và `email` → trả mã lỗi `USER_EXITS` (`409 Conflict`).
   - Tài khoản khách hàng đăng ký mới có `account_status = ACTIVE` để đặt vé ngay.
2. **Đăng nhập (`POST /auth/login`) — Tối ưu 1 API:**
   - Nhận `identifier` (chấp nhận cả SĐT lẫn Email) + `password`.
   - Từ chối nếu `account_status != ACTIVE` (`USER_DEACTIVATE`, `403`).
   - Sinh cặp `accessToken` + `refreshToken`; chỉ lưu **SHA-256 hash** của `refreshToken` vào `auth_sessions`.
   - **Trả gộp** `tokenType`, `accessToken`, `refreshToken`, `expiresIn`, `user` (`MeResponse` kèm `authorities[]`) và `companies[]` (`MyCompanyResponse[]`) để cả 3 Frontend đăng nhập chỉ tốn **1 API**.
2b. **Chống dò mật khẩu / Giới hạn đăng nhập sai (`BR-SEC-02`, F-14):**
   - Áp dụng cho `POST /auth/login` (không áp dụng cho `/auth/register`, `/auth/refresh`). Khóa đếm = `identifier` (chữ thường, đã trim) + `"|"` + IP client (phần tử đầu của `X-Forwarded-For` nếu có, ngược lại `remoteAddr`).
   - Cấu hình `app.auth.login.max-failed` (mặc định **5**) và `app.auth.login.lock-minutes` (mặc định **15**). Sai quá ngưỡng trong 1 cửa sổ 15 phút → khóa 15 phút; mọi request kế tiếp (kể cả đúng mật khẩu) trả `429 Too Many Requests` với `ApplicationCode.TOO_MANY_REQUESTS` (`code = 7`), header `Retry-After: 900`, message có số phút còn lại. Đăng nhập thành công reset bộ đếm.
   - Lưu in-memory (`LoginAttemptService`, `ConcurrentHashMap`), tự dọn entry hết hạn; không log mật khẩu hay identifier đầy đủ. Test: `LoginAttemptServiceTest` (12), `AuthLoginThrottleIntegrationTests` (9).

3. **Refresh Token Rotation & Logout:**
   - `POST /auth/refresh`: kiểm tra hash trong `auth_sessions` chưa `revoked_at` và `expires_at > now` → thu hồi session cũ (set `revoked_at = now`) và phát cặp token mới.
   - `POST /auth/logout`: thu hồi `auth_sessions` theo `refreshToken` và đưa hash của `accessToken` hiện tại vào `blacklist_tokens` (tới hết hạn `exp`).
4. **Phân quyền Multi-Tenant (Chống BOLA):**
   - Authorities có dạng `COMPANY_ADMIN:<companyId>` và `DRIVER:<companyId>`.
   - Mọi API `/bus-companies/{companyId}/...` bắt buộc user có `COMPANY_ADMIN:<companyId>`, `users.account_status = ACTIVE`, `company_members.status = ACTIVE` và `bus_companies.status = ACTIVE`.
   - Mọi API `/me/driver-...` bắt buộc user có vai trò `DRIVER` ở đúng 1 nhà xe đang `ACTIVE`.
5. **Hồ sơ cá nhân (`/me/profile`):**
   - Cho phép khách sửa `fullName`, `email`, `phone` (từng phần). Nếu đổi `phone` → kiểm tra không trùng user khác và reset `phone_verified_at = null`.
6. **Cấu hình JWT secret & dữ liệu demo (BR-SEC-01, BUG-03):**
   - `AUTH_JWT_SECRET` là chuỗi bí mật ký JWT HS256, **bắt buộc ≥ 32 bytes**. Ngoài profile `dev`/`test`, nếu secret rỗng hoặc trùng chuỗi mẫu công khai → `JwtService` ném `IllegalStateException` khi khởi tạo, ứng dụng **không khởi động** (fail-fast, không ký JWT bằng khóa công khai).
   - Ở profile `dev`/`test`: secret rỗng/placeholder → tự sinh khóa ephemeral 256-bit trong RAM kèm log `WARN`; token hợp lệ tại thời điểm chạy nhưng **mất hiệu lực sau khi restart** (mỗi lần sinh khóa mới).
   - `compose.yaml` bắt buộc `AUTH_JWT_SECRET: ${AUTH_JWT_SECRET:?AUTH_JWT_SECRET is required}`; hướng dẫn tạo secret: `openssl rand -base64 48` (xem [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)).
   - Dữ liệu demo (`DemoDataSeeder`) **mặc định bật ở mọi môi trường** (như `origin/main` — thiết kế phục vụ demo, **không phải bug**, cập nhật 2026-12-21): `app.seed.demo-data=${APP_SEED_DEMO_DATA:true}` trong `application.properties`/`compose.yaml`, seeder dùng `matchIfMissing=true`; seeder bị loại ở profile `test` và tắt được bằng cách đặt tường minh `APP_SEED_DEMO_DATA=false`.

---

### Feature 02 (`1.4`): Khu vực, Tuyến đường, Chuyến xe & Tìm kiếm công khai

#### Cần code những gì
- **Entities:** `Area`, `Route`, `Trip`, `TripHistoryEvent`.
- **Observer Pattern:** `TripStateChangedEvent` (chứa `trip`, `eventType`, `occurredAt`, `actor`, `description`) + `TripHistoryEventListener` (`@EventListener` tự động lưu vào `trip_history_events`).
- **Services & Controllers:**
  - `AreaController` (`GET /areas`)
  - `RouteController` (`GET/POST/PATCH /bus-companies/{companyId}/routes`)
  - `CompanyTripController` (`GET/POST/PATCH/DELETE .../trips`, `GET .../trips/form-options`, `GET .../trips/{id}`, `POST .../publish`, `POST .../cancel`)
  - `PublicTripController` (`GET /trips`, `GET /trips/{id}?includeSeats=true`, `GET /trips/{id}/seats`)

#### Quy tắc nghiệp vụ (Business Rules)
1. **Khu vực (`GET /areas`):**
   - Chỉ trả các khu vực có `status = ACTIVE`; hỗ trợ lọc `keyword` (tìm theo tên/mã không phân biệt hoa thường), `parentId`, `type`.
2. **Tuyến đường (`routes`):**
   - `originAreaId != destinationAreaId` và cả 2 khu vực phải tồn tại & `ACTIVE`.
   - `code` chuẩn hóa in hoa, duy nhất trong phạm vi nhà xe (`uk_routes_company_code`).
   - `baseFareAmount > 0`, `distanceKm > 0`, `durationMinutes > 0`.
   - `GET .../routes` phải trả kèm `tripCount` (tổng số chuyến thuộc tuyến, đếm bằng 1 query `GROUP BY`, không N+1).
   - Không xóa vật lý tuyến; ngừng khai thác bằng cách `PATCH status = INACTIVE`.
3. **Chuyến xe (`trips`) — Vòng đời & Ràng buộc:**
   - **Tạo chuyến nháp (`POST .../trips`):**
     - Chỉ tạo từ tuyến `ACTIVE` thuộc cùng nhà xe.
     - `tripCode` chuẩn hóa in hoa, duy nhất toàn nhà xe (được bảo vệ thêm bằng Trigger `trg_trips_company_unique_code`).
     - `bookingCutoffAt` nếu không gửi mặc định bằng `departureAt - 30 phút`.
     - Bắt buộc `bookingCutoffAt < departureAt < expectedArrivalAt`.
     - `fareAmount`: nếu client không gửi → tự động copy từ `route.baseFareAmount`; `driverWage` mặc định `0` (`>= 0`).
     - Trạng thái khởi tạo: `status = DRAFT`, `salesStatus = CLOSED`. Bắn sự kiện `CREATED`.
   - **Cập nhật chuyến (`PATCH .../trips/{id}`):**
     - Chỉ cho sửa khi `status = DRAFT` và `salesStatus = CLOSED`.
     - Nếu đổi `departureAt` mà không gửi `expectedArrivalAt` / `bookingCutoffAt` → tự động dịch chuyển 2 mốc đó theo đúng độ lệch thời gian (`Duration shift`).
     - Nếu chuyến nháp đã phân công xe/tài xế, khung giờ mới không được chồng lấn chuyến `SCHEDULED / IN_PROGRESS` khác của xe/tài xế đó (`409 Conflict`).
   - **Mở bán chuyến (`POST .../trips/{id}/publish`):**
     - Idempotent: nếu đã `SCHEDULED + OPEN` thì hết hạn các giữ chỗ quá hạn và trả về trạng thái kèm `availableSeats` / `seatSummary` thực tế hiện tại.
     - Chỉ mở bán được từ `DRAFT + CLOSED`.
     - Điều kiện bắt buộc: `bookingCutoffAt > now`, `fareAmount > 0`, chuyến đã được phân xe (`ACTIVE`) có sơ đồ ghế khớp `passengerCapacity`, đã phân tài xế (`PRIMARY` đang `ACTIVE`), và khung giờ không chồng lấn chuyến `SCHEDULED / IN_PROGRESS` khác của cùng xe hoặc tài xế (`409 Conflict`).
     - Tự động snapshot lại `trip_seats` từ `seat_layout_seats`, chuyển sang `SCHEDULED + OPEN`, bắn sự kiện `PUBLISHED`.
   - **Hủy chuyến (`POST .../trips/{id}/cancel`):**
     - Bắt buộc gửi body hợp lệ có `reason` (không rỗng, tối đa 500 ký tự; thiếu/rỗng trả `400 Bad Request`), tùy chọn `description` (tối đa 2000 ký tự).
     - Chỉ hủy được khi `status IN (DRAFT, SCHEDULED)` và `actual_departure_at IS NULL`.
     - Khóa `Trip` và toàn bộ `Booking` thuộc chuyến → đơn `HOLDING` quá hạn chuyển `EXPIRED`, đơn `HOLDING`/`CONFIRMED` còn hạn chuyển `CANCELLED` (đồng bộ sang toàn bộ `tickets` con).
     - Chuyển `status = CANCELLED`, `salesStatus = CLOSED`, lưu `cancelled_at`, bắn sự kiện `CANCELLED`.
   - **Xóa chuyến (`DELETE .../trips/{id}`):**
     - Chỉ cho xóa vật lý chuyến `DRAFT + CLOSED` và **chưa từng có** `bookings`, `tickets`, hay `trip_incidents`.
   - **Tối ưu API danh sách (`GET .../trips` — 1 API):**
     - Trả sẵn `assignment` (xe + tài xế `PRIMARY` + `assignmentStatus`) và `seatSummary` (`totalSeats`, `confirmedSeats`, `heldSeats`, `bookedSeats`, `availableSeats`, `occupancyRate`) bằng query tổng hợp — xóa bỏ hoàn toàn lỗi ~70 HTTP requests của FE Admin.
4. **Tìm kiếm công khai (`GET /trips`, `GET /trips/{id}?includeSeats=true`):**
   - `GET /trips` bắt buộc đủ điểm đi, điểm đến và ngày khởi hành (hỗ trợ cả `originAreaId/destinationAreaId/departureDate` lẫn `origin_area_id/destination_area_id/departure_date`; thiếu trả `400 Bad Request`).
   - Chỉ trả chuyến thỏa mãn: `status = SCHEDULED`, `sales_status = OPEN`, `bus_companies.status = ACTIVE`, `departureAt` nằm trong ngày `departure_date` (theo múi giờ hãng `Asia/Ho_Chi_Minh`) và `bookingCutoffAt > now`; **không trả trường nội bộ `driverWage`**.
   - Trước khi trả danh sách ghế (`includeSeats=true`), tự động hết hạn các hold quá 5 phút (`expireHolds`), tính `available` dựa trên vé có `status IN (HOLDING, CONFIRMED)`, và trả hằng số `deck = 1`, `seatClass = "STANDARD"` cho FE `ViVuViet-frontend-user`.

---

## PHẦN 2 — SPRINT 2: NGHIỆP VỤ ĐẶT VÉ, ĐIỀU HÀNH & BÁO CÁO

### Feature 03 (`2.1`): Đặt vé, Giữ chỗ, Quản lý Đơn đặt & Khách hàng

#### Cần code những gì
- **Entities:** `TripSeat`, `Booking`, `Ticket`, `TicketCollection`.
- **Strategy Pattern:**
  - `FarePricingStrategy` (tính giá vé theo `trips.fare_amount` — `TripFarePricingStrategy` là chiến lược duy nhất đang chạy; giá vé luôn là giá gốc của chuyến).
  - `BookingViewFilterStrategy` (7 strategy tương ứng 7 tab `BookingViewStatus`: `BOOKED`, `PICKED_UP`, `COMPLETED`, `NO_SHOW`, `CANCELLED`, `HOLDING`, `EXPIRED`).
- **Services & Controllers:**
  - `CustomerBookingController` (`/me/bookings`, `/me/bookings/{id}`, `/confirm`, `/cancel`)
  - `CompanyBookingController` (`GET /bus-companies/{id}/bookings` gộp `page + statusCounts + statistics`, `GET .../bookings/{id}`, `POST .../bookings/{id}/cancel`)
  - `CompanyCustomerController` (`GET /bus-companies/{id}/customers`, `GET .../customers/{customerId}`)

#### Quy tắc nghiệp vụ (Business Rules)
1. **Tạo đơn giữ chỗ (`POST /me/bookings`):**
   - Yêu cầu đăng nhập (`customer_user_id` lấy từ JWT).
   - Số hành khách mỗi đơn: **tối thiểu 1, tối đa 8 người**; không được chọn trùng `seatId` trong cùng 1 đơn.
   - Bắt buộc `contactName`, `contactPhone` (chuẩn hóa đạt 9–15 chữ số; sai định dạng trả `400 Bad Request`); mỗi hành khách bắt buộc `passengerName`, `pickupAddress`, `dropoffAddress`, `seatId` (`passengerPhone` nếu nhập phải đạt 9–15 chữ số).
   - **Transaction & Chống bán trùng ghế (2 lớp bảo vệ):**
     1. Khóa dòng `Trip` bằng `PESSIMISTIC_WRITE`, kiểm tra chuyến đang `SCHEDULED + OPEN`, hãng `ACTIVE`, `bookingCutoffAt > now` và `departureAt > now`.
     2. Chạy `expireHolds(tripId, now)` để giải phóng các đơn `HOLDING` đã quá hạn.
     3. Xác minh toàn bộ `seatId` thuộc đúng `tripId` và chưa có vé `HOLDING` / `CONFIRMED`. Nếu bất kỳ ghế nào đã bị giữ → rollback toàn bộ, trả `409 Conflict` (không giữ một phần).
     4. Tính giá vé từ `FarePricingStrategy` (lưu snapshot vào `tickets.fare_amount`), sinh `bookingCode` (`BK` + 12 ký tự hex) và `ticketCode` (`TK` + 12 ký tự hex), đặt `hold_expires_at = now + 5 phút`, lưu `Booking` và `Tickets` trạng thái `HOLDING`.
     5. Partial Unique Index `uk_tickets_active_seat` ở PostgreSQL đảm bảo 100% không bao giờ xảy ra double-booking ngay cả khi nhiều node chạy song song.
2. **Xác nhận giữ chỗ (`POST /me/bookings/{id}/confirm`):**
   - Khóa `Booking` (chỉ chủ sở hữu mới xác nhận được).
   - Idempotent: nếu đã `CONFIRMED` → trả kết quả cũ.
   - Chặn `409 Conflict` nếu chuyến xe đã xuất bến hoặc không còn ở trạng thái `SCHEDULED + OPEN`.
   - Nếu `status = HOLDING` và `hold_expires_at <= now` → cập nhật `Booking` & `Tickets` sang `EXPIRED` (lưu xuống DB với `noRollbackFor`) rồi trả `409 Conflict`.
   - Nếu đang `HOLDING` còn hạn trên chuyến `SCHEDULED + OPEN` → chuyển `Booking` và toàn bộ `Tickets` sang `CONFIRMED`, ghi `confirmed_at = now`.
3. **Hủy đơn đặt vé (Khách hàng & Admin):**
   - Khách chỉ hủy được đơn của chính mình; Admin chỉ hủy được đơn thuộc hãng mình và **bắt buộc nhập `reason`** (lý do hủy của cả Khách lẫn Admin tối đa 500 ký tự, vượt trả `400 Bad Request`).
   - Không hủy được đơn đã `EXPIRED` (`409`); idempotent nếu đã `CANCELLED`.
   - Chặn hủy đơn (`409 Conflict`) khi chuyến xe đã xuất bến/hoàn thành (`IN_PROGRESS`, `COMPLETED`, `actual_departure_at != null`) hoặc hành khách đã lên xe (`PICKED_UP`, `DROPPED_OFF`).
   - **BR-12a — Hủy đơn sau khi thu tiền (F-01, F-42, TC-CAN-02..04):** Khách tự hủy đơn đã có `ticket_collections` → **chặn `409 Conflict`** ("Không thể tự hủy đơn đặt vé đã thu tiền, vui lòng liên hệ nhà xe"), dữ liệu không đổi. Admin vẫn được phép hủy trước giờ xuất bến (`200`); đơn/vé chuyển `CANCELLED` nhưng collection được giữ. Khoản đã thu **vẫn được ghi nhận** trong doanh thu thực thu (`collectedRevenue`) và được tách riêng ở `cancelledCollectedRevenue`/`cancelledCollectedTickets` để đối soát. **Hoàn tiền thực hiện thủ công ngoài hệ thống** (chưa có bảng refund trong phạm vi đồ án — quyết định D7); UI hiển thị "đã thu — chờ hoàn". Bảng trạng thái:

     | Hành động | Đơn chưa thu | Đơn đã thu (có `ticket_collections`) |
     |---|---|---|
     | Khách hủy (HOLDING/CONFIRMED, trước xuất bến) | `200` → CANCELLED, ghế mở | **`409`**, không đổi dữ liệu, collection còn |
     | Admin hủy (trước xuất bến) | `200` → CANCELLED, ghế mở | `200` → CANCELLED, collection còn, vẫn vào báo cáo thực thu + `cancelledCollected*` |
     | Hủy khi chuyến `IN_PROGRESS`/`COMPLETED`/đã xuất bến, vé `PICKED_UP`/`DROPPED_OFF`, đơn `EXPIRED` | **`409`** | **`409`** |
     | Hủy lần 2 đơn đã CANCELLED | `200` idempotent (giữ `cancelledAt`) | `200` idempotent |
     | Lý do hủy > 500 ký tự (khách hoặc admin) | **`400`** (không phải 409) | **`400`** |
     | Lý do khách null/rỗng | `200`, mặc định "Khách hàng tự hủy" | `409` (đã thu) |

   - Lý do hủy (khách hoặc admin) tối đa 500 ký tự; vượt quá trả `400 Bad Request` trước khi chạm DB (F-06, TC-VAL-06); Admin bắt buộc `reason` (rỗng → `400`).
   - Chuyển `Booking` và toàn bộ `Tickets` sang `CANCELLED`, ghi `cancelled_at = now`, `cancelled_by`, `cancellation_reason` → ghế tự động mở lại ngay lập tức (API phía Khách hàng không lộ UUID nội bộ `cancelledBy` / `collectedBy`).
4. **Quản lý Đơn đặt toàn hãng (`GET /bus-companies/{id}/bookings` — Tối ưu 1 API):**
   - Áp dụng bộ lọc đa điều kiện (`viewStatus`, `routeId`, `tripId`, `customerId`, `fromDate`/`toDate` theo `createdAt`, `departureFrom`/`departureTo` theo `departureAt`, `q`) kèm phân trang; `statusCounts` tự động tính theo cùng tập lọc nền (trừ `viewStatus`).
   - Trả gộp 1 lần gồm `{ page, statusCounts (đếm 7 tab), statistics (thống kê đơn/vé/giá trị trong ngày theo timezone hãng) }`.
5. **Quản lý Khách hàng (`GET /bus-companies/{id}/customers`):**
   - Chỉ liệt kê các `users` đã từng tạo ít nhất 1 `booking` tại nhà xe này; trả kèm `bookingCount` và `lastBookingAt`. Chi tiết khách hàng chỉ trả lịch sử booking tại đúng nhà xe đó (cô lập dữ liệu giữa các hãng).

---

### Feature 04 (`2.2`): Quản lý Xe, Sơ đồ ghế, Giấy tờ xe, Tài xế, Phân công & Điều hành Tài xế

#### Cần code những gì
- **Entities:** `Vehicle`, `VehicleDocument`, `SeatLayout`, `SeatLayoutSeat`, `DriverProfile`, `TripVehicleAssignment`, `TripDriverAssignment`, `TripIncident`.
- **Services & Controllers:**
  - `CompanyVehicleController` (`GET/POST/PATCH/DELETE .../vehicles`, `GET .../vehicles/{id}` gộp `seatLayout + documents[]`, `PUT .../seats`, `PUT .../documents/{type}`)
  - `CompanyDriverController` (`GET/POST/PATCH .../drivers`, `GET .../drivers/{id}` gộp `recentTrips[]`, `PATCH .../status`, `POST .../reset-password`)
  - `CompanyTripController` (`PUT .../trips/{tripId}/assignment`)
  - `DriverController` (`/me/driver-profile`, `/me/driver-trips`, `/me/driver-trips/{id}`, `/accept`, `/reject`, `/assignment-status`, `/status`, `/passengers/{ticketId}/status`, `/passengers/{ticketId}/collect-payment`, `/incidents`, `/me/driver-vehicle` gộp 3 khối)

#### Quy tắc nghiệp vụ (Business Rules)
1. **Đội xe (`vehicles`), Sơ đồ ghế (`seat_layouts`) & Giấy tờ xe (`vehicle_documents`):**
   - Biển số chuẩn hóa (`plate_normalized`: bỏ ký tự đặc biệt/khoảng trắng, in hoa), duy nhất trong nhà xe.
   - `passengerCapacity > 0`; nếu xe đã có sơ đồ ghế, khi sửa `passengerCapacity` phải khớp số ghế đã cấu hình.
   - **Đồng bộ `inspectionExpiresOn`:** Khi tạo/sửa xe có gửi `inspectionExpiresOn` → tự động **upsert** bản ghi `vehicle_documents (document_type = 'INSPECTION', expires_on = ...)` để duy trì 1 nguồn sự thật duy nhất (4NF).
   - **Cấu hình sơ đồ ghế (`PUT .../vehicles/{id}/seats`):**
     - Không cấu hình cho xe `RETIRED`.
     - Sơ đồ 1 tầng, `rowNo >= 1`, `columnNo >= 1`; không trùng `seatCode` và không trùng `(rowNo, columnNo)`.
     - Cập nhật **tại chỗ** trên bản ghi `seat_layouts` duy nhất của xe (`vehicle_id UNIQUE`) — tuyệt đối không sinh layout mồ côi; tự cập nhật `vehicles.passenger_capacity = seats.size()`.
   - **Giấy tờ xe (`PUT .../vehicles/{id}/documents/{type}`):**
     - Hỗ trợ đủ 4 loại: `REGISTRATION`, `INSPECTION`, `LIABILITY_INSURANCE`, `PHYSICAL_DAMAGE_INSURANCE`.
     - Nếu có cả `issuedOn` và `expiresOn` → `expiresOn >= issuedOn`.
     - Tính trạng thái hiệu lực động theo ngày hiện tại: `UNKNOWN` (thiếu ngày hết hạn), `NOT_YET_VALID` (`issuedOn > today`), `EXPIRED` (`expiresOn < today`), `VALID` (còn lại).
   - **Xóa xe:** Cấm xóa nếu xe đã từng được phân công chuyến (`trip_vehicle_assignments`) → hướng dẫn chuyển sang `RETIRED`.
2. **Quản lý Tài xế (Admin):**
   - **Quy tắc 1 tài xế – 1 nhà xe:** Mỗi `user_id` chỉ có tối đa 1 `driver_profiles` trên toàn hệ thống (khóa cứng bởi Trigger `trg_driver_profiles_single_company`).
   - **Tạo tài xế (`POST .../drivers`):**
     - Kiểm tra trùng `phone`, `email` và trùng `licenseNumber` (duy nhất toàn hệ thống); `licenseClass ∈ {B1, B2, C1, C, D1, D2, E}`.
     - Sinh mật khẩu ngẫu nhiên an toàn bằng `SecureRandom`, hash BCrypt, tạo đồng bộ `users (ACTIVE)` + `company_members (ACTIVE)` + `company_member_roles (DRIVER)` + `driver_profiles (ACTIVE)`.
     - Trả `temporaryPassword` **duy nhất 1 lần** trong response.
   - **Khóa / Mở khóa (`PATCH .../drivers/{id}/status`):**
     - `ACTIVE` ↔ `driver_profiles.status = ACTIVE`; `LOCKED` ↔ `driver_profiles.status = SUSPENDED` (kèm `status_note`).
     - Muốn mở khóa bắt buộc tài khoản `users` và `company_members` phải đang `ACTIVE`.
   - **Đặt lại mật khẩu (`POST .../drivers/{id}/reset-password`):**
     - Sinh mật khẩu tạm mới, cập nhật `users.password_hash`, `users.password_reset_at`, `users.password_reset_note`, và **thu hồi ngay toàn bộ `auth_sessions`** đang hoạt động của tài xế đó.
3. **Phân công Xe & Tài xế (`PUT .../trips/{tripId}/assignment`):**
   - Cấm phân công chuyến đã `COMPLETED` hoặc `CANCELLED`.
   - Kiểm tra xe `ACTIVE` thuộc hãng; kiểm tra tài xế có `users.ACTIVE` + `company_members.ACTIVE` + vai trò `DRIVER` + `driver_profiles.ACTIVE` thuộc cùng hãng.
   - **Chống trùng lịch chạy:** Kiểm tra khoảng `[departureAt, expectedArrivalAt]` của chuyến không chồng lấn với bất kỳ chuyến `SCHEDULED / IN_PROGRESS` nào khác mà xe hoặc tài xế đang được phân công hiệu lực.
   - **Tách 2 bảng 4NF & Giữ lịch sử:**
     - Nếu đổi xe: đánh dấu dòng `ACTIVE` cũ ở `trip_vehicle_assignments` sang `REPLACED` (`unassigned_at = now`), tạo dòng `ACTIVE` mới; đồng thời kiểm tra lại `trip_seats` (nếu chuyến đã có booking thì xe mới bắt buộc có sơ đồ ghế giống hệt xe cũ!).
     - Nếu đổi tài xế `PRIMARY`: đánh dấu dòng hiệu lực cũ ở `trip_driver_assignments` sang `REPLACED`, tạo dòng mới với `assignment_status = ASSIGNED`.
   - Bắn sự kiện `ASSIGNED` (Observer) ghi vào `trip_history_events`.
4. **Luồng Điều hành trên App Tài xế (`ViVuViet-frontend-driver`):**
   - **Nhận / Từ chối chuyến (`/accept`, `/reject`):** Chỉ áp dụng khi chuyến `SCHEDULED` và phân công đang `ASSIGNED`. Từ chối bắt buộc nhập `reason`. Bắn sự kiện `ACCEPTED` / `REJECTED`.
   - **Cập nhật chuẩn bị (`/assignment-status`):** Chỉ trước khi xuất bến (`trip.status = SCHEDULED`), chuyển tuần tự `ACCEPTED → PREPARING → ARRIVED`.
   - **Xuất bến & Hoàn thành (`/status`):**
     - `actualAt` mặc định `now`, không được vượt quá `now + 1 phút`.
     - Xuất bến: `SCHEDULED → IN_PROGRESS` (yêu cầu phân công đã được tài xế nhận), chỉ cho phép xuất bến trước `departureAt` tối đa `app.trip.max-early-departure-minutes` phút (mặc định `60` phút; nếu sớm hơn trả `409 Conflict`), ghi `actual_departure_at`, bắn sự kiện `STARTED`.
     - Hoàn thành: `IN_PROGRESS → COMPLETED`, kiểm tra `actual_arrival_at >= actual_departure_at`, ghi `actual_arrival_at`, bắn sự kiện `COMPLETED`.
   - **Đón / Trả hành khách (`/passengers/{ticketId}/status`):**
     - Chỉ thao tác khi chuyến `IN_PROGRESS` và vé `CONFIRMED`.
     - Chuyển trạng thái hợp lệ: `WAITING_PICKUP → PICKED_UP | NO_SHOW`; `PICKED_UP → DROPPED_OFF`. Ghi `boarded_at` khi `PICKED_UP` và `completed_at` khi `DROPPED_OFF`.
   - **Xác nhận thu tiền mặt (`/passengers/{ticketId}/collect-payment`) — BR-17 (F-29, D6, TC-VAL-05 đổi kỳ vọng):**
     - `collectedAmount > 0`; chỉ thu trên vé `CONFIRMED` thuộc chuyến `SCHEDULED / IN_PROGRESS / COMPLETED`; khóa `Ticket` bằng `PESSIMISTIC_WRITE` khi thu (2 request đồng thời cùng vé → 1 bản ghi, cả 2 nhận 200 idempotent, không 500).
     - **`collectedAmount` bắt buộc bằng đúng `tickets.fare_amount`** (quyết định D6, cập nhật kỳ vọng TC-VAL-05): số tiền khác giá vé → `409 Conflict` ("Số tiền thu phải bằng giá vé …đ"), không tạo collection. Lý do: tránh ghi nhầm số tiền không sửa được; nếu nghiệp vụ cần thu thiếu/khác giá → cần API điều chỉnh riêng (chưa có trong v4).
     - **Ghi vào `ticket_collections` đúng 1 lần duy nhất:** nếu gọi lặp lại cùng số tiền → trả biên nhận cũ (idempotent); nếu gọi lại với số tiền khác → trả `409 Conflict` (không cho sửa/cộng dồn).
   - **Báo sự cố (`/incidents`):**
     - Chỉ tài xế đang được phân công hiệu lực trên chuyến mới được báo; hỗ trợ đủ loại sự cố của cả 2 FE (`VEHICLE_BREAKDOWN`, `ACCIDENT`, `TRAFFIC`, `PASSENGER`, `PASSENGER_NO_SHOW`, `HEALTH`, `OTHER`), mặc định `status = OPEN`.
   - **Xem xe được giao (`GET /me/driver-vehicle` — 1 API):**
     - Lấy xe đang được phân công gần nhất của tài xế, trả gộp `{ vehicle, documents[], recentTrips[] }`.
   - **Hồ sơ tài xế (`/me/driver-profile`):**
     - Tài xế chỉ được tự sửa `employeeCode`; **CẤM** tự sửa thông tin GPLX (`licenseNumber/Class/ExpiresOn` — chỉ Admin hãng mới được sửa, trả `403 Forbidden`).

---

### Feature 05 (`2.3`): Tổng quan Dashboard, Doanh thu, Đối soát & Kiểm thử cuối

#### Cần code những gì
- `DashboardController` (`GET /bus-companies/{id}/dashboard/overview`) + `DashboardService` + `DashboardRepository` (query tổng hợp thuần SQL/JPQL).
- `RevenueController` (`GET /bus-companies/{id}/reports/revenue/overview`) + `RevenueAnalyticsService`.
- Bộ Integration & Concurrency Test (JUnit 5 + MockMvc).

#### Quy tắc nghiệp vụ (Business Rules)
1. **Dashboard Tổng quan (`GET .../dashboard/overview` — 1 API):**
   - Kỳ lọc `[from, to]` mặc định theo ngày/tháng hiện tại (theo `timezone` của nhà xe); tự động tính kỳ liền kề trước đó (`previousFrom`, `previousTo`) có cùng số ngày để tính `% thay đổi` (trả `null` nếu kỳ trước bằng `0`).
   - `todayTrips`: tính `lateMinutes` (nếu `actualDepartureAt > departureAt` hoặc quá giờ dự kiến mà chưa xuất bến).
   - `topRoutes`: tính `occupancyRate = confirmedTickets / totalSeats` theo kỳ.
   - `openIncidents`: chỉ lấy sự cố `status IN (OPEN, IN_PROGRESS)`, tính `ageMinutes = now - openedAt`.
2. **Báo cáo & Đối soát Doanh thu (`GET .../reports/revenue/overview` — 1 API):**
   - **Giá trị vé (`report`):** Tổng hợp `SUM(tickets.fare_amount)` theo trạng thái vé (mặc định `CONFIRMED`) và ngày khởi hành của chuyến; trả `periods[]` theo từng ngày.
   - **Thực thu (`analytics` & `byRoute`) — BR-26 (F-01, F-04 backend):** Tổng hợp từ toàn bộ bản ghi **`ticket_collections`** của các chuyến trong kỳ (`SUM(collected_amount)`, bao gồm cả vé thuộc đơn/chuyến bị `CANCELLED` sau khi thu tiền để không làm thất thoát đối soát hoàn trả), tính `collectionRate` trên tập vé `CONFIRMED`.
     - Báo cáo doanh thu thực thu gồm **mọi khoản đã thu, kể cả vé thuộc đơn/chuyến bị `CANCELLED`**; báo cáo tách riêng `cancelledCollectedRevenue` / `cancelledCollectedTickets` (tổng `collected_amount` và số vé `CANCELLED` vẫn có collection) để đối soát hoàn tiền thủ công. Không thay đổi ý nghĩa `collectedRevenue`/`collectedTickets` (dữ liệu thêm field JSON, không phá client cũ).
   - **Đối soát chuyến (`reconciliation`):** Với từng chuyến, tính `expectedRevenue` (tổng giá vé `CONFIRMED`), `collectedRevenue` (tổng tiền tài xế đã xác nhận thu trong `ticket_collections` trên mọi vé của chuyến), `driverWage` (từ `trips.driver_wage`), `difference = collectedRevenue - expectedRevenue`, và đếm `mismatchedTrips` (số chuyến có `difference != 0`).
3. **Kiểm thử bắt buộc trước khi bàn giao Sprint 2:**
   - Auth & Multi-Tenant isolation (Admin hãng A không đọc/sửa được chuyến, xe, tài xế, đơn của hãng B → `403`/`404`).
   - Concurrency Test: 2 luồng đồng thời đặt cùng 1 `trip_seat_id` → đúng 1 luồng thành công (`200`), 1 luồng nhận `409 Conflict`.
   - State Transition Test: kiểm tra mọi nhánh hợp lệ và cấm chuyển trạng thái sai (chuyến, phân công, đơn, vé, hành khách, thu tiền 2 lần khác số tiền).

---

## PHẦN 3 — SPRINT 3: TÍNH NĂNG NÂNG CAO, QUẢN TRỊ & PHÁT HÀNH

### Feature 06 (`3.1`): Mở rộng Dashboard (`accountStats`) & Quản lý Tài khoản Admin Nhà xe

#### Cần code những gì
- Mở rộng `DashboardServiceImpl` (`GET /bus-companies/{companyId}/dashboard/overview`) thêm khối thứ 7 **`accountStats`** (thống kê Admin, Tài xế, Khách hàng & khách hàng mới trong kỳ `[from, to]`).
- `CompanyAdminController` (`/bus-companies/{companyId}/admins/**`) + `CompanyAdminService` / `CompanyAdminServiceImpl` + các query phân trang & `countActiveAdminsByCompanyId` trên `CompanyMemberRepository`.
- DTOs: `CreateCompanyAdminRequest`, `UpdateCompanyAdminRequest`, `UpdateCompanyAdminStatusRequest`, `ResetCompanyAdminPasswordRequest`, `CompanyAdminResponse`, `CompanyAdminListResponse` (`{ page, summary }` trong **1 API**), `CompanyAdminCredentialResponse`.

#### Quy tắc nghiệp vụ (Business Rules)
1. **Thống kê Tài khoản (`accountStats` trên Dashboard 7 khối — `BR-26`):**
   - `totalAdmins`, `activeAdmins`, `suspendedAdmins`: đếm từ `company_members` có role `COMPANY_ADMIN` thuộc `companyId`.
   - `totalDrivers`, `activeDrivers`, `lockedDrivers`: đếm từ `driver_profiles` thuộc `companyId`.
   - `totalCustomers`: số `customer_user_id` duy nhất từng tạo booking tại hãng; `newCustomersInRange`: số khách có booking đầu tiên tại hãng rơi vào `[from, to]` (theo `bus_companies.timezone`; nếu `from > to` → `400 Bad Request`).
2. **Quản lý Tài khoản Admin Nhà xe & Anti-Lockout (`BR-01`, `BR-04`, `BR-27`):**
   - **Cô lập Multi-Tenant:** Chỉ `COMPANY_ADMIN` đang `ACTIVE` của đúng `companyId` mới được thao tác (`403 Forbidden` nếu khác hãng).
   - **Định danh duy nhất:** `email` (lowercase) và `phone` (chuẩn hóa) duy nhất toàn bảng `users`; bắt buộc có ít nhất 1 trong 2 (`409 Conflict` nếu trùng, `400` nếu bỏ trống cả hai).
   - **Mật khẩu tạm an toàn:** Tạo mới hoặc reset mật khẩu sinh chuỗi 12 ký tự ngẫu nhiên bằng `SecureRandom`, hash `BCrypt` và chỉ trả plaintext `temporaryPassword` **duy nhất 1 lần**.
   - **Thu hồi phiên tức thì:** Khi khóa (`SUSPENDED`) hoặc reset mật khẩu Admin → cập nhật `auth_sessions.revoked_at = now` cho toàn bộ phiên đang mở của tài khoản đó (dùng lại refresh token cũ trả `401`).
   - **Anti-Lockout:**
     - **Cấm tự khóa chính mình:** `adminId == currentUser.id` với `status == SUSPENDED` → `409 Conflict`.
     - **Cấm khóa Admin hoạt động cuối cùng:** Nếu `countActiveAdminsByCompanyId(companyId) <= 1` khi khóa → `409 Conflict`.

---

### Feature 07 (`3.2`): Tiếp nhận, Xử lý & Đóng Sự cố Chuyến xe (`V8`)

#### Cần code những gì
- Flyway migration **`V8__extend_trip_incidents_handling.sql`**: mở rộng `trip_incidents` với `assigned_to`, `planned_action`, `handling_note`, `started_at`, `actual_action`, `resolution_note`, `resolved_by` (giữ nguyên chuẩn 4NF).
- Nhúng `activeIncident` vào `TripResponse` (batch-load bằng 1 query `IN`, không N+1) và `incidents[]` vào `TripDetailResponse`.
- `CompanyIncidentController` (`GET /bus-companies/{companyId}/incidents`, `PATCH .../trips/{tripId}/incidents/{incidentId}/start`, `PATCH .../resolve`) + `CompanyIncidentServiceImpl`.

#### Quy tắc nghiệp vụ (Business Rules)
1. **Cô lập Multi-Tenant (`BR-04`):** Chỉ `COMPANY_ADMIN` thuộc đúng hãng sở hữu `tripId` mới được xem, tiếp nhận và đóng sự cố (`403` nếu khác hãng).
2. **Người nhận xử lý hợp lệ (`BR-25`):** `assignedToUserId` bắt buộc là `company_members` đang `ACTIVE` có role `COMPANY_ADMIN` thuộc cùng `companyId` (không hợp lệ → `400 Bad Request`).
3. **Vòng đời Sự cố chặt (`BR-25`):**
   - `start` (`OPEN → IN_PROGRESS`): chỉ hợp lệ khi `status == OPEN`; bắt buộc `assignedToUserId` và `plannedAction` khác rỗng (sau `trim`); ghi `started_at = now`.
   - `resolve` (`IN_PROGRESS`/`OPEN` → `RESOLVED`): bắt buộc `actualAction` và `resolutionNote` khác rỗng (sau `trim`); ghi `resolved_by = currentUser`, `resolved_at = now` (nếu đóng nhanh từ `OPEN` tự điền `started_at = now` & `assigned_to = currentUser`).
   - Sự cố đã `RESOLVED` **không được sửa hoặc mở lại** (`409 Conflict`).
4. **Đồng bộ Dashboard:** Khi sự cố chuyển sang `RESOLVED`, khối `openIncidents` trên `GET /bus-companies/{companyId}/dashboard/overview` tự động giảm tương ứng.

---

### Integration (`3.3`): Kiểm thử Toàn trình, Audit & Phát hành (`Final Increment`)

#### Yêu cầu kiểm chứng & vận hành bắt buộc
1. **Độ phủ Kiểm thử Tự động (54 file / 50 suite Surefire / 347 lượt thực thi):**
   - `24` Unit Test Suites (`208` lượt thực thi): `10` suite core/pattern/validator/filter/security + phủ **14/14 `ServiceImpl`** (`14` suite).
   - `26` Integration, Config & Testcontainers Suites (`139` lượt thực thi, kèm `4` lớp abstract base = `30` file): `7` suite root, `2` suite config (`AuthDemoSeedTest`, `SecurityProfileConfigTest`), `13` suite integration H2 và `4` suite Testcontainers PostgreSQL 16 (`16/16` ca thực tế, `0` bỏ qua).
   - Tài liệu chi tiết: [tests/cases/functional-and-e2e.md](tests/cases/functional-and-e2e.md), [tests/report/execution-report.md](tests/report/execution-report.md), [tests/report/bug-report.md](tests/report/bug-report.md), [docs/VALIDATION.md](docs/VALIDATION.md).
2. **Triển khai & CI/CD:**
   - GitHub Actions CI (`.github/workflows/backend.yml`) chạy `./mvnw test -B` tự động trên mỗi push/PR vào `main`.
   - `Dockerfile` multi-stage (`eclipse-temurin:17-jdk` → `eclipse-temurin:17-jre`) tự động bind cổng động `${PORT:8080}` cho Render Cloud; PostgreSQL 16 chạy sạch Flyway `V1..V8` với `spring.jpa.hibernate.ddl-auto=validate`.
