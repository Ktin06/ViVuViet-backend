# Quy Tắc Code & Convention — ViVuViet Backend

Tài liệu này quy định thống nhất các chuẩn viết code, đặt tên, tổ chức package, thiết kế Database (PostgreSQL 4NF + Flyway), thiết kế REST API (tối ưu 1–2 API / màn hình), 5 Design Pattern và quy trình Git/Testing dành riêng cho **ViVuViet Backend (Spring Boot 4 / Java 17 / PostgreSQL)**.

---

## 1. Quy tắc chung

- **Ngôn ngữ:**
  - Tên thư mục, package, class, biến, hàm, tên bảng/cột DB, tên field JSON API: **tiếng Anh**.
  - Thông báo lỗi trả về cho client, tài liệu kỹ thuật và comment giải thích nghiệp vụ phức tạp: **tiếng Việt**.
- **Encoding & Line Ending:** UTF-8 (không BOM), LF (`\n`).
- **Bảo mật & Cấu hình:**
  - **CẤM** commit file `.env`, mật khẩu DB, `JWT_SECRET`, API key vào Git. Luôn chỉ commit `.env.example`.
  - Mọi dữ liệu nhạy cảm (password, refresh token, blacklist access token) chỉ lưu dạng **hash**, tuyệt đối không log ra console.
- **Không để lại Dead Code:** Xóa biến, import, class, endpoint test tạm (`Test.java`, `SampleService`) không còn sử dụng trước khi commit.

---

## 2. Quy tắc Backend (Spring Boot / Java 17)

### 2.1. Cấu trúc Package (Chuẩn hóa viết thường toàn bộ)

> Khắc phục lỗi viết hoa lộn xộn (`Controller`, `Entity`, `dto`) ở bản cũ — toàn bộ tên package Java bắt buộc **viết thường (`lowercase`)**:

```text
com.example.vivuviet
├── config          # SecurityConfig, OpenApiConfig, DemoDataSeeder
├── controller      # REST Controllers, chia theo vai trò: auth/, customer/, company/, driver/, common/
├── dto
│   ├── request     # Request DTO (kèm Bean Validation: @NotNull, @NotBlank, @Positive...)
│   └── response    # Response DTO, BaseResponse, PageResponse
├── entity          # JPA Entities chia theo module: auth/, company/, route/, vehicle/, trip/, booking/
├── event           # Observer Pattern: Domain Events + @EventListener (ghi trip_history_events...)
├── exception       # ApplicationException, ApplicationCode, GlobalExceptionHandler
├── repository      # Spring Data JPA Repositories + Specifications + Projections
├── security        # JwtService, JwtAuthenticationFilter, CompanyAuthorization
├── service         # Interface Service + package impl/ chứa Implementation & Mappers
├── strategy        # Strategy Pattern: FarePricingStrategy, BookingViewFilterStrategy...
└── util            # Enums, Constants, NormalizationUtils
```

### 2.2. Quy tắc đặt tên (Naming Convention)

| Thành phần | Quy tắc | Ví dụ ĐÚNG ✅ | Ví dụ SAI ❌ |
|---|---|---|---|
| Package | `lowercase` | `com.example.vivuviet.entity.trip` | `com.example.Vi_vu_Viet.Entity.Trip` |
| Class / Interface / Enum | `PascalCase` | `TripVehicleAssignment`, `FarePricingStrategy` | `trip_assignment`, `test` |
| Biến / Field trong Entity & DTO | `camelCase` | `Trip trip;`, `BusCompany company;`, `OffsetDateTime departureAt;` | `Trip trip_id;`, `LocalDateTime departure_at;` |
| Method | `camelCase` (động từ) | `createBooking()`, `findActiveByTripId()` | `BookingCreate()`, `get_trip()` |
| Hằng số / Giá trị Enum | `UPPER_SNAKE_CASE` | `HOLD_MINUTES = 5`, `BookingStatus.CONFIRMED` | `holdMinutes`, `Confirmed` |
| Tên Endpoint Controller | Khớp tài nguyên số nhiều | `CompanyTripController`, `DriverTripController` | `Test.java` |

