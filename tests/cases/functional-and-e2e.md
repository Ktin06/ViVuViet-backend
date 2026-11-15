# Đặc Tả Ca Kiểm Thử Chức Năng & Kịch Bản End-to-End

## 1. Danh mục Ca kiểm thử Chức năng (Functional & Unit Test Cases)

| Mã TC | Phân hệ | Mô tả kiểm thử | Lớp kiểm thử tự động | Trạng thái |
|---|---|---|---|---|
| `TC-UT-01..07` | Utils | Chuẩn hóa SĐT, Email, Code, Biển số, `trimToNull`, escape SQL LIKE wildcard (`!`, `%`, `_`), hash SHA-256 | `NormalizationUtilsTest` (7 ca) | **PASS** |
| `TC-UT-08..14` | Security / JWT | Từ chối secret < 32 bytes, sinh & xác thực HS256 JWT, từ chối chữ ký bị sửa/sai secret/hết hạn/rỗng/sai định dạng, sinh refresh token duy nhất | `JwtServiceTest` (7 ca) | **PASS** |
| `TC-UT-15..16` | Strategy (Pricing) | Tính giá chuẩn `TripFarePricingStrategy` & phụ thu lễ +20% `HolidaySurchargeFareStrategy` | `FarePricingStrategyTest` (2 ca) | **PASS** |
| `TC-UT-17..24` | Strategy (Booking) | Phân loại đúng 7 trạng thái hiển thị (`HOLDING`, `EXPIRED` cả timeout lẫn explicit, `CANCELLED`, `COMPLETED`, `PICKED_UP`, `NO_SHOW`, `BOOKED`) & tạo `Specification` | `BookingViewFilterRegistryTest` (8 ca) | **PASS** |
| `TC-UT-25..26` | Observer | `TripHistoryEventListener` tự động lưu `trip_history_events` khi nhận `TripStateChangedEvent` (có timestamp & default UTC) | `TripHistoryEventListenerTest` (2 ca) | **PASS** |
| `TC-UT-27..29` | Exception | `GlobalExceptionHandler` ánh xạ đúng `ApplicationException`, `DataIntegrityViolationException` (chống trùng ghế → `409`), `AccessDeniedException` (`403`) | `GlobalExceptionHandlerTest` (3 ca) | **PASS** |

---

## 2. Kịch bản Kiểm thử Tích hợp & End-to-End (Test Scenarios)

| Mã E2E | Kịch bản liên phân hệ | Các bước kiểm chứng chính | Lớp kiểm thử | Kết quả |
|---|---|---|---|---|
| **E2E-01** | Xác thực, RBAC & Tuyến/Chuyến (Sprint 1) | Đăng ký → Đăng nhập → Refresh token → Logout (blacklist JTI bị từ chối `401`) → Admin CRUD tuyến & chuyến → Public search chuyến theo ngày/khu vực | `AuthAndTripIntegrationTests` | **PASS** |
| **E2E-02** | Đặt vé, Chống Double-Booking & Hủy vé (Sprint 2) | 2 luồng đồng thời đặt cùng 1 ghế (`ExecutorService` 2 threads) → Đúng 1 luồng `201`, 1 luồng `409` → Hủy vé giải phóng ghế về `AVAILABLE` → Đặt lại thành công | `Sprint2BookingDriverDashboardTests` | **PASS** |
| **E2E-03** | Quản lý Xe, Tài xế, Phân công & Driver App (Sprint 2) | Admin tạo xe + sơ đồ ghế + tài xế → Phân công chuyến → Tài xế nhận chuyến (`ACCEPTED`) → Khởi hành (`IN_PROGRESS`) → Đón khách + thu tiền mặt → Hoàn thành (`COMPLETED`) → Dashboard & Doanh thu cập nhật | `Sprint2BookingDriverDashboardTests` | **PASS** |
| **E2E-04** | Quản lý Tài khoản Admin & Anti-Lockout (Sprint 3) | Admin tạo Admin mới → Đăng nhập bằng mật khẩu tạm → Reset mật khẩu (thu hồi session cũ) → Khóa Admin phụ thành công → Từ chối tự khóa chính mình / khóa Admin hoạt động cuối cùng (`409`) | `Sprint3AdminAndIncidentIntegrationTests` | **PASS** |
| **E2E-05** | Báo cáo & Xử lý Sự cố chuyến xe (Sprint 3) | Tài xế báo sự cố (`OPEN`) → Admin xem danh sách & chi tiết chuyến có `activeIncident` → Bắt đầu xử lý (`IN_PROGRESS`) → Ghi nhận kết quả (`RESOLVED`) → Dữ liệu lưu bền vững trong DB sau F5 | `Sprint3AdminAndIncidentIntegrationTests` + Live Browser E2E | **PASS** |
