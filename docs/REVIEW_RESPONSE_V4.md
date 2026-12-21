# Phản hồi Rà soát Kỹ thuật V4 — ViVuViet Backend

- **Ngày chốt:** 21/12/2026
- **Người tổng hợp:** Đỗ Lê Hoàng (rà soát phần Backend: Phạm Quốc Anh)
- **Phạm vi:** Backend (`ViVuViet-backend`). Kết quả kiểm thử phía Frontend xem tại `docs/testing/execution-report.md` của từng repo (`ViVuViet-frontend-user`, `ViVuViet-frontend-admin`, `ViVuViet-frontend-driver`).
- **Kết quả kiểm chứng:** Chạy `sh ./mvnw -q test` đạt **54 file test, 50 suite Surefire, 347 lượt thực thi, 0 lỗi, 0 bỏ qua** (so với mốc trước V4 là 27 suite / 141 `@Test`).

---

## 1. Ba quyết định kỹ thuật đã chốt

1. **Dữ liệu mẫu (`DemoDataSeeder`):** Giữ bật mặc định ở mọi môi trường (`app.seed.demo-data=${APP_SEED_DEMO_DATA:true}`, `matchIfMissing=true`) để phục vụ demo; chỉ tắt khi cấu hình tường minh `APP_SEED_DEMO_DATA=false` hoặc chạy profile `test` (`@Profile("!test")`).
2. **Chính sách giá vé:** Bỏ `HolidaySurchargeFareStrategy`; giá mỗi vé luôn lấy từ `trips.fare_amount` qua duy nhất `TripFarePricingStrategy`. Không còn cấu hình `app.pricing.strategy` hay logic phụ thu ngày lễ. Hành vi này được khóa bằng `PricingStrategySelectionIntegrationTest`.
3. **Kiểm tra số tiền thu (`collectPayment`):** Bắt buộc `collectedAmount` bằng đúng `tickets.fare_amount`; nếu lệch, API trả `409 Conflict` và không ghi nhận khoản thu. Riêng ca kiểm thử `TC-VAL-05` được cập nhật kỳ vọng theo quy tắc mới (kiểm chứng trong `PaymentCollectionConcurrencyTests` và `DriverServiceImplTest`).

---

## 2. Giải đáp 8 câu hỏi rà soát

