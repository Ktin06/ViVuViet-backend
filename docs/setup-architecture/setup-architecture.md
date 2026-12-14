# Setup & Architecture (`1.1`): Thiết lập Hệ thống, Hạ tầng & Khung Backend

- **Phân loại:** Setup & Architecture (Hạ tầng & Kiến trúc — không có Use Case)
- **Sprint:** Sprint 1 (Nền tảng & Quản lý danh mục)
- **Mã công việc:** `1.1` (`1.1.1`, `1.1.2`)
- **Story Points:** 5 | **Thời gian:** 27/10 – 28/10
- **Mục tiêu:** Khởi tạo repo Backend sạch theo chuẩn Spring Boot 4 / Java 17 / PostgreSQL / Flyway, cấu hình môi trường chạy local & Docker, dựng khung giao tiếp API thống nhất (`BaseRequest`, `BaseResponse`, `PageResponse`, `GlobalExceptionHandler`) và tài liệu Swagger/OpenAPI.

---

## 1. Đầu việc Backend cần code

### 1.1. Khởi tạo dự án & Dependencies (`pom.xml`)
- Java 17 + Spring Boot 4 (`spring-boot-starter-parent`).
- Dependencies bắt buộc:
  - `spring-boot-starter-webmvc` (REST MVC)
  - `spring-boot-starter-data-jpa` (ORM / Repository)
  - `spring-boot-starter-security` (JWT / RBAC)
  - `spring-boot-starter-validation` (Bean Validation `@Valid`)
  - `spring-boot-starter-flyway` + `flyway-database-postgresql` (Database Migration)
  - `postgresql` (runtime driver)
  - `springdoc-openapi-starter-webmvc-ui` (Swagger UI tại `/swagger-ui.html`)
  - `lombok` (kèm `annotationProcessorPaths` trong `maven-compiler-plugin`)
  - Test: `spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`, `h2`

### 1.2. Cấu trúc Package chuẩn (`lowercase`)
```text
com.example.vivuviet
├── config/          # SecurityConfig, OpenApiConfig, DemoDataSeeder, CorsConfig
├── controller/      # auth/, common/, customer/, company/, driver/
├── dto/             # request/, response/ (BaseRequest, BaseResponse, PageResponse)
├── entity/          # common/BaseEntity, auth/, company/, route/, vehicle/, trip/, booking/
├── event/           # Observer Pattern (Domain Events + @EventListener)
├── exception/       # ApplicationCode, ApplicationException, GlobalExceptionHandler
├── repository/      # auth/, company/, route/, vehicle/, trip/, booking/
├── security/        # JwtService, JwtAuthenticationFilter, CompanyAuthorization
├── service/         # Interfaces + impl/
├── strategy/        # Strategy Pattern (FarePricingStrategy, BookingViewFilterStrategy...)
└── util/            # Enums, NormalizationUtils, TimeUtils
```

### 1.3. Cấu hình môi trường & Docker
- `application.properties`:
  - `spring.config.import=optional:file:./.env[.properties]`
  - `spring.flyway.enabled=true`
  - `spring.jpa.hibernate.ddl-auto=validate`
  - `spring.jpa.open-in-view=false`
- `application-docker.properties`: kết nối `jdbc:postgresql://postgres:5432/vivuviet`.
- `application-test.properties`: `jdbc:h2:mem:vivuviet-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1`, `spring.flyway.enabled=false`, `spring.jpa.hibernate.ddl-auto=create-drop`.
- `Dockerfile` (multi-stage build Maven → JRE 17 slim), `compose.yaml` (PostgreSQL 16 + Backend + healthcheck), `.env.example`.

### 1.4. Khung Envelope & Xử lý lỗi tập trung
- **`BaseRequest<T>`:** `{ "wsRequest": T }` (có `@Valid`).
- **`BaseResponse<T>`:** `{ "code": int, "message": String, "wsResponse": T }`.
- **`PageResponse<T>`:** `{ content, page, size, totalElements, totalPages, first, last }`.
- **`ApplicationCode`:** `SUCCESS(0)`, `UNKNOWN_ERROR(1)`, `USER_DEACTIVATE(2)`, `USER_EXITS(3)`, `INPUT_INVALID(4)`, `INVALID_PASSWORD(5)`, `INVALID_TOKEN(6)`.
- **`GlobalExceptionHandler` (`@RestControllerAdvice`):**
  - Bắt `MethodArgumentNotValidException` / `ConstraintViolationException` → `400` + `code = 4`.
  - Bắt `ApplicationException` / `ResponseStatusException` → HTTP status tương ứng + envelope chuẩn.
  - Bắt `DataIntegrityViolationException` (lỗi `23505` trùng unique / `23514` vi phạm check/trigger) → `409 Conflict` với thông điệp tiếng Việt rõ ràng.
  - Bắt `AccessDeniedException` → `403`, `AuthenticationException` → `401`.
- **CORS:** Cho phép origin của 3 Frontend (`ViVuViet-frontend-user`, `ViVuViet-frontend-admin`, `ViVuViet-frontend-driver`) qua biến môi trường `APP_CORS_ALLOWED_ORIGINS`.

---

## 2. Quy tắc nghiệp vụ & Kỹ thuật

1. **Design Pattern áp dụng:**
   - **Singleton:** Mọi Bean cấu hình/Service/Repository đều stateless, quản lý bởi Spring IoC Container.
   - **MVC Architecture:** Tách biệt tuyệt đối `Controller` (chỉ nhận/validate/trả JSON) ↔ `Service` (nghiệp vụ & transaction) ↔ `Repository` (truy vấn DB).
2. **Bảo mật:** Không commit `.env`, không trả stack trace ra JSON response khi lỗi `500`.
3. **Chuẩn thời gian:** Jackson serialize `OffsetDateTime` theo ISO-8601 có múi giờ (`WRITE_DATES_AS_TIMESTAMPS = false`).

---

## 3. Acceptance Criteria

- [ ] `docker compose up` khởi động được PostgreSQL + Spring Boot và trả `200 OK` tại `/swagger-ui.html`.
- [ ] `./mvnw test` chạy pass `contextLoads()` với profile `test`.
- [ ] Gọi 1 endpoint với payload sai format trả đúng envelope `{ code: 4, message: "...", wsResponse: null }` và HTTP `400`.
