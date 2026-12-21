# Báo Cáo Thực Thi Kiểm Thử (Test Execution Report)

- **Ngày thực thi:** 21/12/2026 (cập nhật V4)
- **Môi trường:** Java 17, Spring Boot 4.1.2, Hibernate 7.4, PostgreSQL 16 (Docker / Testcontainers) & H2 PG-compatibility (Surefire)
- **Lệnh kiểm chứng:** `sh ./mvnw -q test` (tương đương `./mvnw test -B`; `mvnw` ở mode `100644`)
- **Kết quả tổng thể:** **54 file test nguồn, 50 suite Surefire, 347 lượt thực thi — 100% PASS (`0` fail, `0` error, `0` skipped)** (tăng từ mốc trước V4: `27` suite / `141` `@Test`)

---

## 1. Kết quả Kiểm thử Tự động (Maven Surefire — 50 Test Suites / 347 Lượt thực thi)

> Ghi chú: Trong `54` file Java dưới `src/test/java`, có `4` lớp cơ sở trừu tượng (`AbstractAnhApiIntegrationTest`, `AbstractBookingCancelIntegrationTest`, `AbstractPostgresIntegrationTest`, `AbstractTripIntegrationTest`) và **`50` suite thực thi trực tiếp qua Surefire** gồm `325 @Test` và `4 @ParameterizedTest` (`22` giá trị đầu vào tại `CreateBookingRequestValidatorTest`), tổng cộng **`347` lượt thực thi (`100%` PASS)**.

| # | Test Suite | Số lượt | Pass | Fail | Error | Skipped |
|---|---|---:|---:|---:|---:|---:|
| 1 | `CreateBookingRequestValidatorTest` *(2 `@Test` + 4 `@ParameterizedTest`)* | 24 | 24 | 0 | 0 | 0 |
| 2 | `BookingServiceImplTest` | 15 | 15 | 0 | 0 | 0 |
| 3 | `GlobalExceptionHandlerTest` | 15 | 15 | 0 | 0 | 0 |
| 4 | `TripServiceImplTest` | 15 | 15 | 0 | 0 | 0 |
| 5 | `AuthServiceImplTest` | 14 | 14 | 0 | 0 | 0 |
| 6 | `DriverServiceImplTest` | 14 | 14 | 0 | 0 | 0 |
| 7 | `BookingCancelRulesIntegrationTests` | 13 | 13 | 0 | 0 | 0 |
| 8 | `JwtServiceTest` | 13 | 13 | 0 | 0 | 0 |
| 9 | `LoginAttemptServiceTest` | 12 | 12 | 0 | 0 | 0 |
| 10 | `BookingCancelEdgeIntegrationTests` | 11 | 11 | 0 | 0 | 0 |
| 11 | `BookingHoldConfirmIntegrationTests` | 11 | 11 | 0 | 0 | 0 |
| 12 | `TripCancelValidationIntegrationTests` | 10 | 10 | 0 | 0 | 0 |
| 13 | `VehicleServiceImplTest` | 10 | 10 | 0 | 0 | 0 |
| 14 | `AuthLoginThrottleIntegrationTests` | 9 | 9 | 0 | 0 | 0 |
| 15 | `TripAssignmentOverlapIntegrationTests` | 9 | 9 | 0 | 0 | 0 |
| 16 | `BookingViewFilterRegistryTest` | 8 | 8 | 0 | 0 | 0 |
| 17 | `ProfileServiceImplTest` | 8 | 8 | 0 | 0 | 0 |
| 18 | `PublicTripResponseSecurityTest` | 8 | 8 | 0 | 0 | 0 |
| 19 | `RevenueCancelledCollectedTest` | 8 | 8 | 0 | 0 | 0 |
| 20 | `SecurityProfileConfigTest` | 8 | 8 | 0 | 0 | 0 |
| 21 | `BookingPhoneValidationIntegrationTests` | 7 | 7 | 0 | 0 | 0 |
| 22 | `NormalizationUtilsTest` | 7 | 7 | 0 | 0 | 0 |
| 23 | `PostgresTriggerIntegrationTest` *(Testcontainers PG16)* | 7 | 7 | 0 | 0 | 0 |
| 24 | `RouteServiceImplTest` | 7 | 7 | 0 | 0 | 0 |
| 25 | `CompanyAdminServiceImplTest` | 6 | 6 | 0 | 0 | 0 |
| 26 | `CompanyDriverServiceImplTest` | 6 | 6 | 0 | 0 | 0 |
| 27 | `CompanyIncidentServiceImplTest` | 6 | 6 | 0 | 0 | 0 |
| 28 | `RequestCorrelationFilterTest` | 6 | 6 | 0 | 0 | 0 |
| 29 | `TripPublishIdempotencyTest` | 6 | 6 | 0 | 0 | 0 |
| 30 | `BookingExpiryPolicyIntegrationTests` | 5 | 5 | 0 | 0 | 0 |
| 31 | `RevenueServiceImplTest` | 5 | 5 | 0 | 0 | 0 |
| 32 | `TripDepartureRulesIntegrationTests` | 5 | 5 | 0 | 0 | 0 |
| 33 | `AuthDemoSeedTest` | 4 | 4 | 0 | 0 | 0 |
| 34 | `CompanyCustomerServiceImplTest` | 4 | 4 | 0 | 0 | 0 |
| 35 | `PaymentCollectionConcurrencyTests` *(Testcontainers PG16)* | 4 | 4 | 0 | 0 | 0 |
| 36 | `PostgresSchemaIntegrationTest` *(Testcontainers PG16)* | 4 | 4 | 0 | 0 | 0 |
| 37 | `AreaServiceImplTest` | 3 | 3 | 0 | 0 | 0 |
| 38 | `DashboardServiceImplTest` | 3 | 3 | 0 | 0 | 0 |
| 39 | `PricingStrategySelectionIntegrationTest` | 3 | 3 | 0 | 0 | 0 |
| 40 | `FarePricingStrategyTest` | 2 | 2 | 0 | 0 | 0 |
| 41 | `TripBookingEdgeIntegrationTests` | 2 | 2 | 0 | 0 | 0 |
| 42 | `TripHistoryEventListenerTest` | 2 | 2 | 0 | 0 | 0 |
| 43 | `AuthAndTripIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 44 | `AuthRbacNegativeIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 45 | `DriverIncidentLifecycleIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 46 | `PostgresConcurrencyIntegrationTest` *(Testcontainers PG16)* | 1 | 1 | 0 | 0 | 0 |
| 47 | `Sprint2BookingDriverDashboardTests` | 1 | 1 | 0 | 0 | 0 |
| 48 | `Sprint3AdminAndIncidentIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 49 | `TripPublishConflictIntegrationTests` | 1 | 1 | 0 | 0 | 0 |
| 50 | `ViVuVietApplicationTests` | 1 | 1 | 0 | 0 | 0 |
| | **TỔNG CỘNG (54 file nguồn / 50 suite Surefire)** | **347** | **347 (`100%`)** | **0** | **0** | **0** |

