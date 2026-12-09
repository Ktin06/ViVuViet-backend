# Kế Hoạch Kiểm Thử Backend (Test Plan — ViVuViet)

## 1. Mục tiêu & Phạm vi
Đảm bảo toàn bộ **72 REST endpoints** trên **17 Controller**, **22 bảng PostgreSQL 16 (4NF)**, **5 Trigger**, và **5 Design Patterns** hoạt động đúng đặc tả nghiệp vụ xuyên suốt Sprint 1 – Sprint 3, không lỗi hồi quy (regression) và không xảy ra double-booking khi nhiều người đặt cùng ghế đồng thời.

---

## 2. Chiến lược Kiểm thử (Test Pyramid)

| Tầng kiểm thử | Công cụ | Vị trí | Số lượng thực tế |
|---|---|---|---|
| **Unit Tests** | JUnit 5 + AssertJ + Mockito | `src/test/java/com/example/vivuviet/unit/**/*Test.java` | **20 file / 118 ca `@Test`** (6 core/pattern suites + 14/14 `ServiceImpl` suites) |
| **Integration Tests** | Spring Boot Test + MockMvc + H2/PG | `src/test/java/com/example/vivuviet/*Tests.java` | **7 file / 7 suite** (Auth/RBAC negative, Route/Trip/Booking edge & concurrency, Driver lifecycle, Dashboard, Admin, Incident) |
| **Database & Docker Smoke Test** | PostgreSQL 16 + Flyway `V1..V8` + Hibernate `validate` | `compose.yaml` + `DemoDataSeeder` | **22 bảng, 5 triggers, 1 partial unique index** |
| **Live Full-Stack E2E** | Browser E2E trên Admin / Customer / Driver FE kết nối BE thật | `localhost:8080` + `localhost:3000` | **8/8 màn hình Admin + luồng Customer & Driver** |

---

## 3. Ma trận Phân quyền RBAC cần kiểm chứng

| Nhóm API | Public | `CUSTOMER` | `DRIVER` | `COMPANY_ADMIN` |
|---|:---:|:---:|:---:|:---:|
| `/api/v1/auth/*`, `/api/v1/areas`, `/api/v1/public/trips/**` | ✅ | ✅ | ✅ | ✅ |
| `/api/v1/me/**` (profile, my-companies) | ❌ 401 | ✅ | ✅ | ✅ |
| `/api/v1/bookings/**` (Customer đặt/hủy vé của mình) | ❌ 401 | ✅ | ✅ | ✅ |
| `/api/v1/me/driver-trips/**`, `/api/v1/me/driver-vehicle` | ❌ 401 | ❌ 403 | ✅ | ❌ 403 |
| `/api/v1/bus-companies/{companyId}/**` (CRUD Tuyến, Chuyến, Xe, Tài xế, Vé, Dashboard, Doanh thu, Admin, Sự cố) | ❌ 401 | ❌ 403 | ❌ 403 | ✅ *(đúng `companyId`)* |

---

## 4. Nguồn dữ liệu kiểm thử (Test Data)
1. **Unit Test Fixtures:** Dữ liệu cô lập trong bộ nhớ (không chạm DB), không chứa PII thật.
2. **Integration Test Profile (`application-test.properties`):** Tự sinh mới dữ liệu sạch cho mỗi suite, kiểm chứng cả 2-thread concurrency đặt cùng 1 ghế.
3. **Demo Seeder (`DemoDataSeeder.java`):** Bật qua biến môi trường `APP_SEED_DEMO_DATA=true`, nạp sẵn 1 nhà xe mẫu, 6 khu vực, tuyến đường, xe, sơ đồ ghế, tài xế, chuyến xe, đơn đặt vé mẫu và tài khoản test cho 3 vai trò (`admin@vivuviet.vn`, `driver1@vivuviet.vn`, `customer1@vivuviet.vn`).
