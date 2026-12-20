# Tổng Hợp Ca Kiểm Thử Chức Năng & Kịch Bản End-to-End (ViVuViet Backend)

> **Truy xuất 2 chiều (`UC → US → AC → TC` và ngược lại `TC → AC → US → BR/BS`):** Toàn bộ mã `FN`, `UC`, `US`, `AC`, `BR (BS)` và `TC` khớp 1-1 với [docs/REQUIREMENTS_TRACEABILITY.md](../../docs/REQUIREMENTS_TRACEABILITY.md) và báo cáo thực thi [tests/report/execution-report.md](../report/execution-report.md) (**27 test suites / 141 ca `@Test` — 100% PASS**).

---

## 1. Danh mục Đặc tả Ca Kiểm thử theo Phân hệ (`50` ca chi tiết — 8 cột chuẩn)

| Phân hệ | Phạm vi Use Cases | Số ca chi tiết (`TC`) | Business Rules (`BR/BS`) | Tài liệu đặc tả test | Trạng thái |
|---|---|---:|---|---|---|
| **`FN-01`** Xác thực, Phân quyền & Hồ sơ | `UC-01` – `UC-03` | 12 (`TC-01.1.1`..`TC-03.1.2`) | `BR-01` – `BR-05` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| **`FN-02`** Tìm kiếm Chuyến & Đặt vé Khách hàng | `UC-04` – `UC-07` | 13 (`TC-04.1.1`..`TC-07.1.2`) | `BR-06` – `BR-12` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| **`FN-03`** Tác nghiệp Tài xế | `UC-08` – `UC-11` | 9 (`TC-08.1.1`..`TC-11.1.2`) | `BR-04`, `BR-13` – `BR-18` | [fn-03-driver-operations.md](fn-03-driver-operations.md) | **PASS** |
| **`FN-04`** Quản trị & Điều hành Nhà xe | `UC-12` – `UC-18` | 16 (`TC-12.1.1`..`TC-18.1.2`) | `BR-01`, `BR-04`, `BR-12`, `BR-13`, `BR-19` – `BR-27` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| **TỔNG CỘNG** | **18/18 Use Cases** | **50 ca (`TC-01..TC-18`)** | **27/27 Business Rules** | **4 tài liệu chi tiết theo phân hệ** | **100% PASS** |

---

## 2. Danh mục Unit Test Suites Tự động (`20` suites / `133` ca `@Test`)