### 2.3. Quy tắc Entity, Kiểu dữ liệu & Transaction

- **Cột thời gian:** Dùng **`OffsetDateTime`** (hoặc `Instant`) ánh xạ với `TIMESTAMPTZ` của PostgreSQL; ngày không kèm giờ (hạn GPLX, hạn đăng kiểm) dùng **`LocalDate`**. Không dùng `LocalDateTime` cho mốc thời gian sự kiện.
- **Tiền tệ:** Dùng **`Long`** (đơn vị đồng VND, `BIGINT`). **CẤM** dùng `float` hoặc `double`.
- **Enum JPA:** Luôn khai báo `@Enumerated(EnumType.STRING)`. **CẤM** dùng `EnumType.ORDINAL`.
- **Quan hệ JPA:** Mọi `@ManyToOne` / `@OneToOne` luôn đặt `fetch = FetchType.LAZY`, kèm `@ToString.Exclude` và `@EqualsAndHashCode.Exclude` (khi dùng Lombok `@Getter`/`@Setter`) để tránh lỗi `LazyInitializationException` hoặc đệ quy vô hạn.
- **Không dùng `@Data` trên JPA `@Entity`:** Chỉ dùng `@Getter`, `@Setter`, `@NoArgsConstructor` (tránh lỗi `hashCode`/`equals` của Hibernate Proxy).
- **Transaction:**
  - Mọi hàm chỉ đọc gắn `@Transactional(readOnly = true)`.
  - Mọi hàm ghi dữ liệu nhiều bảng (giữ ghế, xác nhận, hủy chuyến, phân công) gắn `@Transactional` và khóa bi quan (`PESSIMISTIC_WRITE`) theo đúng thứ tự cố định (`Trip → Booking`) để tránh deadlock.
- **Chống N+1 Query & Không lọc trên RAM:**
  - **CẤM** tải toàn bộ danh sách bảng lên RAM rồi dùng Java `.stream().filter(...)` kèm gọi repository trong vòng lặp.
  - Phải đẩy điều kiện lọc, đếm ghế, phân trang xuống JPQL / Criteria Specification / Native Projection kèm `JOIN FETCH` hoặc `GROUP BY`.

### 2.4. Quy tắc áp dụng 5 Design Pattern chuẩn của dự án

1. **Singleton:** Dùng cơ chế Spring IoC Container mặc định cho mọi `@Service`, `@Repository`, `@Component`, `@Configuration` (stateless — không lưu trạng thái người dùng trên field của bean).
2. **MVC Architecture:** Tách rõ trách nhiệm:
   - `Controller`: chỉ nhận request, validate input (`@Valid`), gọi `Service`, trả `BaseResponse`. Không viết logic nghiệp vụ hay truy vấn DB trong Controller.
   - `Service`: chứa toàn bộ nghiệp vụ, quản lý transaction và kiểm tra quyền sở hữu (anti-BOLA).
   - `Repository`: chỉ làm việc với DB.
3. **Repository:** Mỗi Aggregate Root có 1 `JpaRepository`, các câu truy vấn phức tạp tách sang `Specification` hoặc interface `Projection`.
4. **Strategy:** Khi một nghiệp vụ có nhiều cách xử lý rẽ nhánh (tính giá vé `FarePricingStrategy`, lọc tab đơn `BookingViewFilterStrategy`, thanh toán `PaymentStrategy`), tách thành 1 `interface` + các `@Component` triển khai và inject dưới dạng `List<Strategy>` / `Map<Enum, Strategy>` thay vì viết chuỗi `if / else` dài.
5. **Observer:** Các tác vụ phụ sau khi thay đổi trạng thái (như ghi `trip_history_events` khi tạo/phân công/mở bán/nhận/hủy chuyến) dùng `ApplicationEventPublisher.publishEvent(...)` kết hợp `@EventListener` (hoặc `@TransactionalEventListener`) để tách rời khỏi logic chính.

