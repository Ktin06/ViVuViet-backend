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
        Controllers["Presentation Layer — MVC<br/>(17 @RestController, 72 REST Endpoints,<br/>1 @RestControllerAdvice GlobalExceptionHandler)"]
        Services["Business Logic Layer<br/>(17 @Service: 14 Domain ServiceImpl + 3 Auth/Security Services)"]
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
| **Strategy & Event** | `strategy.*`, `event.*` | Tách biệt thuật toán tính giá vé, bộ lọc trạng thái đặt vé (7 chế độ) và ghi nhận lịch sử chuyển trạng thái chuyến xe tách rời qua Observer. Observer chạy **đồng bộ, trong cùng transaction** với nghiệp vụ (`@EventListener`, không dùng `@Async`): lịch sử được lưu hoặc hủy cùng với thay đổi của chuyến. |
| **Repository & Entity** | `repository.*`, `entity.*` | Ánh xạ JPA Entity ↔ PostgreSQL 16 với `hibernate.ddl-auto=validate` đảm bảo khớp 100% schema Flyway. |
| **Exception** | `exception` | `GlobalExceptionHandler` ánh xạ tập trung `ApplicationException` và lỗi validation sang mã lỗi chuẩn (`ApplicationCode`). |

---

## 3. Kiểm chứng 5 Design Patterns trong mã nguồn

| # | Design Pattern | Cài đặt thực tế trong mã nguồn | Số lượng / Vị trí |
|---|---|---|---|
| 1 | **Singleton** | Spring IoC Container quản lý vòng đời singleton mặc định cho toàn bộ bean (`@RestController`, `@Service`, `@Repository`, `@Component`, `@Configuration`, `@Bean` như `PasswordEncoder`, `SecurityFilterChain`). | **65 Singleton beans** (`17` `@RestController` + `17` `@Service` + `22` `JpaRepository` + `2` `@Configuration` + `7` `@Component`) + `1` `@RestControllerAdvice` (`GlobalExceptionHandler`) |
| 2 | **MVC Architecture** | Phân tách chặt `Controller` ↔ `DTO (Request/Response)` ↔ `Service` ↔ `Repository/Entity`. | Toàn bộ `src/main/java/com/example/vivuviet/` |
| 3 | **Repository** | 22 Spring Data JPA Repository interface tách biệt truy vấn SQL/JPQL và khóa `PESSIMISTIC_WRITE` khỏi tầng Service. | `repository/{auth,booking,company,route,trip,vehicle}/*Repository.java` |
| 4 | **Strategy** | **2 cụm Strategy chuẩn GoF:**<br>1. `FarePricingStrategy` (`TripFarePricingStrategy`) — **chiến lược duy nhất**, giá vé luôn bằng `trips.fare_amount` (base-fare-only, không có phụ thu ngày lễ hay cấu hình chọn chiến lược).<br>2. `BookingViewFilterStrategy` + `BookingViewFilterRegistry` (7 chiến lược lọc & phân loại `HOLDING`, `EXPIRED`, `CANCELLED`, `COMPLETED`, `PICKED_UP`, `NO_SHOW`, `BOOKED`). | `strategy/pricing/**` & `strategy/booking/**` |
| 5 | **Observer** | Spring `ApplicationEventPublisher` phát sự kiện `TripStateChangedEvent` khi tạo/phân công/mở bán/nhận/từ chối/bắt đầu/hoàn thành/hủy chuyến (`TripHistoryEventType`); `TripHistoryEventListener` (`@EventListener`) tự động lắng nghe và ghi bảng `trip_history_events`. | `event/TripStateChangedEvent.java`, `event/TripHistoryEventListener.java` |

---

## 4. Chính sách giá vé (Base-Fare-Only — `TripFarePricingStrategy`)

- Giá mỗi vé bằng `trips.fare_amount` thông qua duy nhất `TripFarePricingStrategy` (`FarePricingStrategy.calculateSeatFare(trip, seat)` trả về `trip.getFareAmount()`), inject bằng `@Primary` vào `BookingServiceImpl` và lưu snapshot vào `tickets.fare_amount` khi tạo đơn.
- Hệ thống áp dụng duy nhất chiến lược giá gốc này (không có lớp phụ thu ngày lễ hay biến cấu hình `app.pricing.strategy`). Hành vi được khóa bằng `PricingStrategySelectionIntegrationTest` (context chỉ có 1 bean `TripFarePricingStrategy`) và `FarePricingStrategyTest`.
- Thu tiền mặt (`DriverServiceImpl.collectPayment`) bắt buộc `collectedAmount == tickets.fare_amount` (BR-17); lệch giá → `409 Conflict`, không ghi khoản thu.

## 5. Rủi ro còn lại và nợ kỹ thuật

- **Khóa ký JWT (`AUTH_JWT_SECRET`):** Ngoài hai profile `dev` và `test`, nếu thiếu hoặc dùng chuỗi mẫu mặc định, ứng dụng dừng ngay khi khởi tạo `JwtService`; `compose.yaml` bắt buộc biến `${AUTH_JWT_SECRET:?AUTH_JWT_SECRET is required}`. Ở `dev` và `test`, nếu để trống sẽ tự sinh khóa tạm trong bộ nhớ (token mất hiệu lực khi khởi động lại).
- **Dữ liệu mẫu mặc định (`DemoDataSeeder`):** Bật mặc định ở mọi môi trường (`app.seed.demo-data=${APP_SEED_DEMO_DATA:true}`, `matchIfMissing=true`) để phục vụ trình diễn; chỉ tắt khi cấu hình tường minh `APP_SEED_DEMO_DATA=false` (như `application-test.properties`, còn profile `test` loại seeder qua `@Profile("!test")`).
- **Lưu trữ token phía client (`F-18`):** 3 ứng dụng Frontend hiện lưu JWT trong `localStorage`; kế hoạch ở giai đoạn tiếp theo sẽ chuyển sang cookie `httpOnly` kèm cấu hình CSP.
- **Tối ưu truy vấn và tách nhỏ dịch vụ (`F-19`, `F-20`):** `listCompanyBookings` còn nhiều câu đếm và `TripServiceImpl` (~915 dòng) giữ nguyên trong V4 để tránh hồi quy; mọi thay đổi tái cấu trúc về sau phải giữ toàn bộ bộ kiểm thử hồi quy đạt chuẩn.
- **Giới hạn đăng nhập theo bộ nhớ tiến trình (`LoginAttemptService`, `F-14`):** Bộ đếm lưu trong bộ nhớ của từng tiến trình; khi triển khai nhiều instance cần chuyển sang bộ nhớ dùng chung như Redis (ngoài phạm vi V4).
- **Hoàn tiền thủ công (`BR-12`):** Chưa có bảng quản lý hoàn tiền; báo cáo tách riêng `cancelledCollectedRevenue` và `cancelledCollectedTickets` để kế toán đối soát.
