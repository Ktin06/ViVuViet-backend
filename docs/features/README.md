# Danh Mục Đặc Tả Backend Theo 3 Sprint (ViVuViet)

Hệ thống tài liệu được tách chuẩn theo đúng nhóm chức năng và đánh số liên tục `Feature 01` → `Feature 07` (giữ nguyên mã WBS `1.1..3.3`):
- **`docs/setup-architecture/`** — Thiết lập hạ tầng & khung kiến trúc (`1.1`)
- **`docs/database/`** — Thiết kế CSDL 4NF & Flyway migrations (`1.2`)
- **`docs/features/`** — 7 **Functional Features (`F1`–`F7`)** gắn với `UC-01..UC-18`, có đủ `User Flow` (Happy Path & Edge Cases) & `Acceptance Criteria`
- **`docs/integration/`** — Tích hợp, kiểm thử toàn trình & bàn giao Sprint (`1.5`, `3.3`)

## Tài liệu nền tảng dùng chung
- **Đặc tả yêu cầu theo ID & Ma trận Truy xuất 2 chiều (`FN → UC → US → AC / BR → TC`):** [docs/REQUIREMENTS_TRACEABILITY.md](../REQUIREMENTS_TRACEABILITY.md)
- **Thiết kế Database chuẩn 4NF (22 bảng + 8 Flyway SQL + 5 Trigger):** [docs/DATABASE.md](../DATABASE.md)
- **Đặc tả API tối ưu (1–2 API / màn hình cho cả 3 Frontend):** [API_CONTRACT_OPTIMIZED.md](../../API_CONTRACT_OPTIMIZED.md)
- **Quy tắc code & Convention Backend:** [CODING_CONVENTIONS.md](../../CODING_CONVENTIONS.md)

---

## Sprint 1: Nền tảng & Quản lý danh mục (38 SP)

| Mã | Thư mục / Phân loại | Tài liệu chi tiết | Trọng tâm |
|---|---|---|---|
| **1.1** | `setup-architecture` | [setup-architecture.md](../setup-architecture/setup-architecture.md) | Khởi tạo Spring Boot 4 / Java 17 / Docker / Envelope / `GlobalExceptionHandler` |
| **1.2** | `database` | [database-4nf-migrations.md](../database/database-4nf-migrations.md) | 22 bảng chuẩn 4NF + 7 file Flyway Migration (`V1..V7`) + 5 Trigger |
| **Feature 01** (`1.3`) | `features` (`UC-01..03`) | [feature-01-auth-rbac-profile.md](sprint-1/feature-01-auth-rbac-profile.md) | Đăng ký, Đăng nhập 1 API, JWT + Refresh Rotation, Blacklist, Multi-Tenant RBAC, Profile |
| **Feature 02** (`1.4`) | `features` (`UC-04, 05, 12`) | [feature-02-areas-routes-trips.md](sprint-1/feature-02-areas-routes-trips.md) | Khu vực, Tuyến đường, Chuyến xe (1 API kèm `assignment + seatSummary`), Tìm kiếm công khai, **Observer Pattern** |
| **1.5** | `integration` | [sprint1-integration-demo.md](../integration/sprint1-integration-demo.md) | `DemoDataSeeder`, Integration Test & Demo Sprint 1 |

---

## Sprint 2: Nghiệp vụ Đặt vé & Điều hành (40 SP)

| Mã | Thư mục / Phân loại | Tài liệu chi tiết | Trọng tâm |
|---|---|---|---|
| **Feature 03** (`2.1`) | `features` (`UC-06, 07, 15`) | [feature-03-booking-seats-customers.md](sprint-2/feature-03-booking-seats-customers.md) | Giữ ghế 5 phút chống Double-Booking, Xác nhận/Hủy đơn, Quản lý Đơn đặt 1 API (7 tab — **Strategy Pattern**), Khách hàng |
| **Feature 04** (`2.2`) | `features` (`UC-08..11, 13, 14`) | [feature-04-vehicles-drivers-dispatch.md](sprint-2/feature-04-vehicles-drivers-dispatch.md) | Xe + Sơ đồ ghế + 4 Giấy tờ, Tài xế (1 tài xế – 1 nhà xe), Phân công 4NF, Điều hành App Tài xế (`ViVuViet-frontend-driver`) |
| **Feature 05** (`2.3`) | `features` (`UC-17`) | [feature-05-dashboard-revenue-integration.md](sprint-2/feature-05-dashboard-revenue-integration.md) | Dashboard Overview (1 API), Doanh thu & Đối soát thực thu (1 API), Test toàn trình & Demo Sprint 2 |

---

## Sprint 3: Tính năng nâng cao & Quản trị (40 SP)

| Mã | Thư mục / Phân loại | Tài liệu chi tiết | Trọng tâm |
|---|---|---|---|
| **Feature 06** (`3.1`) | `features` (`UC-17, 18`) | [feature-06-admin-dashboard-statistics-accounts.md](sprint-3/feature-06-admin-dashboard-statistics-accounts.md) | Mở rộng Dashboard Overview (`accountStats`), Báo cáo Doanh thu & Chuyến xe, CRUD + Khóa/Mở khóa + Reset MK Tài khoản Admin (chống tự khóa & bảo vệ Admin cuối) |
| **Feature 07** (`3.2`) | `features` (`UC-16`) | [feature-07-incident-management.md](sprint-3/feature-07-incident-management.md) | Flyway `V8` mở rộng `trip_incidents`, nhúng `activeIncident` vào `TripResponse`, API Admin nhận xử lý (`OPEN → IN_PROGRESS`) & đóng sự cố (`RESOLVED`), bỏ `overrides` tạm & `NGUOI_XU_LY_OPTIONS` cứng |
| **3.3** | `integration` | [sprint3-integration-release.md](../integration/sprint3-integration-release.md) | Kiểm thử E2E liên thông cả 3 Frontend (`ViVuViet-frontend-admin`, `ViVuViet-frontend-user`, `ViVuViet-frontend-driver`), Test Suite Sprint 3 & đóng gói Final Increment |
