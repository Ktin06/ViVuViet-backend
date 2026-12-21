# Deployment Diagram (Sơ đồ triển khai)

## DD-01: Môi trường Production Cloud (Render + Cloudflare Pages / Next.js)

```mermaid
flowchart TD
    subgraph UserDevices["Thiết bị người dùng"]
        Browser["Trình duyệt Web<br/>(Admin / Customer / Driver / Reviewer)"]
    end

    subgraph CloudflarePages["Frontend Hosting — Cloudflare Pages (Static Export)"]
        AdminApp["ViVuViet-frontend-admin<br/>vivuviet-frontend-admin.pages.dev<br/>NEXT_PUBLIC_API_BASE_URL"]
        CustomerApp["ViVuViet-frontend-user<br/>vivuviet-frontend-user.pages.dev<br/>NEXT_PUBLIC_API_BASE_URL"]
        DriverApp["ViVuViet-frontend-driver<br/>vivuviet-frontend-driver.pages.dev<br/>NEXT_PUBLIC_API_BASE_URL"]
    end

    subgraph RenderCloud["Render Cloud Platform (Free Tier)"]
        subgraph WebService["Render Web Service — Docker Runtime"]
            SpringApp["vivuviet-backend-abq6.onrender.com<br/>Spring Boot 4.1.2 (JDK 17)<br/>Port: ${PORT:8080} (Render: 10000)<br/>Swagger UI: /swagger-ui/index.html"]
        end
        subgraph ManagedDB["Render Managed PostgreSQL"]
            PG[("vivuviet-db<br/>PostgreSQL 16<br/>Port: 5432 (Internal Network)")]
        end
    end

    Browser -->|HTTPS 443| AdminApp
    Browser -->|HTTPS 443| CustomerApp
    Browser -->|HTTPS 443| DriverApp
    Browser -.->|"Mở trước 1–2,5 phút (wake-up Free Tier)"| SpringApp
    AdminApp -->|HTTPS REST + JWT| SpringApp
    CustomerApp -->|HTTPS REST + JWT| SpringApp
    DriverApp -->|HTTPS REST + JWT| SpringApp
    SpringApp -->|JDBC Internal Network| PG
```

---

## DD-02: Môi trường Local Development & CI/CD Pipeline

```mermaid
flowchart LR
    Dev["Developer Machine"] -->|git push / PR| GitHub["GitHub Repository"]
    GitHub -->|Trigger BE CI| GHA["GitHub Actions CI<br/>(.github/workflows/backend.yml)<br/>JDK 17 + mvnw test"]
    GitHub -->|Auto-deploy main| RenderBuild["Render Docker Multi-Stage Build<br/>Stage 1: eclipse-temurin:17-jdk (mvnw package)<br/>Stage 2: eclipse-temurin:17-jre (app.jar)"]
    GitHub -->|Auto-deploy 3 FE repos| CFBuild["Cloudflare Pages Build<br/>Next.js Static Export (next build -> out/)"]

    subgraph LocalDocker["Local Docker Compose (compose.yaml)"]
        LocalBE["backend container<br/>localhost:8080"]
        LocalPG[("postgres:16-alpine<br/>localhost:5433 -> 5432")]
        LocalBE -->|jdbc:postgresql://postgres:5432/vivuviet| LocalPG
    end
```

---

## Bảng cấu hình hạ tầng & Biến môi trường

| Thành phần | Công nghệ / Cổng | Biến môi trường / Ghi chú triển khai |
|---|---|---|
| **Frontend Hosting (3 apps)** | Cloudflare Pages / Next.js Static Export (`next build` -> `out/`) | `NEXT_PUBLIC_API_BASE_URL=https://vivuviet-backend-abq6.onrender.com` |
| **Backend Web Service** | Render Web Service (Free Tier) — Spring Boot 4 / Java 17 / Tomcat (`${PORT:8080}`) | `PORT`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `AUTH_JWT_SECRET`, `APP_SEED_DEMO_DATA`, `APP_CORS_ALLOWED_ORIGINS` |
| **Database** | PostgreSQL 16 (`5432`, Local Docker `5433`) | Tự động migrate `V1..V8` bằng Flyway khi khởi động, Hibernate `ddl-auto=validate` |
| **CI/CD** | GitHub Actions (`ubuntu-latest`, JDK 17) & Cloudflare Pages Auto-deploy | Tự động chạy toàn bộ Unit Test + Integration Test trên mỗi push/PR vào `main`; 3 FE tự build static export lên Cloudflare Pages |

---

## Liên kết triển khai thực tế (Production URLs) & Hướng dẫn trải nghiệm

| Thành phần | URL triển khai thực tế | Ghi chú |
|---|---|---|
| **Backend API** | https://vivuviet-backend-abq6.onrender.com/ | Render Free Tier (Docker Web Service) |
| **Backend Swagger UI** | https://vivuviet-backend-abq6.onrender.com/swagger-ui/index.html | **Mở trước để đánh thức server** |
| **Frontend Hành khách (`user`)** | https://vivuviet-frontend-user.pages.dev/ | Cloudflare Pages (Static Export `out/`) |
| **Frontend Quản trị (`admin`)** | https://vivuviet-frontend-admin.pages.dev/ | Cloudflare Pages (Static Export `out/`) |
| **Frontend Tài xế (`driver`)** | https://vivuviet-frontend-driver.pages.dev/ | Cloudflare Pages (Static Export `out/`) |

> **Lưu ý cho giảng viên / người dùng thử nghiệm:**
> Backend hiện được triển khai trên **Render Free Tier** (server không bật 24/7 và sẽ tự chuyển sang trạng thái ngủ khi không có request trong một khoảng thời gian). Vui lòng mở trước trang **Swagger UI** (`https://vivuviet-backend-abq6.onrender.com/swagger-ui/index.html`) và **đợi server khởi động xong (khoảng 1–2,5 phút cho đến khi Swagger UI tải hoàn tất)** rồi mới truy cập vào 3 cổng Frontend trên Cloudflare Pages (`user`, `admin`, `driver`) để sử dụng ổn định, tránh lỗi timeout hoặc cold-start ở request đầu tiên.

### Tài khoản Demo trải nghiệm (`DemoDataSeeder`, mật khẩu chung: `Password123!`)

- **Admin Nhà xe (`COMPANY_ADMIN`):** `admin@vivuviet.vn`
- **Tài xế (`DRIVER`):** `driver1@vivuviet.vn` / `driver2@vivuviet.vn`
- **Khách hàng (`CUSTOMER`):** `customer1@vivuviet.vn` / `customer2@vivuviet.vn`
