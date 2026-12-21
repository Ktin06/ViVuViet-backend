# Tổng Hợp Ca Kiểm Thử Chức Năng & Kịch Bản End-to-End (ViVuViet Backend)

> **Truy xuất 2 chiều (`UC → US → AC → TC` và ngược lại `TC → AC → US → BR/BS`):** Toàn bộ mã `FN`, `UC`, `US`, `AC`, `BR (BS)` và `TC` khớp 1-1 với [docs/REQUIREMENTS_TRACEABILITY.md](../../docs/REQUIREMENTS_TRACEABILITY.md) và báo cáo thực thi [tests/report/execution-report.md](../report/execution-report.md) (**54 file / 50 suite Surefire / 347 lượt thực thi — 100% PASS**; tăng từ mốc trước V4: 27 suite / 141 `@Test`).

---

## 1. Danh mục Đặc tả Ca Kiểm thử theo Phân hệ (`56` ca chi tiết — 8 cột chuẩn)

| Phân hệ | Phạm vi Use Cases | Số ca chi tiết (`TC`) | Business Rules (`BR/BS`) | Tài liệu đặc tả test | Trạng thái |
|---|---|---:|---|---|---|
| **`FN-01`** Xác thực, Phân quyền & Hồ sơ | `UC-01` – `UC-03` | 13 (`TC-01.1.1`..`TC-03.1.2`) | `BR-01` – `BR-05` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| **`FN-02`** Tìm kiếm Chuyến & Đặt vé Khách hàng | `UC-04` – `UC-07` | 15 (`TC-04.1.1`..`TC-07.1.3`) | `BR-06` – `BR-12` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| **`FN-03`** Tác nghiệp Tài xế | `UC-08` – `UC-11` | 10 (`TC-08.1.1`..`TC-11.1.2`) | `BR-04`, `BR-13` – `BR-18` | [fn-03-driver-operations.md](fn-03-driver-operations.md) | **PASS** |
| **`FN-04`** Quản trị & Điều hành Nhà xe | `UC-12` – `UC-18` | 18 (`TC-12.1.1`..`TC-18.1.3`) | `BR-01`, `BR-04`, `BR-12`, `BR-13`, `BR-19` – `BR-27` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| **TỔNG CỘNG** | **18/18 Use Cases** | **56 ca (`TC-01..TC-18`)** | **27/27 Business Rules** | **4 tài liệu chi tiết theo phân hệ** | **100% PASS** |

---

## 2. Danh mục Unit Test Suites Tự động (`24` suites / `208` lượt thực thi)