| # | Câu hỏi | Giải đáp | Bằng chứng kiểm thử |
|---:|---|---|---|
| 1 | Khách hủy vé sau khi đã thu tiền được xử lý thế nào? Vì sao khoản đã thu từng biến mất khỏi báo cáo? | Trước V4, `performCancel` chưa kiểm tra `ticket_collections` và `RevenueServiceImpl` chỉ cộng khoản thu của vé `CONFIRMED`. Ở V4: (a) khách tự hủy đơn đã thu tiền bị chặn `409 Conflict`, còn quản trị viên hủy trước giờ xuất bến trả `200 OK` và giữ nguyên bản ghi thu tiền; (b) báo cáo doanh thu cộng mọi khoản trong `ticket_collections` vào `collectedRevenue`/`collectedTickets` và tách riêng `cancelledCollectedRevenue`/`cancelledCollectedTickets` để đối soát (BR-26); (c) cổng Khách hàng hiển thị trạng thái *"Đã hủy · đã thu … chờ hoàn"*; (d) hoàn tiền thực hiện thủ công ngoài hệ thống (BR-12, chưa tạo bảng refund). | `BookingCancelRulesIntegrationTests` (13), `BookingCancelEdgeIntegrationTests` (11), `RevenueCancelledCollectedTest` (8), `RevenueServiceImplTest` (5) |
| 2 | BR-23 cấm trùng lịch, vì sao trước đây 2 chuyến nháp cùng xe và giờ vẫn mở bán được? | Truy vấn xung đột lịch chỉ xét chuyến `SCHEDULED`/`IN_PROGRESS`, nên 2 chuyến `DRAFT` vẫn được phép gán tạm. Ở V4, hệ thống kiểm tra xung đột ở cả 3 bước: phân công (`PUT assignment`), dời giờ (`PATCH`) và mở bán (`POST publish` — chuyến thứ hai trả `409` và giữ `DRAFT`). Khi mở bán đồng thời 2 chuyến `DRAFT`, khóa `PESSIMISTIC_WRITE` trên `Trip` bảo đảm đúng 1 chuyến thành công và 1 chuyến nhận `409`. Không bổ sung exclusion constraint ở DB trong đợt V4. | `TripAssignmentOverlapIntegrationTests` (9), `TripPublishConflictIntegrationTests` (1), `TripPublishIdempotencyTest` (6) |
| 3 | Các tiêu chí `AC-14.1.2`, `AC-06.2.2`, `AC-10.1.3`, `AC-07.1.2`, `AC-06.1.2` được chứng minh bằng test nào? | Trước V4 các tiêu chí này chưa có test tự động. Sau V4 đã phủ đầy đủ: `AC-14.1.2` → `TripAssignmentOverlapIntegrationTests`; `AC-06.2.2` và `AC-07.1.2` → `BookingHoldConfirmIntegrationTests` (11); `AC-10.1.3` → `TripDepartureRulesIntegrationTests` (5); `AC-06.1.2` → `PostgresSchemaIntegrationTest`, `TripPublishIdempotencyTest` và `PostgresConcurrencyIntegrationTest`. Chi tiết ánh xạ nằm trong `docs/REQUIREMENTS_TRACEABILITY.md`. | `docs/REQUIREMENTS_TRACEABILITY.md` và các lớp test nêu trên |
| 4 | Bộ test H2 tắt Flyway — kiểm chứng unique index và 5 trigger PostgreSQL bằng cách nào? | Đã bổ sung bộ kiểm thử Testcontainers chạy trực tiếp trên PostgreSQL 16 (Flyway V1–V8, `ddl-auto=validate`): kiểm tra schema (4 ca), từng trigger V7 (7 ca), đặt trùng ghế đồng thời (1 ca) và thu tiền đồng thời (4 ca). Tổng cộng **16/16 ca đạt, 0 bỏ qua** khi bật Docker. | `PostgresSchemaIntegrationTest`, `PostgresTriggerIntegrationTest`, `PostgresConcurrencyIntegrationTest`, `PaymentCollectionConcurrencyTests` |
| 5 | Bản triển khai có yêu cầu `AUTH_JWT_SECRET` riêng không? | `JwtService` đã bỏ secret mặc định công khai: ngoài profile `dev`/`test`, nếu thiếu hoặc dùng chuỗi mẫu placeholder, ứng dụng dừng khởi tạo ngay (`IllegalStateException`). `compose.yaml` bắt buộc `${AUTH_JWT_SECRET:?AUTH_JWT_SECRET is required}`. Ở `dev`/`test`, nếu để trống sẽ sinh khóa ngẫu nhiên trong RAM kèm cảnh báo WARN. Dữ liệu mẫu demo vẫn giữ bật mặc định (mục 1.1). | `JwtServiceTest` (13), `SecurityProfileConfigTest` (8), `AuthDemoSeedTest` (4) |
| 6 | "Repo gốc" nhắc trong commit `eb79666` ở FE-Driver là repo nào? | Không thể xác minh nguồn từ lịch sử Git hiện có (commit `eb79666` ngày 14/12/2026 chỉ ghi *"đồng bộ từ repo gốc"*). Nhóm ghi nhận đây là tồn đọng lịch sử và từ đợt V4 áp dụng quy trình làm việc qua nhánh riêng kèm merge `--no-ff` có kiểm thử đối chứng. | `git show eb79666` |
| 7 | Thẻ "Doanh thu thực thu" ở Admin FE lấy trường nào, vì sao test cũ không phát hiện lỗi? | Trước V4, `summary-cards.tsx` dùng `report.ticketValue` và `report.tickets` (giá trị vé dự kiến), lệch với bảng đối soát `collectedRevenue`/`collectedTickets` khi có vé chưa thu. Sau V4, thẻ lấy đúng `analytics.collectedRevenue`/`collectedTickets` và hiển thị thêm dòng phụ *"Trong đó vé đã hủy: … chờ hoàn"* khi `cancelledCollectedRevenue > 0`. Bộ test cũ không bắt được vì dữ liệu giả lập chỉ chứa vé đã thu đủ. | FE-Admin: `summary-cards.collected.test.tsx`, `map-report.test.ts`; BE: `RevenueOverviewResponse.AnalyticsBlock` |
| 8 | Nhóm sử dụng công cụ AI hỗ trợ ở phần nào và kiểm chứng lại ra sao? | Nhóm dùng công cụ AI hỗ trợ soạn thảo test, rà tài liệu và nghiên cứu mã nguồn. Mọi thay đổi trước khi hợp nhất đều được thành viên đọc lại và kiểm chứng bằng bộ test tự động (`347/347` lượt ở BE, `1.471/1.471` ca ở 3 FE). Tệp `opencode.json` trong repo FE là cấu hình công cụ, không phải mã chạy sản phẩm. | `README.md`, `docs/testing/evidence.md` |

