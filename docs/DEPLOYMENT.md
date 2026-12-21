# Hướng Dẫn Triển Khai (Deployment Guide) — ViVuViet Backend

Tài liệu hướng dẫn cài đặt, cấu hình biến môi trường, chạy bằng Docker Compose trên máy local và triển khai **ViVuViet Backend** lên **Render Cloud (Free Tier)** kèm kết nối 3 ứng dụng Frontend Next.js Static Export (`out/`) trên **Cloudflare Pages**.

> **Sơ đồ triển khai chi tiết:** Xem [docs/diagrams/deployment-diagram.md](diagrams/deployment-diagram.md).

---

## 1. Liên kết triển khai thực tế (Production URLs)

| Thành phần | URL triển khai thực tế | Nền tảng |
|---|---|---|
| **Backend API** | https://vivuviet-backend-abq6.onrender.com/ | Render Web Service (Docker, Free Tier) |
| **Backend Swagger UI** | https://vivuviet-backend-abq6.onrender.com/swagger-ui/index.html | **Mở trước 1–2,5 phút để đánh thức server** |
| **Frontend Hành khách (`user`)** | https://vivuviet-frontend-user.pages.dev/ | Cloudflare Pages (Next.js Static Export `out/`) |
| **Frontend Quản trị (`admin`)** | https://vivuviet-frontend-admin.pages.dev/ | Cloudflare Pages (Next.js Static Export `out/`) |
| **Frontend Tài xế (`driver`)** | https://vivuviet-frontend-driver.pages.dev/ | Cloudflare Pages (Next.js Static Export `out/`) |

> **Lưu ý Render Free Tier Cold-Start:**
> Backend triển khai trên **Render Free Tier** (server không bật 24/7, tự chuyển sang trạng thái ngủ khi không có request). Vui lòng mở trước **Swagger UI** (`https://vivuviet-backend-abq6.onrender.com/swagger-ui/index.html`) và đợi **1–2,5 phút** cho tới khi trang tải hoàn tất rồi mới sử dụng 3 cổng Frontend trên Cloudflare Pages để tránh lỗi timeout ở request đầu tiên.

---

## 2. Yêu cầu hệ thống

| Thành phần | Chạy bằng Docker (Khuyến nghị) | Chạy trực tiếp trên máy (Local Dev) |
|---|---|---|
| **Runtime** | Docker Engine 24+ & Docker Compose v2 | JDK 17 (Eclipse Temurin / OpenJDK 17) |
| **Build tool** | Tích hợp sẵn trong multi-stage `Dockerfile` | Maven Wrapper (`./mvnw` / `mvnw.cmd`) |
| **Database** | Tự khởi tạo `postgres:16-alpine` trong `compose.yaml` | PostgreSQL 16 (`localhost:5433` hoặc cấu hình `DB_URL`) |
| **Cổng mặc định** | Backend `8080`, PostgreSQL `5433` | Backend `${PORT:8080}`, PostgreSQL `5433` |

---

## 3. Bảng Biến Môi Trường (`Environment Variables`)

Backend đọc cấu hình từ biến môi trường hệ thống hoặc file `.env` tại thư mục gốc (`spring.config.import=optional:file:./.env[.properties]` trong `src/main/resources/application.properties`).

