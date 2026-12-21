# Bằng Chứng Kiểm Chứng & Regression Checklist (`VALIDATION.md`)

Tài liệu ghi nhận bằng chứng kiểm chứng qua 3 Sprint cùng đợt rà soát kỹ thuật V4 (21/12/2026) và danh mục kiểm tra hồi quy (`Regression Checklist`) trước khi phát hành.

---

## 1. Tổng hợp kết quả kiểm chứng V4 (21/12/2026)

| Hạng mục kiểm chứng | Lệnh / Công cụ | Kết quả đo thực tế | Ghi chú |
|---|---|---|---|
| **Automated Test Suite (BE)** | `sh ./mvnw -q test` | **54 file test / 50 suite Surefire / 347 lượt thực thi (`100%` PASS)** | `0` fail, `0` error, `0` skip (gồm `325 @Test` + `4 @ParameterizedTest` = `22` case tham số hóa); tăng từ mốc trước V4 (`27` suite / `141` `@Test`) |
| **Testcontainers PostgreSQL 16** | `Postgres*IntegrationTest`, `PaymentCollectionConcurrencyTests` (`postgres:16-alpine`) | **16/16 ca PASS (`0` skip)** | Chạy thật Docker: Schema & Flyway `V1..V8` (`4` ca), Trigger V7 (`7` ca), Concurrency đặt ghế 10 luồng (`1` ca), Thu tiền đồng thời (`4` ca) |
| **Mutation Testing** | Bộ kiểm thử đột biến nghiệp vụ trọng yếu | **20/20 KILLED (`0` survived)** | Khóa hồi quy các nhánh điều kiện giữ chỗ, hủy vé, thu tiền, trùng lịch, phân quyền và JWT |
| **RTM 5 AC tự động** | `docs/REQUIREMENTS_TRACEABILITY.md` §4.3 | **5/5 AC có test tự động PASS** | `AC-14.1.2`, `AC-06.2.2`, `AC-10.1.3`, `AC-07.1.2`, `AC-06.1.2` |
| **Kiểm thử chéo 3 Frontend** | Vitest + Playwright E2E | **244 file / 1.470 case FE PASS (`100%`)** + **E2E `4/5` PASS, `1` skip có chú thích** | FE-User `82/448`, FE-Admin `101/590` (`9/9` màn hình), FE-Driver `61/432`; xem báo cáo từng repo FE |

---

## 2. Nhật ký Kiểm chứng theo Sprint & Đợt rà soát V4

| Mốc | Nội dung kiểm chứng | Bằng chứng thực thi | Kết quả |
|---|---|---|---|
| **Sprint 1** | Nền tảng, Flyway `V1..V3, V5`, Auth/JWT/RBAC, Area/Route/Trip | `AuthAndTripIntegrationTests` + `JwtServiceTest` + `NormalizationUtilsTest` + Swagger UI `/swagger-ui.html` | **PASS** |
| **Sprint 2** | Flyway `V4, V6, V7`, Booking Anti-Double-Booking, Vehicle, Driver, Dispatch, Driver App | `Sprint2BookingDriverDashboardTests` (gồm concurrency 2 luồng) + `FarePricingStrategyTest` + `BookingViewFilterRegistryTest` + `TripHistoryEventListenerTest` | **PASS** |
| **Sprint 3** | Flyway `V8`, Dashboard & Revenue 1-API, Company Admin Anti-Lockout, Incident Workflow, Deploy | `Sprint3AdminAndIncidentIntegrationTests` + `AuthRbacNegativeIntegrationTests` + `TripBookingEdgeIntegrationTests` + `DriverIncidentLifecycleIntegrationTests` + `14` `ServiceImplTest` + `GlobalExceptionHandlerTest` + Docker PG16 + `9/9` màn Admin FE | **PASS** |
| **Đợt V4 (21/12/2026)** | Bịt lỗ hổng hủy vé sau thu tiền, trùng lịch 3 bước, khóa đăng nhập sai `429`, thu tiền khớp giá vé, ẩn trường nội bộ, Testcontainers PG16, Mutation | `BookingCancelRulesIntegrationTests` (`13`), `BookingCancelEdgeIntegrationTests` (`11`), `BookingHoldConfirmIntegrationTests` (`11`), `TripCancelValidationIntegrationTests` (`10`), `AuthLoginThrottleIntegrationTests` (`9`), `TripAssignmentOverlapIntegrationTests` (`9`), `PublicTripResponseSecurityTest` (`8`), `RevenueCancelledCollectedTest` (`8`), `BookingPhoneValidationIntegrationTests` (`7`), `TripPublishIdempotencyTest` (`6`), `BookingExpiryPolicyIntegrationTests` (`5`), `TripDepartureRulesIntegrationTests` (`5`), `TripPublishConflictIntegrationTests` (`1`), `4` lớp PG16 (`16`), `LoginAttemptServiceTest` (`12`), `CreateBookingRequestValidatorTest` (`24`), `RequestCorrelationFilterTest` (`6`), `PricingStrategySelectionIntegrationTest` (`3`), `SecurityProfileConfigTest` (`8`), `AuthDemoSeedTest` (`4`) | **PASS (`347/347`)** |

