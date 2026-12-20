# Bằng Chứng Kiểm Chứng & Regression Checklist (`VALIDATION.md`)

Tài liệu ghi nhận bằng chứng kiểm chứng qua 3 Sprint và danh mục kiểm tra hồi quy (Regression Checklist) trước khi bàn giao / deploy.

---

## 1. Nhật ký Kiểm chứng theo Sprint

| Sprint | Mốc kiểm chứng | Bằng chứng thực thi | Kết quả |
|---|---|---|---|
| **Sprint 1** | Nền tảng, Flyway `V1..V3, V5`, Auth/JWT/RBAC, Area/Route/Trip | `AuthAndTripIntegrationTests` + `JwtServiceTest` + `NormalizationUtilsTest` + Swagger UI `/swagger-ui.html` | **PASS** |
| **Sprint 2** | Flyway `V4, V6, V7`, Booking Anti-Double-Booking, Vehicle, Driver, Dispatch, Driver App | `Sprint2BookingDriverDashboardTests` (gồm 2-thread concurrency test) + `FarePricingStrategyTest` + `BookingViewFilterRegistryTest` + `TripHistoryEventListenerTest` | **PASS** |
| **Sprint 3** | Flyway `V8`, Dashboard & Revenue 1-API, Company Admin Anti-Lockout, Incident Workflow, Audit & Render Deploy | `Sprint3AdminAndIncidentIntegrationTests` + `AuthRbacNegativeIntegrationTests` + `TripBookingEdgeIntegrationTests` + `DriverIncidentLifecycleIntegrationTests` + 14 `ServiceImpl` Unit Suites + `GlobalExceptionHandlerTest` + Live Docker PG16 + Live Admin/Customer/Driver FE E2E + Render Docker Build | **PASS** |

---

## 2. Regression Checklist (Chốt trước Release v1.0)

- [x] **Build & Test:** `./mvnw test -B` chạy sạch **141/141 ca test (27 suites gồm 14/14 ServiceImpl Unit Tests & 7 Integration/Smoke Suites, 0 fail, 0 error)**.
- [x] **Database Migration:** `docker compose up --build` chạy Flyway `V1..V8` trên PostgreSQL 16 trống thành công, Hibernate `ddl-auto=validate` hợp lệ 100%.
- [x] **Security & RBAC:** Không đặt khóa JWT mặc định công khai trong `compose.yaml`/`application.properties` (tự sinh khóa 256-bit ngẫu nhiên khi chưa cấu hình `AUTH_JWT_SECRET`); token giả mạo / hết hạn / bị sửa chữ ký / đã logout trong `blacklist_tokens` đều bị chặn `401`; API công khai không lộ `driverWage`; API khách không lộ UUID nội bộ (`cancelledBy`); tài khoản khác role hoặc khác `companyId` bị chặn `403`.
- [x] **Booking, Dispatch & Reconciliation Guards:** Chặn trùng lịch xe/tài xế ở cả 3 bước (`assign`, `PATCH`, `publish`); chặn xác nhận giữ chỗ sau khi xe xuất bến (`409`); chặn hủy đơn khi chuyến đang chạy/đã hoàn thành hoặc khách tự hủy sau khi đã thu tiền (`409`); bảo toàn `collectedRevenue` từ `ticket_collections` kể cả khi chuyến/vé bị hủy để đối soát hoàn tiền; chuẩn hóa lỗi client `400 / 404 / 405`.
- [x] **Concurrency (Anti-Double-Booking):** 2 yêu cầu đặt cùng 1 ghế đồng thời chỉ cho phép đúng 1 yêu cầu thành công (`200 OK`), yêu cầu còn lại nhận `409 Conflict`.
- [x] **Design Patterns:** Kiểm chứng đầy đủ 5/5 mẫu (Singleton, MVC, Repository, Strategy ×2, Observer).
- [x] **Admin Anti-Lockout:** Không thể tự khóa chính mình hoặc khóa tài khoản `COMPANY_ADMIN` hoạt động cuối cùng; reset mật khẩu thu hồi toàn bộ `auth_sessions` cũ.
- [x] **Incident Persistence:** Luồng sự cố `OPEN → IN_PROGRESS → RESOLVED` lưu xuống DB và còn nguyên sau khi tải lại trang (F5).
- [x] **Cloud Deployment:** `Dockerfile` multi-stage build thành công trên Render, tự động bind cổng động `${PORT:8080}`.