| Biến môi trường | Mặc định | Bắt buộc trên Production | Mô tả |
|---|---|---|---|
| `PORT` | `8080` | Tự động (Render cấp `10000`) | Cổng HTTP của Spring Boot (`server.port=${PORT:8080}`). |
| `SPRING_PROFILES_ACTIVE` | *(rỗng)* | Để trống trên Render; `docker` khi chạy Compose | Profile `docker` (`application-docker.properties`) trỏ JDBC sang service `postgres:5432`. |
| `DB_URL` | `jdbc:postgresql://localhost:5433/vivuviet` | **Có** | Chuỗi kết nối JDBC tới PostgreSQL 16 (`jdbc:postgresql://<host>:5432/<db>`). |
| `DB_NAME` | `vivuviet` | Chỉ dùng cho Docker Compose | Tên database cho container `postgres` và profile `docker`. |
| `DB_USERNAME` | `postgres` | **Có** | Tên đăng nhập PostgreSQL. |
| `DB_PASSWORD` | `postgres` | **Có** | Mật khẩu PostgreSQL. |
| `AUTH_JWT_SECRET` | *(rỗng)* | **Có** | Chuỗi bí mật ký JWT HS256 (**bắt buộc ≥ 32 bytes**). Ngoài profile `dev`/`test`, nếu để trống hoặc dùng chuỗi mẫu công khai, ứng dụng **dừng ngay khi khởi động** (`IllegalStateException` — không ký JWT bằng khóa công khai). Chỉ khi chạy với profile `dev`/`test`, ứng dụng mới tự sinh khóa ngẫu nhiên 256-bit (`SecureRandom`) trong RAM kèm cảnh báo WARN. Tạo secret mạnh: `openssl rand -base64 48`. |
| `AUTH_ACCESS_TOKEN_SECONDS` | `3600` | Không | Thời hạn Access Token tính theo giây (mặc định 1 giờ). |
| `AUTH_REFRESH_TOKEN_DAYS` | `14` | Không | Thời hạn Refresh Token tính theo ngày (mặc định 14 ngày). |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:3001,http://localhost:3002` | **Có** | Danh sách origin Frontend được phép gọi API, phân tách bằng dấu phẩy (Local + Cloudflare Pages `.pages.dev`, **không có dấu `/` cuối URL và không bọc dấu ngoặc kép**). |
| `APP_SEED_DEMO_DATA` | `true` | Không (có thể đặt `false` nếu không muốn dữ liệu demo) | Bật/tắt `DemoDataSeeder` tự tạo dữ liệu nhà xe & 5 tài khoản demo khi DB trống. **Mặc định bật ở mọi môi trường** (như `origin/main`) — thiết kế phục vụ demo, không phải bug. Seeder bị loại ở profile `test` và khi đặt tường minh `false`. |

---

## 4. Triển khai Local bằng Docker Compose (Khuyến nghị)

### 4.1. Khởi chạy toàn bộ Backend + PostgreSQL 16

Tại thư mục gốc của repo `ViVuViet-backend`:

```bash
docker compose up --build -d
```

Cấu trúc `compose.yaml` và `Dockerfile` sẽ tự động thực hiện:
1. Khởi động container **`postgres:16-alpine`** (mapping cổng host `5433 → 5432`, lưu dữ liệu bền vững vào volume `vivuviet_pgdata`, kiểm tra sẵn sàng bằng `pg_isready`).
2. Build multi-stage **`Dockerfile`**:
   - Stage 1 (`eclipse-temurin:17-jdk`): tải dependencies (`./mvnw dependency:go-offline -B`) và đóng gói production JAR (`./mvnw package -DskipTests -B`).
   - Stage 2 (`eclipse-temurin:17-jre`): chạy nhẹ chỉ với JRE 17 (`java -jar /app/app.jar`).
3. Khởi chạy Spring Boot với `SPRING_PROFILES_ACTIVE=docker`:
   - **Flyway** tự động chạy toàn bộ 8 migration **`V1..V8`** tạo 22 bảng chuẩn 4NF, 5 PostgreSQL Triggers và Partial Unique Index chống đặt trùng ghế.
   - **Hibernate** kiểm chứng schema bằng `spring.jpa.hibernate.ddl-auto=validate`.
   - **`DemoDataSeeder`** khởi tạo dữ liệu mẫu khi `APP_SEED_DEMO_DATA=true` — mặc định `true` trong `compose.yaml`/`application.properties` ở mọi môi trường (chỉ tắt khi đặt tường minh `APP_SEED_DEMO_DATA=false`).