---

## 3. Đối chiếu Regression Checklist theo Nhóm Lỗi (`BUG-001` – `BUG-025`)

| Nhóm Bug | Nội dung kiểm soát hồi quy | Lớp test khóa hồi quy | Trạng thái |
|---|---|---|---|
| **`BUG-001`..`BUG-006`** | Ép kiểu `null` JPQL trên PostgreSQL 16; múi giờ `OffsetDateTime` tạo chuyến; map `passengerCapacity`; loại vé `CANCELLED` khỏi `totalTicketsToday`; hiển thị sự cố trên Drawer; chuẩn hóa LF cho `mvnw` | `PostgresSchemaIntegrationTest`, `BookingServiceImplTest`, `TripBookingEdgeIntegrationTests`, `Sprint3AdminAndIncidentIntegrationTests`, `.github/workflows/backend.yml` | **FIXED & VERIFIED** |
| **`BUG-007`..`BUG-011`** | Validate khoảng trắng/số dương cho Tuyến & Xe; validate SĐT/Email ở `/me/profile`; validate chuỗi rỗng sự cố; chặn `from > to` ở lịch tài xế | `RouteServiceImplTest`, `VehicleServiceImplTest`, `ProfileServiceImplTest`, `CompanyIncidentServiceImplTest`, `DriverServiceImplTest` | **FIXED & VERIFIED** |
| **`BUG-012`..`BUG-016`** | Chặn khách tự hủy đơn đã thu tiền (`409`); chặn hủy khi chuyến `IN_PROGRESS`/`COMPLETED` hoặc khách `PICKED_UP`/`DROPPED_OFF`; lý do > 500 ký tự trả `400`; bảo toàn `collectedRevenue` và tách `cancelledCollectedRevenue`/`cancelledCollectedTickets` | `BookingCancelRulesIntegrationTests`, `BookingCancelEdgeIntegrationTests`, `BookingHoldConfirmIntegrationTests`, `RevenueCancelledCollectedTest`, `RevenueServiceImplTest` | **FIXED & VERIFIED** |
| **`BUG-017`..`BUG-018`** | API công khai `GET /trips` và `GET /trips/{id}` ẩn `driverWage`, `assignment`, `assignedBy`; API khách ẩn `cancelledBy`/`collectedBy`; `JwtService` fail-fast ngoài `dev`/`test` nếu thiếu `AUTH_JWT_SECRET` | `PublicTripResponseSecurityTest`, `JwtServiceTest`, `SecurityProfileConfigTest`, `AuthDemoSeedTest` | **FIXED & VERIFIED** |
| **`BUG-019`..`BUG-020`** | Chống trùng lịch xe/tài xế ở cả `PUT assignment`, `PATCH` chuyến nháp đã gán và `POST publish` (kể cả mở bán đồng thời 2 chuyến `DRAFT`) | `TripAssignmentOverlapIntegrationTests`, `TripPublishConflictIntegrationTests`, `TripPublishIdempotencyTest`, `TripServiceImplTest` | **FIXED & VERIFIED** |
| **`BUG-021`..`BUG-025`** | SĐT sai định dạng (`"---"`) trả `400` không báo nhầm trùng ghế; hủy chuyến thiếu body/rỗng trả `400`; chuẩn hóa lỗi `400/404/405/406/415` kèm `X-Request-Id`; `publish` lặp trả số ghế trống thực tế; chặn `confirm` sau xuất bến (`409`) | `CreateBookingRequestValidatorTest`, `BookingPhoneValidationIntegrationTests`, `TripCancelValidationIntegrationTests`, `GlobalExceptionHandlerTest`, `RequestCorrelationFilterTest`, `TripPublishIdempotencyTest`, `BookingHoldConfirmIntegrationTests`, `BookingExpiryPolicyIntegrationTests` | **FIXED & VERIFIED** |
| **Bổ sung V4 (`F-14`, `F-23`, `F-29`)** | Giới hạn đăng nhập sai 5 lần/15 phút (`429` + `Retry-After: 900`); chính sách giá gốc duy nhất `TripFarePricingStrategy`; thu tiền mặt khớp `tickets.fare_amount` + khóa `PESSIMISTIC_WRITE` | `LoginAttemptServiceTest`, `AuthLoginThrottleIntegrationTests`, `PricingStrategySelectionIntegrationTest`, `FarePricingStrategyTest`, `PaymentCollectionConcurrencyTests`, `DriverServiceImplTest` | **FIXED & VERIFIED** |

