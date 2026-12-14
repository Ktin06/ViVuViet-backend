# Đặc Tả Ca Kiểm Thử Chức Năng & Kịch Bản End-to-End

> **Truy xuất 2 chiều (`TC → AC → US → BR/BS`):** Toàn bộ mã `AC`, `US`, `UC`, `BR (BS)` dưới đây ánh xạ trực tiếp tới [docs/REQUIREMENTS_TRACEABILITY.md](../../docs/REQUIREMENTS_TRACEABILITY.md).

## 1. Danh mục Ca kiểm thử Chức năng (Functional & Unit Test Cases)

| Mã TC | Phân hệ | Mô tả kiểm thử | Truy xuất ngược (`AC` → `US` → `BR/BS`) | Lớp kiểm thử tự động | Trạng thái |
|---|---|---|---|---|---|
| `TC-UT-01..07` | Utils | Chuẩn hóa SĐT, Email, Code, Biển số, `trimToNull`, escape SQL LIKE wildcard (`!`, `%`, `_`), hash SHA-256 | `AC-01.1.2`, `AC-04.1.2` → `US-01.1`, `US-04.1` → `BR-01`, `BR-06` | `NormalizationUtilsTest` (7 ca) | **PASS** |
| `TC-UT-08..14` | Security / JWT | Từ chối secret < 32 bytes, sinh & xác thực HS256 JWT, từ chối chữ ký bị sửa/sai secret/hết hạn/rỗng/sai định dạng, sinh refresh token duy nhất | `AC-02.2.4` → `US-02.2` (`UC-02`) → `BR-03` | `JwtServiceTest` (7 ca) | **PASS** |
| `TC-UT-15..16` | Strategy (Pricing) | Tính giá chuẩn `TripFarePricingStrategy` & phụ thu lễ +20% `HolidaySurchargeFareStrategy` | `AC-06.1.1` → `US-06.1` (`UC-06`) → `BR-10` | `FarePricingStrategyTest` (2 ca) | **PASS** |
| `TC-UT-17..24` | Strategy (Booking) | Phân loại đúng 7 trạng thái hiển thị (`HOLDING`, `EXPIRED` cả timeout lẫn explicit, `CANCELLED`, `COMPLETED`, `PICKED_UP`, `NO_SHOW`, `BOOKED`) & tạo `Specification` | `AC-15.1.3` → `US-15.1` (`UC-15`) → `BR-24` | `BookingViewFilterRegistryTest` (8 ca) | **PASS** |
| `TC-UT-25..26` | Observer | `TripHistoryEventListener` tự động lưu `trip_history_events` khi nhận `TripStateChangedEvent` (có timestamp & default UTC) | `AC-10.1.1`, `AC-12.1.1` → `US-10.1`, `US-12.1` → `BR-15`, `BR-20`, `BR-23` | `TripHistoryEventListenerTest` (2 ca) | **PASS** |
| `TC-UT-27..29` | Exception | `GlobalExceptionHandler` ánh xạ đúng `ApplicationException`, `DataIntegrityViolationException` (chống trùng ghế → `409`), `AccessDeniedException` (`403`) | `AC-06.1.2`, `AC-12.1.3` → `US-06.1`, `US-12.1` → `BR-04`, `BR-09` | `GlobalExceptionHandlerTest` (3 ca) | **PASS** |

---

## 2. Kịch bản Kiểm thử Tích hợp & End-to-End (Test Scenarios)

| Mã E2E | Kịch bản liên phân hệ | Các bước kiểm chứng chính | Truy xuất ngược (`AC` → `US` → `BR/BS`) | Lớp kiểm thử | Kết quả |
|---|---|---|---|---|---|
| **E2E-01** | Xác thực, RBAC & Tuyến/Chuyến (Sprint 1) | Đăng ký → Đăng nhập → Refresh token → Logout (blacklist JTI bị từ chối `401`) → Admin CRUD tuyến & chuyến → Public search chuyến theo ngày/khu vực | `AC-01.1..04.1`, `AC-12.1` → `US-01.1..04.1`, `US-12.1` → `BR-01..06`, `BR-19`, `BR-20` | `AuthAndTripIntegrationTests` | **PASS** |
| **E2E-02** | Đặt vé, Chống Double-Booking & Hủy vé (Sprint 2) | 2 luồng đồng thời đặt cùng 1 ghế (`ExecutorService` 2 threads) → Đúng 1 luồng `201`, 1 luồng `409` → Hủy vé giải phóng ghế về `AVAILABLE` → Đặt lại thành công | `AC-05.1..07.1`, `AC-15.1` → `US-05.1..07.1`, `US-15.1` → `BR-07..12`, `BR-24` | `Sprint2BookingDriverDashboardTests` | **PASS** |
| **E2E-03** | Quản lý Xe, Tài xế, Phân công & Driver App (Sprint 2) | Admin tạo xe + sơ đồ ghế + tài xế → Phân công chuyến → Tài xế nhận chuyến (`ACCEPTED`) → Khởi hành (`IN_PROGRESS`) → Đón khách + thu tiền mặt → Hoàn thành (`COMPLETED`) → Dashboard & Doanh thu cập nhật | `AC-08.1..10.1`, `AC-13.1..14.1`, `AC-17.1` → `US-08.1..10.1`, `US-13.1..14.1`, `US-17.1` → `BR-13..17`, `BR-21..23`, `BR-26` | `Sprint2BookingDriverDashboardTests` | **PASS** |
| **E2E-04** | Quản lý Tài khoản Admin & Anti-Lockout (Sprint 3) | Admin tạo Admin mới → Đăng nhập bằng mật khẩu tạm → Reset mật khẩu (thu hồi session cũ) → Khóa Admin phụ thành công → Từ chối tự khóa chính mình / khóa Admin hoạt động cuối cùng (`409`) | `AC-17.1`, `AC-18.1` → `US-17.1`, `US-18.1` → `BR-04`, `BR-26`, `BR-27` | `Sprint3AdminAndIncidentIntegrationTests` | **PASS** |
| **E2E-05** | Báo cáo & Xử lý Sự cố chuyến xe (Sprint 3) | Tài xế báo sự cố (`OPEN`) → Admin xem danh sách & chi tiết chuyến có `activeIncident` → Bắt đầu xử lý (`IN_PROGRESS`) → Ghi nhận kết quả (`RESOLVED`) → Dữ liệu lưu bền vững trong DB sau F5 | `AC-11.1`, `AC-16.1` → `US-11.1`, `US-16.1` → `BR-18`, `BR-25` | `Sprint3AdminAndIncidentIntegrationTests` + Live Browser E2E | **PASS** |