### 4.2. Các lệnh vận hành Docker thường dùng

```bash
# Xem log khởi động Backend & trạng thái Flyway migration
docker compose logs -f backend

# Dừng các container (giữ nguyên dữ liệu PostgreSQL)
docker compose down

# Xóa toàn bộ container + volume DB để reset sạch từ đầu
docker compose down -v
```

---

## 5. Chạy Local Development (không đóng gói container Backend)

Dùng khi cần debug trực tiếp trên IDE (IntelliJ IDEA / VS Code):

1. Khởi động riêng PostgreSQL 16 từ Docker Compose:
   ```bash
   docker compose up -d postgres
   ```
2. (Tùy chọn) Tạo file `.env` tại thư mục gốc để ghi đè biến môi trường mặc định:
   ```properties
   DB_URL=jdbc:postgresql://localhost:5433/vivuviet
   DB_USERNAME=postgres
   DB_PASSWORD=postgres
   APP_CORS_ALLOWED_ORIGINS=http://localhost:3000,http://localhost:3001,http://localhost:3002
   APP_SEED_DEMO_DATA=true
   ```
   > **Lưu ý (BUG-03):** Ngoài profile `dev`/`test`, backend yêu cầu `AUTH_JWT_SECRET` ≥ 32 bytes (tạo bằng `openssl rand -base64 48`) và sẽ dừng ngay khi khởi động nếu thiếu — hành vi fail-fast này là chủ ý bảo mật, không phải lỗi. Dữ liệu demo (`APP_SEED_DEMO_DATA`) mặc định **bật** ở mọi môi trường (thiết kế phục vụ demo); đặt `APP_SEED_DEMO_DATA=false` nếu muốn tắt.
3. Chạy ứng dụng Spring Boot:
   ```bash
   ./mvnw spring-boot:run
   ```
   *(Trên Windows PowerShell: `.\mvnw.cmd spring-boot:run`)*

---

## 6. Triển khai Production lên Render Web Service & Cloudflare Pages

### Bước 1: Tạo Render Managed PostgreSQL
1. Truy cập Render Dashboard → **New +** → **PostgreSQL**.
2. Chọn phiên bản **PostgreSQL 16**, đặt tên database (ví dụ `vivuviet_db`).
3. Ghi lại thông tin kết nối nội bộ (`Internal Hostname`, `Port 5432`, `Database`, `Username`, `Password`).

### Bước 2: Tạo Render Web Service từ GitHub
1. Chọn **New +** → **Web Service** → kết nối repository `ViVuViet/ViVuViet-backend` (nhánh `main`).
2. Cấu hình build:
   - **Environment / Language:** `Docker`
   - **Dockerfile Path:** `./Dockerfile`
   - **Branch:** `main`
   - **Health Check Path:** `/health`
3. Thêm các biến môi trường trong tab **Environment** của Web Service (giá trị bí mật thay bằng placeholder để bảo mật trên Git):

   | Key | Giá trị mẫu (khớp cấu hình Render thực tế) |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://<render-internal-host>:5432/vivuviet_db` |
   | `DB_USERNAME` | `<render-db-username>` *(ví dụ `vivuviet_db_user`)* |
   | `DB_PASSWORD` | `<render-db-password>` |
   | `AUTH_JWT_SECRET` | `<strong-random-jwt-secret-at-least-32-chars>` *(tạo bằng `openssl rand -base64 48`, bắt buộc — thiếu secret ứng dụng không khởi động)* |
   | `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:3001,http://localhost:3002,https://nmcnpm.pages.dev,https://vivuviet-frontend-admin.pages.dev,https://vivuviet-frontend-driver.pages.dev,https://vivuviet-frontend-user.pages.dev` |
   | `APP_SEED_DEMO_DATA` | `true` *(mặc định bật ở mọi môi trường cho môi trường demo/bảo vệ; đặt `false` nếu không muốn seed)* |

   > **Lưu ý quan trọng:**
   > - **Không** đặt `SPRING_PROFILES_ACTIVE=docker` trên Render (profile `docker` trỏ cứng về hostname `postgres:5432` của Docker Compose).
   > - Render tự cấp biến `PORT` (thường là `10000`); Spring Boot sẽ tự lắng nghe theo `server.port=${PORT:8080}`.
   > - Đổi định dạng Internal URL của Render từ `postgresql://...` sang chuẩn JDBC **`jdbc:postgresql://<host>:5432/<db>`**.
   > - Không thêm dấu `/` cuối URL và không bọc dấu `"` trong `APP_CORS_ALLOWED_ORIGINS` trên Render UI (`SecurityConfig` chỉ gọi `.trim()`, so khớp chính xác với header `Origin` của trình duyệt).