---

## 2. Kết quả Kiểm thử Tích hợp Live (Docker PostgreSQL 16 + 3 Frontend)

| Hạng mục | Kết quả | Ghi chú |
|---|---|---|
| Flyway `V1..V8` trên PostgreSQL 16 sạch | **PASS** | `22` bảng 4NF, `5` triggers, `1` partial unique index tạo không lỗi |
| Testcontainers `postgres:16-alpine` (V4) | **PASS (`16/16`)** | `PostgresSchemaIntegrationTest` (`4`), `PostgresTriggerIntegrationTest` (`7`), `PostgresConcurrencyIntegrationTest` (`1`), `PaymentCollectionConcurrencyTests` (`4`) — chạy thật trên Docker, `0` skipped |
| Mutation Testing (V4) | **PASS (`20/20`)** | `20/20` KILLED (`0` survived) |
| Hibernate `spring.jpa.hibernate.ddl-auto=validate` | **PASS** | `100%` Entity khớp schema SQL |
| Admin FE (`ViVuViet-frontend-admin`) — `9/9` màn hình | **PASS** | Đăng nhập, Tổng quan 1-API, Tuyến, Xe, Tài xế, Chuyến + Sự cố (`OPEN → IN_PROGRESS → RESOLVED`), Đơn đặt, Khách hàng, Doanh thu 1-API |
| Customer FE (`ViVuViet-frontend-user`) — Tìm chuyến & Đặt vé | **PASS** | Khớp query params camelCase, luồng đặt/xác nhận/hủy vé & E2E Playwright (`4/5` PASS, `1` skip có lý do dữ liệu) |
| Driver FE (`ViVuViet-frontend-driver`) — Danh sách chuyến, Xe & Tác nghiệp | **PASS** | Khớp `/me/driver-trips`, `/me/driver-vehicle` 1-API, đón/trả khách, thu tiền, báo sự cố |
