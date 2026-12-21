# Kiến Trúc Hệ Thống & Design Patterns (ViVuViet Backend)

## 1. Component Diagram (Sơ đồ thành phần)

```mermaid
flowchart TD
    subgraph Clients["3 Ứng dụng Frontend (Next.js / React)"]
        AdminFE["Admin Portal<br/>(ViVuViet-frontend-admin)"]
        CustomerFE["Customer Web<br/>(ViVuViet-frontend-user)"]
        DriverFE["Driver App<br/>(ViVuViet-frontend-driver)"]
    end

    subgraph Backend["ViVuViet Backend — Spring Boot 4 / Java 17"]
        Security["Security & Auth Layer<br/>(SecurityConfig, JwtAuthenticationFilter,<br/>JwtService, CompanyAuthorization)"]
        Controllers["Presentation Layer — MVC<br/>(17 @RestController, 72 REST Endpoints,<br/>GlobalExceptionHandler)"]
        Services["Business Logic Layer<br/>(16 @Service: 14 Domain ServiceImpl + 2 Security/Auth Services)"]
        Patterns["Design Pattern Modules<br/>- Strategy: FarePricingStrategy, BookingViewFilterStrategy<br/>- Observer: TripStateChangedEvent -> TripHistoryEventListener"]
        Repos["Data Access Layer<br/>(22 Spring Data JPA Repositories)"]
    end

    subgraph DataLayer["Persistence & Migration"]
        Flyway["Flyway Migrations<br/>(V1..V8)"]
        Postgres[("PostgreSQL 16<br/>22 Tables (4NF) + 5 Triggers")]
    end

    AdminFE -->|HTTPS / REST + Bearer JWT| Security
    CustomerFE -->|HTTPS / REST + Bearer JWT| Security
    DriverFE -->|HTTPS / REST + Bearer JWT| Security

    Security --> Controllers
    Controllers --> Services
    Services --> Patterns
    Services --> Repos
    Patterns --> Repos
    Flyway -.->|Validate & Migrate on startup| Postgres
    Repos -->|JPA / Hibernate 7| Postgres
```

---

## 2. Kiến trúc phân tầng (Layered MVC)

| Tầng | Package | Trách nhiệm |
|---|---|---|
| **Config & Security** | `config`, `security` | Cấu hình Spring Security stateless JWT, CORS, OpenAPI/Swagger, kiểm tra quyền theo `companyId` (`CompanyAuthorization`), seed dữ liệu demo (`DemoDataSeeder`). |
| **Controller (MVC)** | `controller.{auth,common,company,customer,driver}` | Nhận HTTP Request, validate DTO (`@Valid`), trả về `BaseResponse<T>` chuẩn hóa. Tối ưu 1–2 API/màn hình (không gọi N+1). |
| **Service** | `service.*` | Xử lý toàn bộ nghiệp vụ, transaction (`@Transactional`), pessimistic lock đặt ghế, kiểm tra trùng lịch xe/tài xế, tính toán thống kê. |
| **Strategy & Event** | `strategy.*`, `event.*` | Tách biệt thuật toán tính giá vé, bộ lọc trạng thái đặt vé (7 chế độ) và ghi nhận lịch sử chuyển trạng thái chuyến xe bất đồng bộ/tách rời qua Observer. |
| **Repository & Entity** | `repository.*`, `entity.*` | Ánh xạ JPA Entity ↔ PostgreSQL 16 với `hibernate.ddl-auto=validate` đảm bảo khớp 100% schema Flyway. |
| **Exception** | `exception` | `GlobalExceptionHandler` ánh xạ tập trung `ApplicationException` và lỗi validation sang mã lỗi chuẩn (`ApplicationCode`). |

---

## 3. Kiểm chứng 5 Design Patterns trong mã nguồn