### Bước 3: Triển khai & kết nối 3 ứng dụng Frontend (Cloudflare Pages)
Cả 3 repo Frontend (Next.js 16) được build tĩnh (`next build` → thư mục `out/`) và auto-deploy trên **Cloudflare Pages** với biến môi trường:
```text
NEXT_PUBLIC_API_BASE_URL=https://vivuviet-backend-abq6.onrender.com
```

| Ứng dụng | Repo | Cổng Local | URL Production (Cloudflare Pages) |
|---|---|---|---|
| **Cổng Khách hàng** | `ViVuViet-frontend-user` | `http://localhost:3000` | https://vivuviet-frontend-user.pages.dev/ |
| **Cổng Quản trị Nhà xe** | `ViVuViet-frontend-admin` | `http://localhost:3001` | https://vivuviet-frontend-admin.pages.dev/ |
| **Ứng dụng Tài xế** | `ViVuViet-frontend-driver` | `http://localhost:3002` | https://vivuviet-frontend-driver.pages.dev/ |

---

## 7. Kiểm chứng sau triển khai (Smoke Test & Tài khoản Demo)

### 7.1. Endpoint kiểm tra nhanh
- **Health Check:** `GET /health` → trả HTTP `200 OK`
- **Swagger UI:** `GET /swagger-ui/index.html` (hoặc `/swagger-ui.html`) → hiển thị đầy đủ 72 REST endpoints trên 17 Controller
- **Public Areas API:** `GET /areas` → trả danh sách khu vực với `{ "code": 0, ... }`

### 7.2. Tài khoản Demo (`DemoDataSeeder`, mật khẩu chung: `Password123!`)

| Vai trò | Email | Số điện thoại | Phạm vi kiểm thử |
|---|---|---|---|
| **Admin Nhà xe** | `admin@vivuviet.vn` | `0901000001` | Cổng Quản trị (`ViVuViet-frontend-admin`) — `ViVuViet Express` |
| **Tài xế 1** | `driver1@vivuviet.vn` | `0902000001` | Ứng dụng Tài xế (`ViVuViet-frontend-driver`) — Mã `TX-001`, hạng D2 |
| **Tài xế 2** | `driver2@vivuviet.vn` | `0902000002` | Ứng dụng Tài xế (`ViVuViet-frontend-driver`) — Mã `TX-002`, hạng E |
| **Khách hàng 1** | `customer1@vivuviet.vn` | `0903000001` | Cổng Khách hàng (`ViVuViet-frontend-user`) — có vé trên chuyến đang chạy |
| **Khách hàng 2** | `customer2@vivuviet.vn` | `0903000002` | Cổng Khách hàng (`ViVuViet-frontend-user`) — có vé trên chuyến đã hoàn thành |

### 7.3. Điều tra lỗi 5xx theo `X-Request-Id` (BUG-07)

Mọi request được gắn correlation id bởi `RequestCorrelationFilter`:
- Filter trả header **`X-Request-Id`** trong mọi response (ưu tiên id client gửi, tối đa 64 ký tự, nếu không tự sinh UUID).
- Khi có lỗi hệ thống (HTTP 500), `GlobalExceptionHandler` ghi log `ERROR` dạng:
  `Unhandled error requestId=<X-Request-Id> method=<HTTP method> path=<URI> type=<Exception class> msg=<message đã lọc>`