---

## 3. Quy tắc Cơ sở dữ liệu (PostgreSQL & Flyway — Chuẩn 4NF)

### 3.1. Quy tắc đặt tên SQL (`snake_case`)

| Đối tượng | Quy ước | Ví dụ |
|---|---|---|
| Bảng | `snake_case`, **số nhiều** | `bus_companies`, `trip_vehicle_assignments`, `ticket_collections` |
| Cột | `snake_case` | `departure_at`, `passenger_trip_status`, `license_expires_on` |
| Khóa chính | `pk_<bang>` (hoặc `id UUID PRIMARY KEY`) | `pk_company_member_roles` |
| Khóa ngoại | `fk_<bang>_<cot>` | `fk_tickets_booking_id` |
| Unique | `uk_<bang>_<mo_ta>` | `uk_tickets_active_seat`, `uk_routes_company_code` |
| Check | `ck_<bang>_<mo_ta>` | `ck_trips_schedule`, `ck_users_contact_required` |
| Index | `ix_<bang>_<cac_cot>` | `ix_bookings_customer_created` |
| Trigger / Function | `trg_<bang>_<mo_ta>` / `fn_<mo_ta>` | `trg_tickets_same_trip`, `fn_enforce_ticket_same_trip` |

### 3.2. Quy tắc chuẩn hóa 4NF & Toàn vẹn dữ liệu

- **Mọi bảng phải đạt chuẩn 4NF:** Không lặp lại `company_id` hay `trip_id` ở các bảng con khi đã suy dẫn được qua khóa ngoại; tách riêng mọi phụ thuộc đa trị độc lập (`trip_vehicle_assignments` vs `trip_driver_assignments`, `vehicle_documents` vs `seat_layouts`, `company_member_roles` vs `driver_profiles`).
- **Chống Double-Booking ở tầng DB:** Bắt buộc duy trì Partial Unique Index `uk_tickets_active_seat ON tickets (trip_seat_id) WHERE status IN ('HOLDING', 'CONFIRMED')`.
- **Không xóa vật lý dữ liệu đã phát sinh giao dịch:** Chuyển sang `SUSPENDED` / `RETIRED` / `INACTIVE` / `CANCELLED` để bảo toàn lịch sử báo cáo.

### 3.3. Quy tắc Flyway Migration (BẮT BUỘC)

- Tắt `spring.jpa.hibernate.ddl-auto=update`; môi trường chạy thật & Docker bắt buộc dùng **`spring.jpa.hibernate.ddl-auto=validate`** kết hợp **`spring.flyway.enabled=true`**.
- Đặt tên file migration tại `src/main/resources/db/migration/`:
  ```text
  V<số_phiên_bản>__<mo_ta_snake_case>.sql
  ```
  Ví dụ: `V1__init_auth_module.sql`, `V2__init_company_hr_module.sql`, ..., `V7__init_integrity_triggers.sql`.
- **Nguyên tắc bất biến:** File migration đã commit và chạy trên môi trường chung thì **TUYỆT ĐỐI KHÔNG sửa nội dung** (sẽ gây lỗi Flyway checksum mismatch). Muốn đổi schema phải tạo file `V<n+1>__...sql` mới.

---

## 4. Quy tắc Thiết kế REST API (Tối ưu 1–2 API / Màn hình)

- **URL:** `kebab-case`, danh từ số nhiều, lồng cấp rõ phạm vi tenant:
  - Công khai: `/areas`, `/trips`, `/trips/{tripId}`
  - Cá nhân / Khách hàng: `/me`, `/me/profile`, `/me/bookings`
  - Tài xế: `/me/driver-profile`, `/me/driver-trips`, `/me/driver-vehicle`
  - Quản trị nhà xe: `/bus-companies/{companyId}/<resource>`
