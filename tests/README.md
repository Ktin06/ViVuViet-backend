# Kế Hoạch Kiểm Thử Backend (Test Plan — ViVuViet)

## 1. Mục tiêu & Phạm vi
Đảm bảo toàn bộ **72 REST endpoints** trên **17 Controller**, **22 bảng PostgreSQL 16 (4NF)**, **5 Trigger**, và **5 Design Patterns** hoạt động đúng đặc tả nghiệp vụ xuyên suốt Sprint 1 – Sprint 3, không lỗi hồi quy (regression) và không xảy ra double-booking khi nhiều người đặt cùng ghế đồng thời.

---

## 2. Chiến lược Kiểm thử (Test Pyramid)

| Tầng kiểm thử | Công cụ | Vị trí | Số lượng thực tế |
|---|---|---|---|
| **Unit Tests** | JUnit 5 + AssertJ + Mockito | `src/test/java/com/example/vivuviet/unit/**/*Test.java` | **24 suite / 208 lượt thực thi** (10 core/pattern/validator/filter/security + 14/14 `ServiceImpl`) |
| **Integration Tests (H2)** | Spring Boot Test + MockMvc + H2 | `src/test/java/com/example/vivuviet/integration/*Tests.java` *(+4 lớp abstract base)* | **13 suite / 103 lượt thực thi** (Booking cancel/hold/confirm/expiry/phone, throttle `429`, overlap/publish/departure, public trip security, revenue) |
| **Integration & Config (root/config)** | Spring Boot Test + MockMvc + H2 | `src/test/java/com/example/vivuviet/{,config/}*Test*.java` | **9 suite / 20 lượt thực thi** (Auth/RBAC negative, Route/Trip/Booking edge, Driver lifecycle, Dashboard, Admin, Incident, Smoke, JWT config/seed) |
| **PostgreSQL 16 Testcontainers (V4)** | Testcontainers `postgres:16-alpine` + Flyway `V1..V8` + 5 trigger + unique index | `integration/{Postgres*IntegrationTest,PaymentCollectionConcurrencyTests}` | **4 suite / 16 ca `@Test`** (`4` Schema + `7` Trigger + `1` Concurrency ghế 10 luồng + `4` Thu tiền đồng thời), chạy thật trên Docker, `0` skip |
| **Live Full-Stack E2E** | Browser E2E trên Admin / Customer / Driver FE kết nối BE thật | `localhost:8080` + `localhost:3000..3002` | **9/9 màn hình Admin + luồng Customer & Driver** (Playwright `4/5` PASS, `1` skip có chú thích dữ liệu) |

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
| **Tổng hợp Ca kiểm thử & E2E** | Toàn hệ thống (`54` file / `50` suite / `347` lượt thực thi; trước V4: `27` suite / `141` `@Test`) | [cases/functional-and-e2e.md](cases/functional-and-e2e.md) |
| **Đặc tả Test `FN-01`** | Xác thực, Phân quyền & Hồ sơ (`UC-01..03`) | [cases/fn-01-auth-profile.md](cases/fn-01-auth-profile.md) |
| **Đặc tả Test `FN-02`** | Tìm kiếm Chuyến & Đặt vé Khách hàng (`UC-04..07`) | [cases/fn-02-search-booking.md](cases/fn-02-search-booking.md) |
| **Đặc tả Test `FN-03`** | Tác nghiệp Tài xế (`UC-08..11`) | [cases/fn-03-driver-operations.md](cases/fn-03-driver-operations.md) |
| **Đặc tả Test `FN-04`** | Quản trị & Điều hành Nhà xe (`UC-12..18`) | [cases/fn-04-company-admin.md](cases/fn-04-company-admin.md) |
| **Báo cáo thực thi** | Kết quả Surefire `347/347` PASS (`54` file / `50` suite, gồm `16` ca Testcontainers PG16) & Live E2E | [report/execution-report.md](report/execution-report.md) |
| **Báo cáo lỗi** | `BUG-001` – `BUG-025` (Fixed & Verified) | [report/bug-report.md](report/bug-report.md) |