- Log **không** chứa body request, token/Authorization, mật khẩu hoặc SĐT (các cặp `password=`, `token=`, `authorization=`, `phone=`… được che thành `***`).
- Quy trình: lấy `X-Request-Id` từ response lỗi (hoặc từ log client) → tra trong log Render/`docker compose logs backend` theo đúng chuỗi id đó.
- Lỗi 4xx chỉ ghi log mức `debug`/`warn`, không ghi stack ở mức `ERROR`.

---

## 8. CI/CD Pipeline (GitHub Actions)

Workflow [.github/workflows/backend.yml](../.github/workflows/backend.yml) tự động chạy trên `ubuntu-latest` (Temurin JDK 17) mỗi khi `push` vào `main`, `feat/**`, `fix/**`, `test/**`, `docs/**` hoặc mở Pull Request vào `main`:
1. Chạy toàn bộ bộ kiểm thử tự động Unit & Integration Tests (`sh ./mvnw -q test` / `./mvnw test -B` — 54 file / 50 suite / 347 lượt thực thi, gồm 16 ca Testcontainers PostgreSQL 16).
2. Biên dịch & đóng gói production JAR (`./mvnw package -DskipTests -B`) để đảm bảo nhánh `main` luôn sạch build trước khi Render tự động deploy.

---

## 9. Xử lý sự cố thường gặp (Troubleshooting)

| Triệu chứng | Nguyên nhân phổ biến | Cách khắc phục |
|---|---|---|
| Timeout ở request đầu tiên khi mở Frontend live | Render Free Tier đang ở trạng thái ngủ (cold-start) | Mở trước `https://vivuviet-backend-abq6.onrender.com/swagger-ui/index.html` và đợi 1–2,5 phút cho server khởi động xong. |
| Lỗi `Connection refused` tới PostgreSQL khi chạy local | Container `postgres` chưa chạy hoặc sai cổng (`5432` vs `5433`) | Chạy `docker compose up -d postgres` và kiểm tra `DB_URL=jdbc:postgresql://localhost:5433/vivuviet`. |
| Lỗi `Flyway` / `Schema-validation: missing table` | DB cũ có schema lệch với migration `V1..V8` | Với local: chạy `docker compose down -v && docker compose up --build -d`. |
| Frontend bị chặn `CORS error` khi gọi Backend trên Render | Domain FE chưa có trong `APP_CORS_ALLOWED_ORIGINS` hoặc còn dấu `/` cuối / dấu `"` | Cập nhật `APP_CORS_ALLOWED_ORIGINS` đúng chuẩn (không có `/` cuối URL, không bọc `"`) và redeploy Backend. |
| Lỗi `WeakKeyException` khi khởi động JWT | `AUTH_JWT_SECRET` ngắn hơn 32 bytes | Đặt chuỗi bí mật tối thiểu 32 ký tự UTF-8. |
| Lỗi `IllegalStateException: AUTH_JWT_SECRET must be set` khi khởi động | Chạy ngoài profile `dev`/`test` nhưng thiếu/quên đổi secret | Đặt `AUTH_JWT_SECRET` ≥ 32 bytes (ví dụ `openssl rand -base64 48`); local dev có thể đặt `SPRING_PROFILES_ACTIVE=dev`. |
| DB trống sau khi triển khai, không có tài khoản demo | `APP_SEED_DEMO_DATA` bị đặt tường minh `false` trong `.env`/Render Environment hoặc seeder đã chạy trước đó (bỏ qua khi đã có dữ liệu) | `APP_SEED_DEMO_DATA` mặc định bật (`true`) ở mọi môi trường — bỏ đặt `false` và khởi động lại; kiểm tra log `Seeding ViVuViet demo data...` / `already seeded`. |
