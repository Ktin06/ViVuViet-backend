# Báo Cáo Thực Thi Kiểm Thử (Test Execution Report)

- **Ngày thực thi:** 21/12/2026 (cập nhật v4)
- **Môi trường:** Java 17, Spring Boot 4.1.2, Hibernate 7.4, PostgreSQL 16 (Docker) & H2 PG-compatibility (Surefire)
- **Lệnh kiểm chứng:** `sh ./mvnw -q test` (tương đương `./mvnw test -B`; `mvnw` ở mode 100644) — kết quả cuối R5 (21/12/2026): **347/347 PASS** (50 suite, gồm 16 PostgreSQL Testcontainers); bảng 38 suite/211 bên dưới là ảnh chụp R2

---

## 1. Kết quả Kiểm thử Tự động (Maven Surefire — ảnh chụp R2: 38 Test Suites / 211 Test Cases; cuối R5: 50 suite / 347 test)

Chạy trên `main` sau khi merge W-HUY-03 (`sh ./mvnw -q test`, lệnh tương đương `./mvnw test -B` vì `mvnw` lưu mode 100644): **211/211 PASS, 0 fail, 0 error, 0 skipped** (log `temp/v4-log/R2-test-be-seedfix.log` — ảnh chụp R2; số cuối R5: **347/347 PASS, 50 suite**, log `temp/v4-log/R3-test-be.log`, gồm 16 PostgreSQL Testcontainers).

| # | Test Suite | Số ca (`@Test`) | Pass | Fail | Error | Skipped |
|---|---|---:|---:|---:|---:|---:|
| 1 | `TripServiceImplTest` | 15 | 15 | 0 | 0 | 0 |
| 2 | `JwtServiceTest` | 13 | 13 | 0 | 0 | 0 |
| 3 | `AuthServiceImplTest` | 11 | 11 | 0 | 0 | 0 |
| 4 | `BookingHoldConfirmIntegrationTests` | 11 | 11 | 0 | 0 | 0 |
| 5 | `BookingServiceImplTest` | 11 | 11 | 0 | 0 | 0 |
| 6 | `GlobalExceptionHandlerTest` | 10 | 10 | 0 | 0 | 0 |
| 7 | `VehicleServiceImplTest` | 10 | 10 | 0 | 0 | 0 |
| 8 | `TripAssignmentOverlapIntegrationTests` | 9 | 9 | 0 | 0 | 0 |
| 9 | `BookingViewFilterRegistryTest` | 8 | 8 | 0 | 0 | 0 |
| 10 | `ProfileServiceImplTest` | 8 | 8 | 0 | 0 | 0 |
| 11 | `DriverServiceImplTest` | 7 | 7 | 0 | 0 | 0 |
| 12 | `NormalizationUtilsTest` | 7 | 7 | 0 | 0 | 0 |
| 13 | `PostgresTriggerIntegrationTest` | 7 | 7 | 0 | 0 | 0 |
| 14 | `RouteServiceImplTest` | 7 | 7 | 0 | 0 | 0 |
| 15 | `CompanyAdminServiceImplTest` | 6 | 6 | 0 | 0 | 0 |
| 16 | `CompanyDriverServiceImplTest` | 6 | 6 | 0 | 0 | 0 |
| 17 | `CompanyIncidentServiceImplTest` | 6 | 6 | 0 | 0 | 0 |
| 18 | `RequestCorrelationFilterTest` | 6 | 6 | 0 | 0 | 0 |
| 19 | `SecurityProfileConfigTest` | 8 | 8 | 0 | 0 | 0 |
| 20 | `BookingExpiryPolicyIntegrationTests` | 5 | 5 | 0 | 0 | 0 |
| 21 | `TripDepartureRulesIntegrationTests` | 5 | 5 | 0 | 0 | 0 |
| 22 | `AuthDemoSeedTest` | 4 | 4 | 0 | 0 | 0 |
| 23 | `CompanyCustomerServiceImplTest` | 4 | 4 | 0 | 0 | 0 |
| 24 | `PostgresSchemaIntegrationTest` | 4 | 4 | 0 | 0 | 0 |
| 25 | `AreaServiceImplTest` | 3 | 3 | 0 | 0 | 0 |
| 26 | `DashboardServiceImplTest` | 3 | 3 | 0 | 0 | 0 |
| 27 | `RevenueServiceImplTest` | 3 | 3 | 0 | 0 | 0 |
| 28 | `FarePricingStrategyTest` | 1 | 1 | 0 | 0 | 0 |
| 29 | `TripBookingEdgeIntegrationTests` | 2 | 2 | 0 | 0 | 0 |
| 30 | `TripHistoryEventListenerTest` | 2 | 2 | 0 | 0 | 0 |
| 31 | `AuthAndTripIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 32 | `AuthRbacNegativeIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 33 | `DriverIncidentLifecycleIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 34 | `PostgresConcurrencyIntegrationTest` | 1 | 1 | 0 | 0 | 0 |
| 35 | `Sprint2BookingDriverDashboardTests` | 1 | 1 | 0 | 0 | 0 |
| 36 | `Sprint3AdminAndIncidentIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 37 | `TripPublishConflictIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 38 | `ViVuVietApplicationTests` | 1 | 1 | 0 | 0 | 0 |
| | **TỔNG CỘNG** | **38 Test Suites (ảnh chụp R2 — 21 unit + 8 integration + 9 root/config/PG; cuối R5: 50 suite/347 test)** | **211** | **211 (100%)** | **0** | **0** | **0** |

---

## 2. Kết quả Kiểm thử Tích hợp Live (Docker PostgreSQL 16 + 3 Frontend)

| Hạng mục | Kết quả | Ghi chú |
|---|---|---|
| Flyway `V1..V8` trên PostgreSQL 16 sạch | **PASS** | 22 bảng, 5 triggers, 1 partial unique index tạo không lỗi |
| Testcontainers `postgres:16-alpine` (v4) | **PASS** | 12 ca `@Test` (`PostgresSchemaIntegrationTest` 4, `PostgresTriggerIntegrationTest` 7, `PostgresConcurrencyIntegrationTest` 1), chạy thật trên Docker, 0 skipped |
| Hibernate `spring.jpa.hibernate.ddl-auto=validate` | **PASS** | 100% Entity khớp schema SQL |
| Admin FE (`ViVuViet-frontend-admin`) — 8/8 màn hình | **PASS** | Dashboard 1-API, Doanh thu 1-API, Tuyến, Chuyến + Sự cố (`OPEN → IN_PROGRESS → RESOLVED`), Đặt vé, Xe, Tài xế, Khách hàng |
| Customer FE (`ViVuViet-frontend-user`) — Tìm chuyến & Đặt vé | **PASS** | Khớp query params camelCase & luồng đặt/hủy vé |
| Driver FE (`ViVuViet-frontend-driver`) — Danh sách chuyến, Xe & Tác nghiệp | **PASS** | Khớp `/me/driver-trips`, `/me/driver-vehicle` 1-API |
