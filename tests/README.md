# Kế Hoạch Kiểm Thử Backend (Test Plan — ViVuViet)

## 1. Mục tiêu & Phạm vi
Đảm bảo toàn bộ **72 REST endpoints** trên **17 Controller**, **22 bảng PostgreSQL 16 (4NF)**, **5 Trigger**, và **5 Design Patterns** hoạt động đúng đặc tả nghiệp vụ xuyên suốt Sprint 1 – Sprint 3, không lỗi hồi quy (regression) và không xảy ra double-booking khi nhiều người đặt cùng ghế đồng thời.

---

## 2. Chiến lược Kiểm thử (Test Pyramid)

| Tầng kiểm thử | Công cụ | Vị trí | Số lượng thực tế |
|---|---|---|---|
| **Unit Tests** | JUnit 5 + AssertJ + Mockito | `src/test/java/com/example/vivuviet/unit/**/*Test.java` | **21 file / 148 ca `@Test`** (6 core/pattern + 14/14 `ServiceImpl` + 1 `RequestCorrelationFilterTest`) |
| **Integration Tests** | Spring Boot Test + MockMvc + H2 | `src/test/java/com/example/vivuviet/integration/*Tests.java` | **8 file / 43 ca `@Test`** (Booking hold/confirm/expiry, overlap/publish/departure, concurrency) |
| **Integration Tests (root)** | Spring Boot Test + MockMvc + H2 | `src/test/java/com/example/vivuviet/*Tests.java` | **9 file / 18 ca `@Test`** (Auth/RBAC negative, Route/Trip/Booking edge, Driver lifecycle, Dashboard, Admin, Incident, Smoke, seed/security) |
| **PostgreSQL Testcontainers (v4)** | Testcontainers `postgres:16-alpine` + Flyway `V1..V8` + 5 trigger + unique index | `integration/Postgres{Schema,Trigger,Concurrency}IntegrationTest` | **12 ca `@Test`**, chạy thật trên DB PostgreSQL 16 (docker), 0 skip |
| **Live Full-Stack E2E** | Browser E2E trên Admin / Customer / Driver FE kết nối BE thật | `localhost:8080` + `localhost:3000` | **8/8 màn hình Admin + luồng Customer & Driver** |

---

## 3. Ma trận Phân quyền RBAC cần kiểm chứng

| Nhóm API | Public | `CUSTOMER` | `DRIVER` | `COMPANY_ADMIN` |
|---|:---:|:---:|:---:|:---:|
| `/auth/*`, `/areas`, `/trips/**` | ✅ | ✅ | ✅ | ✅ |
| `/me/**` (`profile`, `companies`) | ❌ 401 | ✅ | ✅ | ✅ |
| `/me/bookings/**` (Customer đặt/xác nhận/hủy vé của mình) | ❌ 401 | ✅ | ✅ | ✅ |
| `/me/driver-trips/**`, `/me/driver-vehicle`, `/me/driver-profile` | ❌ 401 | ❌ 403 | ✅ | ❌ 403 |
| `/bus-companies/{companyId}/**` (CRUD Tuyến, Chuyến, Xe, Tài xế, Đơn đặt, Khách hàng, Dashboard, Doanh thu, Admin, Sự cố) | ❌ 401 | ❌ 403 | ❌ 403 | ✅ *(đúng `companyId`)* |

---

## 4. Nguồn dữ liệu kiểm thử (Test Data)
1. **Unit Test Fixtures:** Dữ liệu cô lập trong bộ nhớ (không chạm DB), không chứa PII thật.
2. **Integration Test Profile (`application-test.properties`, H2 PG-mode) & `application-testcontainers.properties` (PostgreSQL 16 Docker):** Tự sinh dữ liệu sạch cho mỗi suite; kiểm chứng concurrency đặt cùng 1 ghế trên PostgreSQL thật (`PostgresConcurrencyIntegrationTest`) và trên H2.
3. **Demo Seeder (`DemoDataSeeder.java`):** Bật qua biến môi trường `APP_SEED_DEMO_DATA=true`, nạp sẵn 1 nhà xe mẫu, 6 khu vực, tuyến đường, xe, sơ đồ ghế, tài xế, chuyến xe, đơn đặt vé mẫu và tài khoản test cho 3 vai trò (`admin@vivuviet.vn`, `driver1@vivuviet.vn`, `customer1@vivuviet.vn`).

---

## 5. Danh mục Tài liệu Đặc tả & Báo cáo Kiểm thử

| Loại tài liệu | Phân hệ / Phạm vi | Đường dẫn |
|---|---|---|
| **Tổng hợp Ca kiểm thử & E2E** | Toàn hệ thống (cuối R5: 50 suite / 347 test; ảnh chụp R2: 38 suite / 209 `@Test`) | [cases/functional-and-e2e.md](cases/functional-and-e2e.md) |
| **Đặc tả Test `FN-01`** | Xác thực, Phân quyền & Hồ sơ (`UC-01..03`) | [cases/fn-01-auth-profile.md](cases/fn-01-auth-profile.md) |
| **Đặc tả Test `FN-02`** | Tìm kiếm Chuyến & Đặt vé Khách hàng (`UC-04..07`) | [cases/fn-02-search-booking.md](cases/fn-02-search-booking.md) |
| **Đặc tả Test `FN-03`** | Tác nghiệp Tài xế (`UC-08..11`) | [cases/fn-03-driver-operations.md](cases/fn-03-driver-operations.md) |
| **Đặc tả Test `FN-04`** | Quản trị & Điều hành Nhà xe (`UC-12..18`) | [cases/fn-04-company-admin.md](cases/fn-04-company-admin.md) |
| **Báo cáo thực thi** | Kết quả Surefire 347/347 PASS (50 suite, cuối R5; R2: 209/209) & Live E2E | [report/execution-report.md](report/execution-report.md) |
| **Báo cáo lỗi** | `BUG-001` – `BUG-025` (Fixed & Verified) | [report/bug-report.md](report/bug-report.md) |