| Mã nhóm | Test Suite (`src/test/.../unit/`) | Lượt | Phạm vi kiểm chứng | Truy xuất ngược (`TC` → `AC` → `BR/BS`) | Tài liệu đặc tả test | Trạng thái |
|---|---|---:|---|---|---|---|
| `UT-01` | `NormalizationUtilsTest` | 7 | Chuẩn hóa SĐT, Email, Code, Biển số, `trimToNull`, escape SQL LIKE wildcard, SHA-256 | `TC-01.1.2`, `TC-04.1.2` → `AC-01.1.2`, `AC-04.1.2` → `BR-01`, `BR-06` | [fn-01](fn-01-auth-profile.md), [fn-02](fn-02-search-booking.md) | **PASS** |
| `UT-02` | `JwtServiceTest` | 13 | Secret ≥ 32 bytes, fail-fast ngoài `dev`/`test`, khóa ephemeral ở `dev`/`test`, ký/xác thực HS256 | `TC-02.2.4` → `AC-02.2.4` → `BR-03` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| `UT-03` | `FarePricingStrategyTest` | 2 | Strategy tính giá `TripFarePricingStrategy` (giá vé = `trips.fare_amount`) | `TC-06.1.1` → `AC-06.1.1` → `BR-10` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| `UT-04` | `BookingViewFilterRegistryTest` | 8 | 7 Strategy lọc & phân loại `BookingViewStatus` + `Specification<Booking>` | `TC-15.1.3` → `AC-15.1.3` → `BR-24` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-05` | `TripHistoryEventListenerTest` | 2 | Observer tự động lưu `trip_history_events` khi nhận `TripStateChangedEvent` | `TC-10.1.1`, `TC-12.1.1` → `AC-10.1.1`, `AC-12.1.1` → `BR-15`, `BR-20`, `BR-23` | [fn-03](fn-03-driver-operations.md), [fn-04](fn-04-company-admin.md) | **PASS** |
| `UT-06` | `GlobalExceptionHandlerTest` | 15 | Ánh xạ `ApplicationException`, `DataIntegrityViolationException` (`400`/`409`), `AccessDeniedException` (`403`), lỗi `400/404/405/406/415`, ẩn PII log 5xx | `TC-06.1.2`, `TC-12.1.3` → `AC-06.1.2`, `AC-12.1.3` → `BR-04`, `BR-09` | [fn-02](fn-02-search-booking.md), [fn-04](fn-04-company-admin.md) | **PASS** |
| `UT-07` | `AuthServiceImplTest` | 14 | Đăng ký, đăng nhập, tài khoản khóa `403`, login throttle `429`, refresh rotation, logout blacklist | `TC-01.1.1..02.2.3` → `AC-01.1..02.2` → `BR-01..03` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| `UT-08` | `ProfileServiceImplTest` | 8 | Xem/cập nhật `/me/profile`, validate SĐT/email, reset `phoneVerifiedAt`, chống trùng | `TC-03.1.1..2` → `AC-03.1.1..2` → `BR-01`, `BR-05` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| `UT-09` | `AreaServiceImplTest` | 3 | Lọc khu vực `ACTIVE`, `keyword`, `parentId`, `type` | `TC-04.1.1..2` → `AC-04.1.1..2` → `BR-06` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| `UT-10` | `RouteServiceImplTest` | 7 | CRUD tuyến, chặn trùng khu vực/trùng code/tên trắng/giá ≤ 0 | `TC-12.1.1..2` → `AC-12.1.1..2` → `BR-19` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-11` | `TripServiceImplTest` | 15 | Tạo/sửa/xóa/publish/hủy chuyến, chống trùng lịch khi `PATCH`/`publish`, idempotent `publish` số ghế thực, ẩn `driverWage` công khai | `TC-12.1.1..2`, `TC-14.1.1..2` → `AC-12.1`, `AC-14.1` → `BR-06`, `BR-20`, `BR-23` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-12` | `BookingServiceImplTest` | 15 | Tạo giữ chỗ, validate SĐT/trùng ghế, chặn confirm khi xe xuất bến, chặn hủy khi xe đang chạy/hoàn thành/đã thu tiền, giới hạn lý do ≤ 500 ký tự | `TC-06.1.1..3`, `TC-07.1.1..3` → `AC-06.1..2`, `AC-07.1` → `BR-08..12` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| `UT-13` | `CompanyCustomerServiceImplTest` | 4 | Danh sách & chi tiết khách hàng cô lập theo `companyId` | `TC-15.1.1..2` → `AC-15.1.1..2` → `BR-04`, `BR-24` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-14` | `VehicleServiceImplTest` | 10 | CRUD xe, biển số chuẩn hóa, auto `INSPECTION`, sơ đồ ghế tại chỗ, chặn xóa xe đã phân công | `TC-13.1.1..2` → `AC-13.1.1..2` → `BR-21` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-15` | `CompanyDriverServiceImplTest` | 6 | CRUD tài xế, chống trùng GPLX, khóa/mở khóa & reset mật khẩu thu hồi session | `TC-13.1.1..2` → `AC-13.1.1..2` → `BR-13`, `BR-22` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-16` | `DriverServiceImplTest` | 14 | Nhận/từ chối chuyến, khởi hành/hoàn thành, đón trả khách, thu tiền đúng giá (`409` nếu lệch)/idempotent, lọc `from > to`, chặn sửa GPLX | `TC-08.1..11.1` → `AC-08.1..11.1` → `BR-13..18` | [fn-03-driver-operations.md](fn-03-driver-operations.md) | **PASS** |
| `UT-17` | `DashboardServiceImplTest` | 3 | Tổng hợp 7 khối Dashboard, kỳ trước = 0 trả `null`, chặn `from > to` | `TC-17.1.1..2` → `AC-17.1.1..2` → `BR-26` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-18` | `RevenueServiceImplTest` | 5 | Báo cáo doanh thu, bảo toàn thực thu `ticket_collections` kể cả khi chuyến/vé bị hủy để đối soát hoàn tiền | `TC-17.1.1..3` → `AC-17.1.1..2` → `BR-26` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-19` | `CompanyAdminServiceImplTest` | 6 | CRUD Admin, anti-lockout (cấm tự khóa & cấm khóa Admin cuối), thu hồi session khi khóa/reset | `TC-18.1.1..2` → `AC-18.1.1..2` → `BR-01`, `BR-27` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-20` | `CompanyIncidentServiceImplTest` | 6 | Luồng `OPEN → IN_PROGRESS → RESOLVED`, kiểm tra assignee cùng hãng, chặn chuỗi rỗng & đóng lại `RESOLVED` | `TC-16.1.1..2` → `AC-16.1.1..2` → `BR-25` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-21` | `CreateBookingRequestValidatorTest` | 24 | Bean Validation SĐT liên hệ & hành khách (`2 @Test` + `4 @ParameterizedTest` = 24 lượt thực thi) | `TC-06.1.3` → `AC-06.1.3` → `BR-08` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| `UT-22` | `RequestCorrelationFilterTest` | 6 | Gắn header `X-Request-Id` và làm sạch dữ liệu nhạy cảm khỏi log | `TC-04.1.1` → `BR-06` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| `UT-23` | `LoginAttemptServiceTest` | 12 | Khóa tạm 15 phút sau 5 lần sai, reset khi đúng, tách theo `identifier|IP`, không lộ mật khẩu | `TC-02.1.4` → `AC-02.1.4` → `BR-02` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| `UT-24` | `PricingStrategySelectionIntegrationTest` | 3 | Khóa ngữ cảnh Spring chỉ nạp 1 bean `TripFarePricingStrategy` | `TC-06.1.1` → `AC-06.1.1` → `BR-10` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |

---

## 3. Kịch bản Kiểm thử Tích hợp, Cấu hình & PostgreSQL 16 (`26` suites / `139` lượt thực thi)

| Mã nhóm | Kịch bản liên phân hệ | Các bước kiểm chứng chính | Truy xuất ngược (`TC` → `AC` → `US` → `BR/BS`) | Lớp kiểm thử tự động (Lượt) | Trạng thái |
|---|---|---|---|---|---|
| **E2E-00** | Khởi động ngữ cảnh ứng dụng | Verify Spring Context, toàn bộ Bean/Repository/Security/Hibernate config nạp sạch | Hạ tầng (`1.1`, `1.2`) | `ViVuVietApplicationTests` (1) | **PASS** |
| **E2E-01** | Xác thực, RBAC & Tuyến/Chuyến (Sprint 1) | Đăng ký → Đăng nhập → Refresh rotation → Logout blacklist (`401`) → CRUD tuyến & chuyến → Public search | `TC-01..04`, `TC-12` → `AC-01.1..04.1`, `AC-12.1` → `BR-01..06`, `BR-19`, `BR-20` | `AuthAndTripIntegrationTests` (1) | **PASS** |
| **E2E-02** | Đặt vé, Chống Double-Booking, Hủy vé & Driver App (Sprint 2) | 2-thread concurrency đặt cùng 1 ghế (`200` vs `409`) → Xác nhận/Hủy vé → Driver chạy chuyến, đón khách, thu tiền → Dashboard & Doanh thu | `TC-05..10`, `TC-13..15`, `TC-17` → `AC-05.1..10.1`, `AC-13.1..15.1`, `AC-17.1` → `BR-07..17`, `BR-21..24`, `BR-26` | `Sprint2BookingDriverDashboardTests` (1) | **PASS** |
| **E2E-03** | Quản lý Tài khoản Admin, Anti-Lockout & Sự cố (Sprint 3) | Tạo Admin mới → Login MK tạm → Reset MK thu hồi phiên → Anti-Lockout (`409`) → Sự cố `OPEN → IN_PROGRESS → RESOLVED` | `TC-11`, `TC-16..18` → `AC-11.1`, `AC-16.1..18.1` → `BR-04`, `BR-18`, `BR-25..27` | `Sprint3AdminAndIncidentIntegrationTests` (1) | **PASS** |
| **E2E-04** | Kiểm thử Phủ định Bảo mật & Multi-Tenant (RBAC 401/403) | Không token (`401`), JWT hết hạn/sửa chữ ký (`401`), Customer/Driver gọi API Admin (`403`), Admin hãng A gọi API hãng B (`403`) | `TC-02.2.4`, `TC-12.1.3` → `AC-02.2.4`, `AC-12.1.3` → `BR-03`, `BR-04` | `AuthRbacNegativeIntegrationTests` (1) | **PASS** |
| **E2E-05** | Kiểm thử Biên & Hồi quy | SĐT lỗi, `400/404/405`, ẩn `driverWage` & `cancelledBy`, chống trùng lịch, idempotent `publish`, bảo toàn thực thu | `TC-02..17` → `AC-02.2..17.1` → `BR-03..26` | `TripBookingEdgeIntegrationTests` (2) | **PASS** |
| **E2E-06** | Kiểm thử Vòng đời Tài xế & Sự cố | Chuyển trạng thái phân công/chuyến/hành khách hợp lệ & chặn nhảy bước, thu tiền lệch `409`, đóng lại `RESOLVED` | `TC-09..11`, `TC-16` → `AC-09.1..11.1`, `AC-16.1` → `BR-14..18`, `BR-25` | `DriverIncidentLifecycleIntegrationTests` (1) | **PASS** |
| **CFG-01..02** | Cấu hình JWT Secret & Demo Seed | Fail-fast thiếu `AUTH_JWT_SECRET` ngoài `dev`/`test`; xác nhận `DemoDataSeeder` bật mặc định khi không tắt tường minh | `TC-02.2.4` → `AC-02.2.4` → `BR-03` | `SecurityProfileConfigTest` (8), `AuthDemoSeedTest` (4) | **PASS** |
| **INT-01..13** | Tích hợp Nghiệp vụ & Bảo mật V4 | Login throttle `429`, ma trận hủy đơn & thu tiền `409`, hết hạn giữ chỗ 5 phút, validate SĐT, ẩn `driverWage` công khai, trùng lịch `assign`/`PATCH`/`publish`, xuất bến sớm > 60 phút, doanh thu `cancelledCollected*` | `TC-02.1.4`, `TC-06..07`, `TC-10`, `TC-12`, `TC-14`, `TC-17` → `BR-02`, `BR-06..12`, `BR-15`, `BR-20`, `BR-23`, `BR-26` | `BookingCancelRulesIntegrationTests` (13), `BookingCancelEdgeIntegrationTests` (11), `BookingHoldConfirmIntegrationTests` (11), `TripCancelValidationIntegrationTests` (10), `AuthLoginThrottleIntegrationTests` (9), `TripAssignmentOverlapIntegrationTests` (9), `PublicTripResponseSecurityTest` (8), `RevenueCancelledCollectedTest` (8), `BookingPhoneValidationIntegrationTests` (7), `TripPublishIdempotencyTest` (6), `BookingExpiryPolicyIntegrationTests` (5), `TripDepartureRulesIntegrationTests` (5), `TripPublishConflictIntegrationTests` (1) | **PASS** |
| **PG16-01..04** | Testcontainers PostgreSQL 16 (Docker thật) | Flyway `V1..V8` (`ddl-auto=validate`), partial unique index `uk_tickets_active_seat`, 5 trigger V7, 10 thread đặt trùng ghế, 4 kịch bản thu tiền đồng thời | `TC-06.1.4`, `TC-10.1.4` → `AC-06.1.2`, `AC-10.1.2` → `BR-09`, `BR-17` | `PostgresSchemaIntegrationTest` (4), `PostgresTriggerIntegrationTest` (7), `PostgresConcurrencyIntegrationTest` (1), `PaymentCollectionConcurrencyTests` (4) | **PASS** |