---

## 3. Kết quả xử lý 45 hạng mục rà soát (`F-01` – `F-45`)

| ID | Trạng thái | Tóm tắt xử lý | Bằng chứng |
|---|---|---|---|
| F-01 | Đã sửa | Chặn khách tự hủy vé đã thu tiền (`409`); admin hủy giữ bản ghi thu; báo cáo cộng mọi khoản thu và tách `cancelledCollectedRevenue`/`cancelledCollectedTickets`. | `BookingCancelRulesIntegrationTests`, `RevenueCancelledCollectedTest`, `RevenueServiceImplTest` |
| F-02 | Đã sửa | Kiểm tra trùng lịch xe/tài xế ở `assign`, `PATCH` và `publish`; khóa đồng thời khi mở bán 2 chuyến `DRAFT`. | `TripAssignmentOverlapIntegrationTests`, `TripPublishConflictIntegrationTests`, `TripPublishIdempotencyTest` |
| F-03 | Đã sửa | `JwtService` fail-fast ngoài `dev`/`test`; `compose.yaml` bắt buộc `AUTH_JWT_SECRET`; giữ dữ liệu mẫu demo bật mặc định. | `JwtServiceTest`, `SecurityProfileConfigTest`, `AuthDemoSeedTest` |
| F-04 | Đã sửa | Thẻ thực thu FE-Admin dùng `collectedRevenue`/`collectedTickets` kèm dòng vé đã hủy chờ hoàn. | `summary-cards.collected.test.tsx`, `RevenueCancelledCollectedTest` |
| F-05 | Đã sửa | Chặn hủy khi chuyến đang chạy/hoàn thành hoặc khách đã lên xe; chặn confirm khi chuyến đã xuất bến/ngừng bán. | `BookingHoldConfirmIntegrationTests`, `BookingCancelEdgeIntegrationTests` |
| F-06 | Đã sửa | Lý do hủy chuyến thiếu/rỗng/vượt 500 ký tự trả `400`; lý do khách vượt 500 ký tự trả `400`. | `TripCancelValidationIntegrationTests`, `BookingCancelRulesIntegrationTests` |
| F-07 | Đã sửa | Chuẩn hóa lỗi `400/404/405/406/415`; log 5xx kèm `requestId` qua `RequestCorrelationFilter`; ẩn PII. | `GlobalExceptionHandlerTest` (15), `RequestCorrelationFilterTest` (6) |
| F-08 | Đã sửa | API công khai ẩn `driverWage`, `assignment`, `assignedBy`; API quản trị giữ nguyên `driverWage`. | `PublicTripResponseSecurityTest` (8), `API_CONTRACT_OPTIMIZED.md` |
| F-09 | Đã sửa (FE-User) | Hiển thị đúng `viewStatus`, đếm ngược thời gian giữ chỗ và thông báo lỗi khi xác nhận quá hạn. | FE-User tests, `BookingHoldConfirmIntegrationTests` |
| F-10 | Đã sửa | Validate SĐT `^\+?[0-9]{9,15}$` trước khi xuống DB; ánh xạ lỗi constraint SĐT về `400`, lỗi lạ về `409` trung tính. | `CreateBookingRequestValidatorTest` (24), `BookingPhoneValidationIntegrationTests` (7) |
| F-11 | Đã sửa | Mở bán lại idempotent giữ nguyên số ghế trống thực tế thay vì đặt lại bằng tổng số ghế. | `TripPublishIdempotencyTest` (6), `TripServiceImplTest` |
| F-12 | Đã sửa | Testcontainers PostgreSQL 16 chạy thật schema, 5 trigger V7 và kiểm thử đồng thời. | 4 lớp `Postgres*` / `PaymentCollectionConcurrencyTests` (16 ca) |
| F-13 | Đã sửa (FE-User) | Bộ E2E Playwright 5 luồng toàn hệ thống: `4/5 PASS`, luồng 2 bỏ qua có chú thích dữ liệu (`PARTIAL`). | `ViVuViet-frontend-user/e2e/` |
| F-14 | Đã sửa | `LoginAttemptService` khóa 15 phút (`429` + `Retry-After: 900`) sau 5 lần đăng nhập sai liên tiếp. | `LoginAttemptServiceTest` (12), `AuthLoginThrottleIntegrationTests` (9) |
| F-15 | Đã sửa (FE-Driver) | Chuẩn hóa biến môi trường `NEXT_PUBLIC_API_BASE_URL`, giữ fallback biến cũ có cảnh báo. | FE-Driver `base-env.test.ts` |
| F-16, F-24, F-35 | Đã sửa | Bổ sung test tự động cho 5 AC trên RTM và cập nhật lại tên class/method. | `docs/REQUIREMENTS_TRACEABILITY.md` |
| F-17 | Đã sửa (FE-User) | Nâng Next.js lên `16.4.5`, ghi nhận kết quả `npm audit` trong `docs/BUILD.md`. | FE-User `docs/BUILD.md` |
| F-18 | Nợ kỹ thuật | Chưa chuyển token từ `localStorage` sang `httpOnly` cookie; ghi nhận kế hoạch ở `docs/ARCHITECTURE.md` §5. | `docs/ARCHITECTURE.md` |
| F-19 | Nợ kỹ thuật | `listCompanyBookings` còn nhiều câu đếm và lọc doanh thu trên RAM; chưa tối ưu trong đợt V4. | `docs/ARCHITECTURE.md` |
| F-20 | Nợ kỹ thuật | `TripServiceImpl` khoảng 915 dòng; cần giữ regression xanh trước khi tách nhỏ ở giai đoạn sau. | `docs/ARCHITECTURE.md` |
| F-21, F-30 | Đã xử lý qua F-12 | Đã kiểm chứng trực tiếp trên PostgreSQL 16 Testcontainers. | Mục F-12 |
| F-22 | Đã sửa (docs) | Tách rõ schema `PublicTripResponse` và `TripResponse` (admin) trong tài liệu API. | `API_CONTRACT_OPTIMIZED.md` |
| F-23 | Đã sửa | Thống nhất chính sách giá gốc chuyến (`TripFarePricingStrategy`), gỡ lớp phụ thu ngày lễ chưa dùng. | `PricingStrategySelectionIntegrationTest` (3) |
| F-25 | Đã chốt phạm vi | Chưa tạo bảng hoàn tiền riêng; đối soát thủ công qua 2 trường `cancelledCollectedRevenue`/`cancelledCollectedTickets`. | `RevenueCancelledCollectedTest`, BR-12 |
| F-26 | Ngoài phạm vi V4 | Kiểm soát trùng lịch ở tầng service kèm test PostgreSQL; chưa thêm exclusion constraint DB. | `TripAssignmentOverlapIntegrationTests` |
| F-27 | Đã sửa | Bổ sung test fail-fast khi thiếu `AUTH_JWT_SECRET` ngoài `dev`/`test`; giữ bật seed data mặc định. | `SecurityProfileConfigTest`, `JwtServiceTest` |
| F-28 | Đã sửa | Tách rõ thông báo lỗi constraint: ghế trùng → `409`, SĐT sai → `400`, lỗi lạ → `409` không lộ tên bảng. | `GlobalExceptionHandlerTest`, `BookingPhoneValidationIntegrationTests` |
| F-29 | Đã sửa | Khóa dòng `PESSIMISTIC_WRITE` khi thu tiền, bắt buộc số tiền khớp `fare_amount`, đảm bảo idempotent. | `PaymentCollectionConcurrencyTests` (4), `DriverServiceImplTest` (14) |
| F-31 | Ghi nhận lịch sử | 3 commit cũ (`88b10e5`, `eb79666`, `fbac8ef`) đi thẳng vào `main`; không viết lại lịch sử Git. | Git log |
| F-32 | Ghi nhận lịch sử | 15 thông điệp commit cũ chưa theo chuẩn; từ V4 áp dụng Conventional Commits. | Git log |
| F-33 | Ghi nhận lịch sử | CI được bổ sung ở giai đoạn sau; hiện cả 4 repo đã có workflow kiểm thử/build. | `.github/workflows/` |
| F-34 | Ghi nhận lịch sử | Không xác minh được nguồn gốc commit `eb79666`; xem mục 2 câu 6. | `git show eb79666` |
| F-36 | Ghi nhận lịch sử | Không sửa các commit tài liệu cũ; tài liệu V4 chốt đúng ngày và số liệu thực đo. | Tài liệu này |
| F-37, F-38 | Đã sửa (docs) | Đã trả lời đủ 8 câu hỏi rà soát và minh bạch việc sử dụng công cụ hỗ trợ tại mục 2. | Tài liệu này |
| F-39 | Đã sửa (docs) | Chốt số liệu thực đo BE: 54 file test / 50 suite / 347 lượt thực thi, 0 lỗi. | `tests/report/execution-report.md` |
| F-40 | Đã sửa (FE-User) | Bỏ kiểu `driverWage`/`cancelledBy` ở phía FE-User nơi BE không trả về. | FE-User `tsc --noEmit` |
| F-41 | Đã sửa | Ghi quy tắc thu đúng giá vé vào BR-17 và tài liệu API; cập nhật kỳ vọng `TC-VAL-05`. | `BACKEND_FEATURES_AND_BUSINESS_RULES.md` |
| F-42 | Đã sửa | Chốt ma trận trạng thái hủy đơn (`409`) tại BR-12 kèm test tự động. | `BookingCancelRulesIntegrationTests` |
| F-43 | Đã sửa | Đồng bộ trạng thái rà soát và ghi chú đổi kỳ vọng `TC-VAL-05`. | Tài liệu này |
| F-44, F-45 | Không cần sửa | Thuộc fixture/mock hoặc nằm ngoài phạm vi rà soát V4. | — |