| Mã nhóm | Test Suite (`src/test/.../unit/`) | Số ca | Phạm vi kiểm chứng | Truy xuất ngược (`TC` → `AC` → `BR/BS`) | Tài liệu đặc tả test | Trạng thái |
|---|---|---:|---|---|---|---|
| `UT-01` | `NormalizationUtilsTest` | 7 | Chuẩn hóa SĐT, Email, Code, Biển số, `trimToNull`, escape SQL LIKE wildcard, SHA-256 | `TC-01.1.2`, `TC-04.1.2` → `AC-01.1.2`, `AC-04.1.2` → `BR-01`, `BR-06` | [fn-01](fn-01-auth-profile.md), [fn-02](fn-02-search-booking.md) | **PASS** |
| `UT-02` | `JwtServiceTest` | 8 | Secret ≥ 32 bytes, tự sinh khóa ngẫu nhiên 256-bit khi chưa đặt `AUTH_JWT_SECRET`/dùng placeholder, ký/xác thực HS256, chặn chữ ký giả mạo | `TC-02.2.4` → `AC-02.2.4` → `BR-03` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| `UT-03` | `FarePricingStrategyTest` | 2 | Strategy tính giá `TripFarePricingStrategy` & phụ thu lễ +20% `HolidaySurchargeFareStrategy` | `TC-06.1.1` → `AC-06.1.1` → `BR-10` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| `UT-04` | `BookingViewFilterRegistryTest` | 8 | 7 Strategy lọc & phân loại `BookingViewStatus` + `Specification<Booking>` | `TC-15.1.3` → `AC-15.1.3` → `BR-24` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-05` | `TripHistoryEventListenerTest` | 2 | Observer tự động lưu `trip_history_events` khi nhận `TripStateChangedEvent` | `TC-10.1.1`, `TC-12.1.1` → `AC-10.1.1`, `AC-12.1.1` → `BR-15`, `BR-20`, `BR-23` | [fn-03](fn-03-driver-operations.md), [fn-04](fn-04-company-admin.md) | **PASS** |
| `UT-06` | `GlobalExceptionHandlerTest` | 6 | Ánh xạ `ApplicationException`, `DataIntegrityViolationException` (`409`), `AccessDeniedException` (`403`), lỗi client `400 / 404 / 405` | `TC-06.1.2`, `TC-12.1.3` → `AC-06.1.2`, `AC-12.1.3` → `BR-04`, `BR-09` | [fn-02](fn-02-search-booking.md), [fn-04](fn-04-company-admin.md) | **PASS** |
| `UT-07` | `AuthServiceImplTest` | 11 | Đăng ký, đăng nhập, tài khoản khóa `403`, refresh rotation, logout blacklist | `TC-01.1.1..02.2.3` → `AC-01.1..02.2` → `BR-01..03` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| `UT-08` | `ProfileServiceImplTest` | 8 | Xem/cập nhật `/me/profile`, validate SĐT/email, reset `phoneVerifiedAt`, chống trùng | `TC-03.1.1..2` → `AC-03.1.1..2` → `BR-01`, `BR-05` | [fn-01-auth-profile.md](fn-01-auth-profile.md) | **PASS** |
| `UT-09` | `AreaServiceImplTest` | 3 | Lọc khu vực `ACTIVE`, `keyword`, `parentId`, `type` | `TC-04.1.1..2` → `AC-04.1.1..2` → `BR-06` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| `UT-10` | `RouteServiceImplTest` | 7 | CRUD tuyến, chặn trùng khu vực/trùng code/tên trắng/giá ≤ 0 | `TC-12.1.1..2` → `AC-12.1.1..2` → `BR-19` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-11` | `TripServiceImplTest` | 15 | Tạo/sửa/xóa/publish/hủy chuyến, chống trùng lịch khi `PATCH`/`publish`, idempotent `publish` số ghế thực, ẩn `driverWage` công khai | `TC-12.1.1..2`, `TC-14.1.1..2` → `AC-12.1`, `AC-14.1` → `BR-06`, `BR-20`, `BR-23` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-12` | `BookingServiceImplTest` | 11 | Tạo giữ chỗ (validate SĐT hợp lệ), chặn confirm khi xe xuất bến, chặn hủy khi xe đang chạy/hoàn thành/đã thu tiền, giới hạn lý do ≤ 500 ký tự | `TC-06.1.1..3`, `TC-07.1.1..2` → `AC-06.1..2`, `AC-07.1` → `BR-08..12` | [fn-02-search-booking.md](fn-02-search-booking.md) | **PASS** |
| `UT-13` | `CompanyCustomerServiceImplTest` | 4 | Danh sách & chi tiết khách hàng cô lập theo `companyId` | `TC-15.1.1..2` → `AC-15.1.1..2` → `BR-04`, `BR-24` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-14` | `VehicleServiceImplTest` | 10 | CRUD xe, biển số chuẩn hóa, auto `INSPECTION`, sơ đồ ghế tại chỗ, chặn xóa xe đã phân công | `TC-13.1.1..2` → `AC-13.1.1..2` → `BR-21` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-15` | `CompanyDriverServiceImplTest` | 6 | CRUD tài xế, chống trùng GPLX, khóa/mở khóa & reset mật khẩu thu hồi session | `TC-13.1.1..2` → `AC-13.1.1..2` → `BR-13`, `BR-22` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-16` | `DriverServiceImplTest` | 7 | Nhận/từ chối chuyến, khởi hành/hoàn thành, đón trả khách, thu tiền idempotent/conflict, lọc `from > to`, chặn sửa GPLX | `TC-08.1..11.1` → `AC-08.1..11.1` → `BR-13..18` | [fn-03-driver-operations.md](fn-03-driver-operations.md) | **PASS** |
| `UT-17` | `DashboardServiceImplTest` | 3 | Tổng hợp 7 khối Dashboard, kỳ trước = 0 trả `null`, chặn `from > to` | `TC-17.1.1..2` → `AC-17.1.1..2` → `BR-26` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-18` | `RevenueServiceImplTest` | 3 | Báo cáo doanh thu, bảo toàn thực thu `ticket_collections` kể cả khi chuyến/vé bị hủy để đối soát hoàn tiền | `TC-17.1.1..2` → `AC-17.1.1..2` → `BR-26` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-19` | `CompanyAdminServiceImplTest` | 6 | CRUD Admin, anti-lockout (cấm tự khóa & cấm khóa Admin cuối), thu hồi session khi khóa/reset | `TC-18.1.1..2` → `AC-18.1.1..2` → `BR-01`, `BR-27` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |
| `UT-20` | `CompanyIncidentServiceImplTest` | 6 | Luồng `OPEN → IN_PROGRESS → RESOLVED`, kiểm tra assignee cùng hãng, chặn chuỗi rỗng & đóng lại `RESOLVED` | `TC-16.1.1..2` → `AC-16.1.1..2` → `BR-25` | [fn-04-company-admin.md](fn-04-company-admin.md) | **PASS** |

---

## 3. Kịch bản Kiểm thử Tích hợp & End-to-End (`7` suites)