| # | Design Pattern | Cài đặt thực tế trong mã nguồn | Số lượng / Vị trí |
|---|---|---|---|
| 1 | **Singleton** | Spring IoC Container quản lý vòng đời singleton mặc định cho toàn bộ bean (`@RestController`, `@Service`, `@Repository`, `@Component`, `@Configuration`, `@Bean` như `PasswordEncoder`, `SecurityFilterChain`). | **65 Singleton beans** (`17` Controller + `16` Service + `22` Repo + `2` Configuration + `8` Component) |
| 2 | **MVC Architecture** | Phân tách chặt `Controller` ↔ `DTO (Request/Response)` ↔ `Service` ↔ `Repository/Entity`. | Toàn bộ `src/main/java/com/example/vivuviet/` |
| 3 | **Repository** | 22 Spring Data JPA Repository interface tách biệt truy vấn SQL/JPQL và khóa `PESSIMISTIC_WRITE` khỏi tầng Service. | `repository/{auth,booking,company,route,trip,vehicle}/*Repository.java` |
| 4 | **Strategy** | **2 cụm Strategy chuẩn GoF:**<br>1. `FarePricingStrategy` (`TripFarePricingStrategy`) — **chiến lược duy nhất**, giá vé luôn bằng `trips.fare_amount` (base-fare-only, quyết định chủ dự án 2026-12-21: đã bỏ `HolidaySurchargeFareStrategy`, không có property chọn chiến lược, không còn phụ thu lễ ở runtime).<br>2. `BookingViewFilterStrategy` + `BookingViewFilterRegistry` (7 chiến lược lọc & phân loại `HOLDING`, `EXPIRED`, `CANCELLED`, `COMPLETED`, `PICKED_UP`, `NO_SHOW`, `BOOKED`). | `strategy/pricing/**` & `strategy/booking/**` |
| 5 | **Observer** | Spring `ApplicationEventPublisher` phát sự kiện `TripStateChangedEvent` khi tạo/phân công/mở bán/nhận/từ chối/bắt đầu/hoàn thành/hủy chuyến (`TripHistoryEventType`); `TripHistoryEventListener` (`@EventListener`) tự động lắng nghe và ghi bảng `trip_history_events`. | `event/TripStateChangedEvent.java`, `event/TripHistoryEventListener.java` |

---

## 4. Pricing — base-fare-only (F-23, quyết định chủ dự án 2026-12-21)

- Giá mỗi vé = `trips.fare_amount` qua duy nhất `TripFarePricingStrategy` (`FarePricingStrategy.calculateSeatFare(trip, seat)` trả `trip.getFareAmount()`), inject bằng `@Primary` vào `BookingServiceImpl`; snapshot vào `tickets.fare_amount` khi tạo đơn.
- `HolidaySurchargeFareStrategy` đã bị xóa cùng docs liên quan (`ff6a835`): không còn chiến lược phụ thu lễ, không có `app.pricing.strategy`, không có resolver — tránh tài liệu nói có mà runtime không có. Test khóa hành vi: `PricingStrategySelectionIntegrationTest` (context chỉ 1 bean `TripFarePricingStrategy`, property lạ không đổi giá), `FarePricingStrategyTest`, `TripFarePricingStrategyTest`.
- Thu tiền mặt (`DriverServiceImpl.collectPayment`) bắt buộc `collectedAmount == tickets.fare_amount` (D6, BR-17); lệch giá → 409, không ghi collection.

## 5. Residual risk & tech debt

- **JWT secret**: ngoài `dev`/`test`, thiếu/placeholder `AUTH_JWT_SECRET` → fail-fast khi khởi tạo `JwtService`; `compose.yaml` dùng `${AUTH_JWT_SECRET:?AUTH_JWT_SECRET is required}`. Ở `dev`/`test` secret rỗng → khóa ephemeral trong RAM (token mất hiệu lực khi restart).
- **Seed data không phải bug**: `DemoDataSeeder` bật mặc định ở mọi môi trường (`app.seed.demo-data=${APP_SEED_DEMO_DATA:true}`, `matchIfMissing=true`) để phục vụ demo như `origin/main`; chỉ tắt khi đặt tường minh `APP_SEED_DEMO_DATA=false` (như `application-test.properties`, profile `test` loại seeder bằng `@Profile("!test")`).
- **Token localStorage ở 3 FE / JWT tự viết** (F-18): không đổi sang httpOnly cookie trong v4; ghi nhận tech-debt, kế hoạch chuyển cookie httpOnly + CSP ở phase sau.
- **`listCompanyBookings` / `TripServiceImpl`** (F-19/F-20): nhiều count query và file lớn; không refactor trong v4, ghi tech-debt; mọi thay đổi sau này phải giữ test regression xanh.
- **Login throttle in-memory** (`LoginAttemptService`, F-14): theo process; deploy nhiều instance cần chuyển sang store chia sẻ (Redis) — ngoài phạm vi v4.
- **Hoàn tiền thủ công** (D7/BR-12): chưa có bảng refund; báo cáo tách `cancelledCollectedRevenue`/`cancelledCollectedTickets` để đối soát.