---

## 4. Nợ kỹ thuật và hạn chế chưa thay đổi

- **Lưu trữ token phía client (`F-18`):** 3 ứng dụng Frontend hiện lưu JWT trong `localStorage`; kế hoạch tiếp theo sẽ chuyển sang `httpOnly` cookie kèm cấu hình CSP.
- **Tối ưu truy vấn & cấu trúc mã (`F-19`, `F-20`):** `listCompanyBookings` và `TripServiceImpl` (~915 dòng) giữ nguyên trong V4 để tránh hồi quy; chỉ refactor khi giữ xanh toàn bộ test.
- **Bộ đếm giới hạn đăng nhập (`F-14`):** `LoginAttemptService` lưu trong bộ nhớ process; khi triển khai nhiều instance cần chuyển sang store dùng chung như Redis.
- **Hoàn tiền thủ công (`F-25`):** Chưa có bảng quản lý giao dịch hoàn tiền; kế toán đối soát qua 2 trường `cancelledCollectedRevenue` và `cancelledCollectedTickets`.
- **Tồn đọng lịch sử Git (`F-31`–`F-34`, `F-36`):** Giữ nguyên lịch sử cũ để bảo toàn tính toàn vẹn; các commit từ V4 tuân thủ nhánh riêng và Conventional Commits.

---

## 5. Tổng kết sau đợt V4 (Backend)

- **11/11** nhóm lỗi trọng điểm (cùng toàn bộ `BUG-012..025` trong `tests/report/bug-report.md`) đã được xử lý và có test tự động khóa hồi quy.
- **17/17** ca từng lỗi đã đạt (`TC-VAL-05` đổi kỳ vọng theo quy tắc thu đúng giá vé).
- **5/5** tiêu chí chấp nhận (AC) trên RTM trước chỉ kiểm thử thủ công nay đã có test tự động.
- **16/16** ca Testcontainers PostgreSQL 16 đạt thực tế, không bỏ qua.
- **45/45** hạng mục rà soát đều có kết luận và phạm vi rõ ràng.
