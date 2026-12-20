# Báo Cáo Thực Thi Kiểm Thử (Test Execution Report)

- **Ngày thực thi:** 20/12/2026
- **Môi trường:** Java 17, Spring Boot 4.1.2, Hibernate 7.4, PostgreSQL 16 (Docker) & H2 PG-compatibility (Surefire)
- **Lệnh kiểm chứng:** `./mvnw test -B`

---

## 1. Kết quả Kiểm thử Tự động (Maven Surefire — 27 Test Suites / 141 Test Cases)

| # | Test Suite | Loại | Số ca (`@Test`) | Pass | Fail | Error | Skipped |
|---|---|---|---:|---:|---:|---:|---:|
| 1 | `NormalizationUtilsTest` | Unit (Util) | 7 | 7 | 0 | 0 | 0 |
| 2 | `JwtServiceTest` | Unit (Security) | 8 | 8 | 0 | 0 | 0 |
| 3 | `FarePricingStrategyTest` | Unit (Pattern) | 2 | 2 | 0 | 0 | 0 |
| 4 | `BookingViewFilterRegistryTest` | Unit (Pattern) | 8 | 8 | 0 | 0 | 0 |
| 5 | `TripHistoryEventListenerTest` | Unit (Observer) | 2 | 2 | 0 | 0 | 0 |
| 6 | `GlobalExceptionHandlerTest` | Unit (Exception) | 6 | 6 | 0 | 0 | 0 |
| 7 | `AuthServiceImplTest` | Unit (Service) | 11 | 11 | 0 | 0 | 0 |
| 8 | `ProfileServiceImplTest` | Unit (Service) | 8 | 8 | 0 | 0 | 0 |
| 9 | `AreaServiceImplTest` | Unit (Service) | 3 | 3 | 0 | 0 | 0 |
| 10 | `RouteServiceImplTest` | Unit (Service) | 7 | 7 | 0 | 0 | 0 |
| 11 | `TripServiceImplTest` | Unit (Service) | 15 | 15 | 0 | 0 | 0 |
| 12 | `BookingServiceImplTest` | Unit (Service) | 11 | 11 | 0 | 0 | 0 |
| 13 | `CompanyCustomerServiceImplTest` | Unit (Service) | 4 | 4 | 0 | 0 | 0 |
| 14 | `VehicleServiceImplTest` | Unit (Service) | 10 | 10 | 0 | 0 | 0 |
| 15 | `CompanyDriverServiceImplTest` | Unit (Service) | 6 | 6 | 0 | 0 | 0 |
| 16 | `DriverServiceImplTest` | Unit (Service) | 7 | 7 | 0 | 0 | 0 |
| 17 | `DashboardServiceImplTest` | Unit (Service) | 3 | 3 | 0 | 0 | 0 |
| 18 | `RevenueServiceImplTest` | Unit (Service) | 3 | 3 | 0 | 0 | 0 |
| 19 | `CompanyAdminServiceImplTest` | Unit (Service) | 6 | 6 | 0 | 0 | 0 |
| 20 | `CompanyIncidentServiceImplTest` | Unit (Service) | 6 | 6 | 0 | 0 | 0 |
| 21 | `ViVuVietApplicationTests` | Smoke / Context | 1 | 1 | 0 | 0 | 0 |
| 22 | `AuthAndTripIntegrationTests` | Integration (Sprint 1) | 1 | 1 | 0 | 0 | 0 |
| 23 | `Sprint2BookingDriverDashboardTests` | Integration (Sprint 2 + Concurrency) | 1 | 1 | 0 | 0 | 0 |
| 24 | `Sprint3AdminAndIncidentIntegrationTests` | Integration (Sprint 3) | 1 | 1 | 0 | 0 | 0 |
| 25 | `AuthRbacNegativeIntegrationTests` | Integration (RBAC 401/403 Negative) | 1 | 1 | 0 | 0 | 0 |
| 26 | `TripBookingEdgeIntegrationTests` | Integration (Edge & 14 QA Regression Cases) | 2 | 2 | 0 | 0 | 0 |
| 27 | `DriverIncidentLifecycleIntegrationTests` | Integration (Driver & Incident Lifecycle) | 1 | 1 | 0 | 0 | 0 |
| | **TỔNG CỘNG** | **27 Test Suites (14/14 ServiceImpl covered)** | **141** | **141 (100%)** | **0** | **0** | **0** |

---

## 2. Kết quả Kiểm thử Tích hợp Live (Docker PostgreSQL 16 + 3 Frontend)

| Hạng mục | Kết quả | Ghi chú |
|---|---|---|
| Flyway `V1..V8` trên PostgreSQL 16 sạch | **PASS** | 22 bảng, 5 triggers, 1 partial unique index tạo không lỗi |
| Hibernate `spring.jpa.hibernate.ddl-auto=validate` | **PASS** | 100% Entity khớp schema SQL |
| Admin FE (`ViVuViet-frontend-admin`) — 8/8 màn hình | **PASS** | Dashboard 1-API, Doanh thu 1-API, Tuyến, Chuyến + Sự cố (`OPEN → IN_PROGRESS → RESOLVED`), Đặt vé, Xe, Tài xế, Khách hàng |
| Customer FE (`ViVuViet-frontend-user`) — Tìm chuyến & Đặt vé | **PASS** | Khớp query params camelCase & luồng đặt/hủy vé |
| Driver FE (`ViVuViet-frontend-driver`) — Danh sách chuyến, Xe & Tác nghiệp | **PASS** | Khớp `/me/driver-trips`, `/me/driver-vehicle` 1-API |
