# ViVuViet Backend (4NF + Flyway + Spring Boot 4)

Backend hệ thống đặt vé & điều hành xe khách **ViVuViet**, phục vụ đồng thời 3 Frontend:
- **Khách hàng (`ViVuViet-frontend-user`)**
- **Quản trị Nhà xe (`ViVuViet-frontend-admin`)**
- **Ứng dụng Tài xế (`ViVuViet-frontend-driver`)**

## 1. Kiến trúc & Điểm nổi bật

- **Cơ sở dữ liệu chuẩn 4NF (22 bảng):** Quản lý hoàn toàn qua **8 file Flyway Migration (`V1..V8`)** + `spring.jpa.hibernate.ddl-auto=validate`, Partial Unique Index chống đặt trùng ghế (`uk_tickets_active_seat`), và 5 PostgreSQL Trigger bảo toàn toàn vẹn nghiệp vụ (bao gồm ràng buộc **1 tài xế – 1 nhà xe duy nhất**).
- **5 Design Patterns chuẩn chỉnh:**
  1. **Singleton:** Spring IoC stateless beans (`JwtService`, Services, Repositories).
  2. **MVC Architecture:** Tách lớp rõ ràng `Controller → Service → Repository → Entity`.
  3. **Repository Pattern:** 22 Spring Data JPA Repositories + `JpaSpecificationExecutor`.
  4. **Strategy Pattern:** `FarePricingStrategy` (`TripFarePricingStrategy` — giá vé = `trips.fare_amount`, chiến lược duy nhất) và `BookingViewFilterStrategy` (7 chiến lược lọc 7 tab `BookingViewStatus`).
  5. **Observer Pattern:** `ApplicationEventPublisher` + `TripStateChangedEvent` + `TripHistoryEventListener` tự động ghi nhật ký `trip_history_events`.
- **Tối ưu API (1–2 API / màn hình):** Mọi request/response chuẩn hóa theo `{ "wsRequest": ... }` và `{ "code": 0, "message": "...", "wsResponse": ... }`.

---

## 2. Chạy nhanh với Docker (Khuyến nghị)

```bash
docker compose up --build -d
```

- **Backend API:** `http://localhost:8080`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Health Check:** `http://localhost:8080/health`
- **PostgreSQL 16:** `localhost:5433` (DB: `vivuviet`, User/Pass: `postgres` / `postgres`)

> **Yêu cầu bảo mật:** `compose.yaml` bắt buộc biến `AUTH_JWT_SECRET` (≥ 32 bytes — tạo bằng `openssl rand -base64 48`, khai báo trong file `.env`). Thiếu biến này, container backend không khởi động. Dữ liệu demo mặc định **bật** ở mọi môi trường (`APP_SEED_DEMO_DATA=true`, như `origin/main` — thiết kế phục vụ demo, không phải bug); đặt `false` trong `.env` nếu muốn tắt.