| Mã E2E | Kịch bản liên phân hệ | Các bước kiểm chứng chính | Truy xuất ngược (`TC` → `AC` → `US` → `BR/BS`) | Tài liệu đặc tả test | Lớp kiểm thử tự động | Trạng thái |
|---|---|---|---|---|---|---|
| **E2E-00** | Khởi động ngữ cảnh ứng dụng | Verify Spring Context, toàn bộ Bean/Repository/Security/Hibernate config nạp sạch | Hạ tầng (`1.1`, `1.2`) | [setup-architecture.md](../../docs/setup-architecture/setup-architecture.md) | `ViVuVietApplicationTests` | **PASS** |
| **E2E-01** | Xác thực, RBAC & Tuyến/Chuyến (Sprint 1) | Đăng ký → Đăng nhập → Refresh rotation → Logout blacklist (`401`) → CRUD tuyến & chuyến → Public search theo ngày/khu vực | `TC-01..04`, `TC-12` → `AC-01.1..04.1`, `AC-12.1` → `BR-01..06`, `BR-19`, `BR-20` | [fn-01](fn-01-auth-profile.md), [fn-02](fn-02-search-booking.md), [fn-04](fn-04-company-admin.md) | `AuthAndTripIntegrationTests` | **PASS** |
| **E2E-02** | Đặt vé, Chống Double-Booking, Hủy vé & Driver App (Sprint 2) | 2-thread concurrency đặt cùng 1 ghế (`200` vs `409`) → Xác nhận/Hủy vé mở lại ghế → Quản lý xe/tài xế/phân công → Driver chạy chuyến, đón khách, thu tiền idempotent/conflict → Dashboard & Doanh thu | `TC-05..10`, `TC-13..15`, `TC-17` → `AC-05.1..10.1`, `AC-13.1..15.1`, `AC-17.1` → `BR-07..17`, `BR-21..24`, `BR-26` | [fn-02](fn-02-search-booking.md), [fn-03](fn-03-driver-operations.md), [fn-04](fn-04-company-admin.md) | `Sprint2BookingDriverDashboardTests` | **PASS** |
| **E2E-03** | Quản lý Tài khoản Admin, Anti-Lockout & Sự cố (Sprint 3) | Tạo Admin mới → Login MK tạm → Reset MK thu hồi phiên → Chặn tự khóa/khóa Admin cuối (`409`) → Tài xế báo sự cố `OPEN` → Admin nhận `IN_PROGRESS` & đóng `RESOLVED` | `TC-11`, `TC-16..18` → `AC-11.1`, `AC-16.1..18.1` → `BR-04`, `BR-18`, `BR-25..27` | [fn-03](fn-03-driver-operations.md), [fn-04](fn-04-company-admin.md) | `Sprint3AdminAndIncidentIntegrationTests` | **PASS** |
| **E2E-04** | Kiểm thử Phủ định Bảo mật & Multi-Tenant (RBAC 401/403) | Không token (`401`), JWT hết hạn/sửa chữ ký (`401`), Customer/Driver gọi API Admin (`403`), Admin hãng A gọi API hãng B (`403`) | `TC-02.2.4`, `TC-12.1.3` → `AC-02.2.4`, `AC-12.1.3` → `BR-03`, `BR-04` | [fn-01](fn-01-auth-profile.md), [fn-04](fn-04-company-admin.md) | `AuthRbacNegativeIntegrationTests` | **PASS** |
| **E2E-05** | Kiểm thử Biên & Hồi quy 14 Ca Kiểm toán QA | Chặn SĐT không hợp lệ, thiếu tham số/sai URL/sai method (`400/404/405`), JWT giả mạo bằng khóa mẫu (`401`), ẩn `driverWage` & `cancelledBy`, chống trùng lịch nháp khi `PATCH`/`publish`, idempotent `publish`, chặn confirm/cancel sau xuất bến hoặc sau thu tiền, bảo toàn thực thu khi hủy chuyến | `TC-02..17` → `AC-02.2..17.1` → `BR-03..26` | [fn-02](fn-02-search-booking.md), [fn-04](fn-04-company-admin.md) | `TripBookingEdgeIntegrationTests` (`2` `@Test`) | **PASS** |
| **E2E-06** | Kiểm thử Vòng đời Tài xế & Sự cố | Chuyển trạng thái phân công/chuyến/hành khách hợp lệ & chặn nhảy bước, thu tiền lệch `409`, báo/xử lý/đóng sự cố và chặn đóng lại `RESOLVED` | `TC-09..11`, `TC-16` → `AC-09.1..11.1`, `AC-16.1` → `BR-14..18`, `BR-25` | [fn-03](fn-03-driver-operations.md), [fn-04](fn-04-company-admin.md) | `DriverIncidentLifecycleIntegrationTests` | **PASS** |