---

## 4. Regression Checklist (Chốt trước Phát hành)

- [x] **Build & Test:** `sh ./mvnw -q test` chạy sạch **54 file / 50 suite / 347 lượt thực thi** (`0` fail, `0` error, `0` skip), gồm **16/16 ca Testcontainers PostgreSQL 16** và **20/20 Mutation KILLED**.
- [x] **Database Migration:** `docker compose up --build` chạy Flyway `V1..V8` trên PostgreSQL 16 trống thành công, Hibernate `ddl-auto=validate` hợp lệ `100%` (`22` bảng 4NF, `5` triggers, partial unique index `uk_tickets_active_seat`).
- [x] **Security & RBAC:** `JwtService` yêu cầu `AUTH_JWT_SECRET` ≥ 32 bytes và fail-fast ngoài `dev`/`test`; `compose.yaml` bắt buộc `${AUTH_JWT_SECRET:?AUTH_JWT_SECRET is required}`; token sai chữ ký/hết hạn/đã logout bị chặn `401`; khác role hoặc khác `companyId` bị chặn `403`; `LoginAttemptService` khóa 15 phút (`429`) sau 5 lần đăng nhập sai; API công khai không lộ `driverWage`, API khách không lộ `cancelledBy`/`collectedBy`.
- [x] **Booking, Dispatch & Reconciliation Guards:** Chặn trùng lịch xe/tài xế ở `assign`, `PATCH`, `publish`; chặn xác nhận giữ chỗ quá hạn hoặc sau khi xe xuất bến (`409`); chặn hủy đơn khi chuyến đang chạy/đã hoàn thành hoặc khách tự hủy sau khi đã thu tiền (`409`); thu tiền bắt buộc khớp `tickets.fare_amount`; báo cáo doanh thu cộng mọi `ticket_collections` và tách `cancelledCollectedRevenue`/`cancelledCollectedTickets`.
- [x] **Concurrency (Anti-Double-Booking & Payment):** `10` luồng đặt đồng thời cùng `1` ghế trên PostgreSQL 16 chỉ đúng `1` luồng thành công (`PostgresConcurrencyIntegrationTest`); `2` luồng mở bán đồng thời `2` chuyến `DRAFT` trùng lịch chỉ `1` chuyến thành công (`TripPublishConflictIntegrationTests`); `2` luồng thu tiền đồng thời cùng `1` vé chỉ ghi `1` bản ghi (`PaymentCollectionConcurrencyTests`).
- [x] **Design Patterns & IoC:** Kiểm chứng đủ `5/5` mẫu (`Singleton`: `65` beans + `1 @RestControllerAdvice GlobalExceptionHandler`, `MVC`, `Repository`: `22` repo, `Strategy`: `TripFarePricingStrategy` + `7` `BookingViewFilterStrategy`, `Observer`: `TripStateChangedEvent` → `TripHistoryEventListener`).
- [x] **Admin Anti-Lockout & Incident Persistence:** Cấm tự khóa chính mình và cấm khóa `COMPANY_ADMIN` hoạt động cuối cùng (`409`); reset mật khẩu thu hồi toàn bộ `auth_sessions` cũ; vòng đời sự cố `OPEN → IN_PROGRESS → RESOLVED` lưu bền vững trong PostgreSQL 16.
- [x] **Cloud Deployment:** `Dockerfile` multi-stage build thành công trên Render, tự động bind cổng động `${PORT:8080}`, cold-start Render Free Tier `1–2,5 phút`.