> Xem hướng dẫn đầy đủ về biến môi trường (`env vars`), chạy local và triển khai lên **Render Web Service & Cloudflare Pages** tại [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

---

## 3. Tài khoản Demo (`DemoDataSeeder`)

> Dữ liệu demo **mặc định bật** ở mọi môi trường: `app.seed.demo-data=${APP_SEED_DEMO_DATA:true}` trong `application.properties` và `compose.yaml` (như `origin/main` — thiết kế phục vụ demo, không phải bug). `DemoDataSeeder` bị loại ở profile `test`; tắt bằng cách đặt `APP_SEED_DEMO_DATA=false` trong `.env`.

Mật khẩu mặc định cho tất cả tài khoản demo: **`Password123!`**

| Vai trò | Email | Số điện thoại | Ghi chú |
|---|---|---|---|
| **Admin Nhà xe** | `admin@vivuviet.vn` | `0901000001` | Quản trị `ViVuViet Express` |
| **Tài xế 1** | `driver1@vivuviet.vn` | `0902000001` | Mã NV `TX-001`, hạng D2 |
| **Tài xế 2** | `driver2@vivuviet.vn` | `0902000002` | Mã NV `TX-002`, hạng E |
| **Khách hàng 1** | `customer1@vivuviet.vn` | `0903000001` | Có vé mẫu trên chuyến đang chạy |
| **Khách hàng 2** | `customer2@vivuviet.vn` | `0903000002` | Có vé mẫu trên chuyến đã hoàn thành |

---

## 4. Chạy bộ kiểm thử tự động

```bash
./mvnw test
```

Bao gồm:
- `ViVuVietApplicationTests`: Smoke test khởi động Spring Context.
- `AuthAndTripIntegrationTests`: Luồng Sprint 1 (Register, Login 1-API, Refresh Rotation, Logout Blacklist, Route, Trip, Assign, Publish, Public Search, Observer History).
- `Sprint2BookingDriverDashboardTests`: Luồng Sprint 2 (Vehicle + Auto Inspection Document, In-place SeatLayout, Driver Admin + 403 License Guard, **2-Thread Concurrency Double-Booking Test**, Strategy Pattern 7-tab `statusCounts`, Driver App `ViVuViet-frontend-driver` + Idempotent/Conflict `collect-payment` + `PASSENGER_NO_SHOW`, Dashboard Overview 1-API, Revenue & Reconciliation Overview 1-API).
- `Sprint3AdminAndIncidentIntegrationTests`: Luồng Sprint 3 (Dashboard `accountStats`, CRUD Admin + Anti-Lockout + bảo vệ Admin cuối, xử lý sự cố `V8` theo vòng đời `OPEN → IN_PROGRESS → RESOLVED`).

---

## 5. Tài liệu kỹ thuật trong Repo

- [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) — Hướng dẫn triển khai đầy đủ (Docker Compose, Env Vars, Render Free Tier & 3 Frontend Cloudflare Pages)
- [API_CONTRACT_OPTIMIZED.md](API_CONTRACT_OPTIMIZED.md) — Đặc tả API tối ưu cho 3 Frontend
- [CODING_CONVENTIONS.md](CODING_CONVENTIONS.md) — Quy tắc code & Convention Backend
- [BACKEND_FEATURES_AND_BUSINESS_RULES.md](BACKEND_FEATURES_AND_BUSINESS_RULES.md) — Tổng hợp tính năng & Business Rules
- [docs/REQUIREMENTS_TRACEABILITY.md](docs/REQUIREMENTS_TRACEABILITY.md) — Đặc tả phân cấp theo ID (`FN → UC → US → AC / BR → TC`), Happy Path / Edge Cases & Ma trận Truy xuất 2 chiều (RTM)
- [tests/cases/functional-and-e2e.md](tests/cases/functional-and-e2e.md) — Đặc tả ca kiểm thử Unit & E2E (kèm truy xuất ngược `TC → AC → US → BR`)
- [docs/features/README.md](docs/features/README.md) — Danh mục đặc tả 3 Sprint (tách chuẩn `docs/setup-architecture/`, `docs/database/`, `docs/features/`, `docs/integration/`)
- [docs/diagrams/deployment-diagram.md](docs/diagrams/deployment-diagram.md) — Sơ đồ triển khai hạ tầng Production (Render + Cloudflare Pages) & Local Docker

---

## 6. Triển khai thực tế (Production Deployment — Render + Cloudflare Pages)

Hệ thống **ViVuViet** được triển khai live theo kiến trúc **Backend trên Render (Free Tier)** và **3 cổng Frontend Next.js Static Export (`out/`) trên Cloudflare Pages**:

| Thành phần | URL triển khai thực tế | Nền tảng |
|---|---|---|
| **Backend API** | https://vivuviet-backend-abq6.onrender.com/ | Render Web Service (Free Tier) |
| **Backend Swagger UI** | https://vivuviet-backend-abq6.onrender.com/swagger-ui/index.html | Render Free Tier (**mở trước để đánh thức server**) |
| **Frontend Hành khách (`user`)** | https://vivuviet-frontend-user.pages.dev/ | Cloudflare Pages |
| **Frontend Quản trị (`admin`)** | https://vivuviet-frontend-admin.pages.dev/ | Cloudflare Pages |
| **Frontend Tài xế (`driver`)** | https://vivuviet-frontend-driver.pages.dev/ | Cloudflare Pages |

> **Lưu ý cho giảng viên / người dùng thử nghiệm (Render Free Tier Cold-Start):**
> Backend triển khai trên **Render Free Tier** (server không bật 24/7, tự ngủ khi không có request). Vui lòng mở trước trang **Swagger UI** (`https://vivuviet-backend-abq6.onrender.com/swagger-ui/index.html`) và **đợi server khởi động xong (khoảng 30–60 giây cho đến khi Swagger UI tải hoàn tất)** rồi mới truy cập vào 3 cổng Frontend trên Cloudflare Pages (`user`, `admin`, `driver`) để sử dụng ổn định.

### Tài khoản Demo nhanh (mật khẩu chung: `Password123!`)

- **Admin Nhà xe (`COMPANY_ADMIN`):** `admin@vivuviet.vn`
- **Tài xế (`DRIVER`):** `driver1@vivuviet.vn` / `driver2@vivuviet.vn`
- **Khách hàng (`CUSTOMER`):** `customer1@vivuviet.vn` / `customer2@vivuviet.vn`
