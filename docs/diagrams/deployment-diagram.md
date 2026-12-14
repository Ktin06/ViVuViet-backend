# Deployment Diagram (Sơ đồ triển khai)

## DD-01: Môi trường Production Cloud (Render + Vercel / Next.js)

```mermaid
flowchart TD
    subgraph UserDevices["Thiết bị người dùng"]
        Browser["Trình duyệt Web<br/>(Admin / Customer / Driver)"]
    end

    subgraph FrontendCloud["Frontend Hosting (Next.js)"]
        AdminApp["ViVuViet-frontend-admin<br/>NEXT_PUBLIC_API_BASE_URL"]
        CustomerApp["ViVuViet-frontend-user<br/>NEXT_PUBLIC_API_BASE_URL"]
        DriverApp["ViVuViet-frontend-driver<br/>NEXT_PUBLIC_API_BASE_URL"]
    end

    subgraph RenderCloud["Render Cloud Platform (Oregon / Singapore)"]
        subgraph WebService["Render Web Service — Docker Runtime"]
            SpringApp["vivuviet-backend<br/>Spring Boot 4.1.2 (JDK 17)<br/>Port: ${PORT:8080} (Render: 10000)"]
        end
        subgraph ManagedDB["Render Managed PostgreSQL"]
            PG[("vivuviet-db<br/>PostgreSQL 16<br/>Port: 5432 (Internal Network)")]
        end
    end

    Browser -->|HTTPS 443| AdminApp
    Browser -->|HTTPS 443| CustomerApp
    Browser -->|HTTPS 443| DriverApp
    AdminApp -->|HTTPS REST + JWT| SpringApp
    CustomerApp -->|HTTPS REST + JWT| SpringApp
    DriverApp -->|HTTPS REST + JWT| SpringApp
    SpringApp -->|JDBC Internal Network| PG
```

---

## DD-02: Môi trường Local Development & CI Pipeline

```mermaid
flowchart LR
    Dev["Developer Machine"] -->|git push / PR| GitHub["GitHub Repository"]
    GitHub -->|Trigger| GHA["GitHub Actions CI<br/>(.github/workflows/backend.yml)<br/>JDK 17 + mvnw test"]
    GitHub -->|Auto-deploy main| RenderBuild["Render Docker Multi-Stage Build<br/>Stage 1: eclipse-temurin:17-jdk (mvnw package)<br/>Stage 2: eclipse-temurin:17-jre-alpine (app.jar)"]

    subgraph LocalDocker["Local Docker Compose (compose.yaml)"]
        LocalBE["backend container<br/>localhost:8080"]
        LocalPG[("postgres:16-alpine<br/>localhost:5433 -> 5432")]
        LocalBE -->|jdbc:postgresql://postgres:5432/vivuviet| LocalPG
    end
```

---

## Bảng cấu hình hạ tầng & Biến môi trường

| Thành phần | Công nghệ / Cổng | Biến môi trường chính |
|---|---|---|
| **Backend Web Service** | Spring Boot 4 / Java 17 / Tomcat (`${PORT:8080}`) | `PORT`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `AUTH_JWT_SECRET`, `APP_SEED_DEMO_DATA`, `APP_CORS_ALLOWED_ORIGINS` |
| **Database** | PostgreSQL 16 (`5432`, Local Docker `5433`) | Tự động migrate `V1..V8` bằng Flyway khi khởi động, Hibernate `ddl-auto=validate` |
| **CI/CD** | GitHub Actions (`ubuntu-latest`, JDK 17) | Tự động chạy toàn bộ Unit Test + Integration Test trên mỗi push/PR vào `main` |