- **HTTP Verbs:** `GET` (đọc), `POST` (tạo mới hoặc hành động chuyển trạng thái như `/publish`, `/cancel`, `/confirm`, `/accept`), `PUT` (thay thế toàn bộ như `/seats`, `/documents/{type}`), `PATCH` (cập nhật một phần), `DELETE` (xóa bản ghi nháp chưa có giao dịch).
- **Envelope thống nhất:**
  - Request ghi dữ liệu bọc trong `{ "wsRequest": { ... } }`.
  - Mọi Response trả về `{ "code": 0, "message": "SUCCESS", "wsResponse": ... }`.
- **Quy tắc chống N+1 HTTP Calls (BẮT BUỘC):**
  - **Mỗi màn hình chỉ được gọi tối đa 1–2 API khi tải/lọc dữ liệu.**
  - **CẤM** để Frontend dùng `useQueries` hoặc vòng lặp gọi API chi tiết cho từng dòng của bảng danh sách. Các thông tin tóm tắt (`assignment`, `seatSummary`, `statusCounts`, `summary`, `overview`) phải được Backend tổng hợp và trả sẵn trong 1 endpoint.
- **Bảo mật dữ liệu đầu vào:** Không bao giờ tin `companyId`, `customerId`, `fareAmount`, `status` do client gửi lên trong body — Server tự tính giá từ DB và tự đối chiếu quyền `COMPANY_ADMIN:<companyId>` / `DRIVER` từ JWT token.

---

## 5. Quy tắc Git, Commit & Kiểm thử (Definition of Done)

### 5.1. Quy ước nhánh (Branching)

- `main`: Nhánh ổn định, luôn build xanh và chạy được demo. Không push trực tiếp code đang dang dở lên `main`.
- Nhánh tính năng: `feature/<ma-pbi>-<mo-ta-ngan>` (ví dụ: `feature/be-04-trip-assignments`).
- Nhánh sửa lỗi: `fix/<mo-ta-ngan>` (ví dụ: `fix/booking-double-seat-lock`).
- Nhánh tối ưu/chuẩn hóa: `refactor/<mo-ta-ngan>` (ví dụ: `refactor/db-4nf-migrations`).

### 5.2. Quy ước Commit (Conventional Commits)

```text
<type>(<scope>): <mô tả ngắn gọn, rõ việc làm>
```
- `type`: `feat` (tính năng mới), `fix` (sửa lỗi), `refactor` (tái cấu trúc không đổi hành vi), `perf` (tối ưu hiệu năng/API), `docs` (tài liệu), `test` (thêm/sửa test), `chore` (cấu hình, build, Docker).
- Ví dụ:
  - `feat(booking): add partial unique index to prevent seat double-booking`
  - `refactor(trip): split trip_assignments into vehicle and driver tables (4NF)`
  - `perf(trips): embed assignment and seat summary in company list trips API`

### 5.3. Checklist bắt buộc trước khi Merge (Definition of Done)

- [ ] `./mvnw test` chạy pass **100%** (bao gồm Unit Test cho Strategy/Observer và Integration Test cho luồng Auth, Route, Trip, Booking, Driver).
- [ ] Flyway migration (`V1..V7`) chạy sạch trên PostgreSQL trống và `spring.jpa.hibernate.ddl-auto=validate` pass không lỗi.
- [ ] Không phát sinh lỗi N+1 query ở các API danh sách; mỗi màn hình chỉ cần 1–2 API theo [API_CONTRACT_OPTIMIZED.md](file:///E:/NMCNPM/API_CONTRACT_OPTIMIZED.md).
- [ ] Đã cập nhật OpenAPI/Swagger và tài liệu API nếu có thêm/đổi field DTO.
- [ ] Không commit file tạm, `.env` hay log debug.
