# REVIEW_RESPONSE_V4 — Trả lời 8 câu hỏi review & disposition F-01..F-45

> Người tổng hợp: Đỗ Lê Hoàng (hoang), rà soát phần BE: Phạm Quốc Anh (`anh`) — 2026-12-21.
> Đối chiếu: `.agents/plans/docs-nguoi-khac-review.md` (review 19/12/2026, 358 commit; BE `4591bd8`), `.agents/plans/v4-final/05-fix-toan-bo-loi-review.md` (F-01..F-45).
> Số liệu BE lấy từ `sh ./mvnw -q test` trên `main` @ `9fbf88f` (sau W-ANH-04, trước khi thêm tài liệu này): **54 file test nguồn, 50 suite chạy (Surefire), 327 `@Test`, 347 lượt thực thi, 0 fail/0 error/0 skipped** (log `temp/v4-log/R2-test-be-anh.log`). Mốc so sánh: BE `7430661` (trước work R2 của Anh) có **42 suite / 263 test**; BE `2b847d8` (baseline review) có 141 `@Test`.
> Ghi chú phạm vi: tài liệu này chỉ trả lời phía BE; phần FE (Admin/User/Driver) xem `docs/testing/execution-report.md` của từng repo.

## 0. Ba ghi chú bắt buộc

1. **Seed data KHÔNG phải bug** (chốt chủ dự án 2026-12-21): `DemoDataSeeder` bật mặc định ở mọi môi trường như `origin/main` (`app.seed.demo-data=${APP_SEED_DEMO_DATA:true}`, `compose.yaml` `:-true`, `matchIfMissing=true`); chỉ tắt khi đặt tường minh `APP_SEED_DEMO_DATA=false` (như `application-test.properties`; profile `test` loại seeder bằng `@Profile("!test")`). Phần seed bị tắt nhầm đã khôi phục bằng FIX-SEED `64ba81e`.
2. **Pricing base-fare-only** (chủ dự án chốt 2026-12-21, `ff6a835`): đã bỏ `HolidaySurchargeFareStrategy`; giá vé luôn = `trips.fare_amount` qua duy nhất `TripFarePricingStrategy`. Không có resolver/HOLIDAY, không có `app.pricing.strategy`. `PricingStrategySelectionIntegrationTest` khoá hành vi.
3. **TC-VAL-05 đổi kỳ vọng theo D6**: trước đây cho phép ghi lệch 1.000đ; nay thu tiền bắt buộc `collectedAmount == tickets.fare_amount`, lệch → 409 (loại trừ TC-VAL-05; không sửa test khác). Test: `PaymentCollectionConcurrencyTests`, `DriverServiceImplTest`.

## 1. Trả lời 8 câu hỏi (§8 review)

| # | Câu hỏi | Trả lời | Bằng chứng |
|---:|---|---|---|
| 1 | Khách hủy vé sau khi thu tiền: xử lý thế nào? Vì sao khoản đã thu biến mất? | Baseline `performCancel` không kiểm `ticket_collections` và `RevenueServiceImpl` chỉ gộp collection của vé CONFIRMED → mất khoản đã thu. v4: (a) khách tự hủy đơn đã có collection → **409** (`performCancel`), admin hủy được trước xuất bến → 200, collection giữ nguyên; (b) báo cáo gộp **mọi** collection vào `collectedRevenue`/`collectedTickets` và tách riêng `cancelledCollectedRevenue`/`cancelledCollectedTickets` (BR-26); (c) FE-User hiển thị "Đã hủy · đã thu … chờ hoàn"; (d) chưa tự động hoàn tiền — hoàn tiền thủ công ngoài hệ thống (BR-12, D7, không có bảng refund). | `BookingCancelRulesIntegrationTests` (13), `BookingCancelEdgeIntegrationTests` (11), `RevenueCancelledCollectedTest` (8), `RevenueServiceImplTest` (5) |
| 2 | BR-23 cấm trùng lịch, vì sao 2 chuyến nháp cùng xe/giờ mở bán được? Kiểm ở bước nào? | Conflict query thời gian chỉ tính `SCHEDULED/IN_PROGRESS` nên 2 DRAFT gán được (đúng thiết kế: chuyến nháp chưa chốt lịch). Kiểm tại **assign**, **update giờ**, và **publish** (khi publish chuyến thứ 2 → 409, chuyến 2 vẫn DRAFT). Publish đồng thời 2 DRAFT: khóa `PESSIMISTIC_WRITE` trên Trip + check trong cùng transaction → đúng 1 thành công, 1 nhận 409. Không thêm exclusion constraint DB trong v4 (F-26). | `TripAssignmentOverlapIntegrationTests` (9), `TripPublishConflictIntegrationTests` (1), `TripPublishIdempotencyTest` (6 — gồm case concurrent) |
| 3 | AC-14.1.2, AC-06.2.2, AC-10.1.3 (và AC-07.1.2, AC-06.1.2) PASS dựa trên test nào? | Trước v4 chỉ test tay/không có test. v4 đã có test tự động: AC-14.1.2 → `TripAssignmentOverlapIntegrationTests`; AC-06.2.2 & AC-07.1.2 → `BookingHoldConfirmIntegrationTests` (11); AC-10.1.3 → `TripDepartureRulesIntegrationTests` (5); AC-06.1.2 → `PostgresSchemaIntegrationTest` + `TripPublishIdempotencyTest`/`PostgresConcurrencyIntegrationTest`. RTM cập nhật tên class + method. | `docs/REQUIREMENTS_TRACEABILITY.md`, các class trên |
| 4 | Test chạy H2 tắt Flyway — kiểm unique index & 5 trigger bằng cách nào? | Thêm Testcontainers PostgreSQL 16 thật (Docker, Flyway V1..V8 chạy, `ddl-auto=validate`): `PostgresSchemaIntegrationTest` (4), `PostgresTriggerIntegrationTest` (7 — từng trigger V7), `PostgresConcurrencyIntegrationTest` (1 — 2 thread cùng ghế chỉ 1 commit), `PaymentCollectionConcurrencyTests` (4 — thu tiền đồng thời). Docker off → test skip rõ ràng và RTM ghi PARTIAL (không PASS suông). | 4 class PG ở `src/test/java/.../integration/` |
| 5 | Bản deploy có `AUTH_JWT_SECRET` riêng không? Vì sao không để app dừng khi thiếu khóa? | `JwtService` bỏ default secret: ngoài `dev`/`test` thiếu/placeholder → `IllegalStateException` khi khởi tạo (app không lên); `compose.yaml` dùng `${AUTH_JWT_SECRET:?AUTH_JWT_SECRET is required}`; `.env.example` hướng dẫn `openssl rand -base64 48`; `dev`/`test` → khóa ephemeral + WARN. Seed data vẫn bật mặc định mọi môi trường (không phải bug, xem §0.1). | `JwtServiceTest` (13), `SecurityProfileConfigTest` (8), `AuthDemoSeedTest` (4) |
| 6 | "Repo gốc" trong `eb79666` là repo nào, ai viết? | **Không xác minh được** từ lịch sử Git hiện có (commit chỉ ghi "đồng bộ từ repo gốc", tác giả Ha Duc Duy 14/12, 169 file +10.316/−4.336). Nhóm ghi nhận là nợ lịch sử, không tuyên bố quá mức; từ v4 mọi commit qua nhánh + merge `--no-ff`, có test/evidence và COMMIT.MD sinh tự động. | `git show eb79666`, `docs/testing/evidence.md` |
| 7 | Thẻ "Doanh thu thực thu" lấy số nào? Vì sao 581 test admin không bắt được? | Baseline `summary-cards.tsx` dùng `report.ticketValue` (tổng giá trị vé dự kiến) và `report.tickets`, trong khi bảng đối soát dùng `collectedRevenue`/`collectedTickets` → lệch khi có vé chưa thu. v4: thẻ dùng `analytics.collectedRevenue`/`collectedTickets`, có dòng phụ "Trong đó vé đã hủy: … chờ hoàn" khi `cancelledCollectedRevenue > 0`. Test admin cũ không bắt được vì fixture chỉ có vé đã thu đủ (không có vé chưa thu/đã hủy). | FE-Admin: `summary-cards.collected.test.tsx`, `map-report.test.ts`; BE: 2 field mới trong `RevenueOverviewResponse.AnalyticsBlock` |
| 8 | Dùng AI ở phần nào, kiểm tra lại thế nào? | Nhóm dùng công cụ AI (Claude/opencode) hỗ trợ viết test, rà tài liệu và một phần code study; **mọi kết quả được thành viên rà soát, viết/đọc lại và kiểm chứng bằng test tự động** (347/347 lượt test BE xanh trên main sau R2, log `temp/v4-log/R2-test-be-*.log`). File `opencode.json` trong repo FE là cấu hình công cụ, không phải mã sản phẩm — giữ nguyên, không phải lỗi. Khai báo AI theo yêu cầu môn học xem README từng repo. | `README.md`, `docs/testing/evidence.md` |

## 2. Bảng disposition F-01..F-45

| ID | Disposition | Việc v4 đã làm / lý do | Bằng chứng (BE trừ khi ghi rõ) |
|---|---|---|---|
| F-01 | **Fixed** | Khách hủy sau thu → 409; admin hủy giữ collection; báo cáo thực thu gồm mọi collection + tách `cancelledCollectedRevenue/Tickets`; BR-12/BR-26; FE-User hiển thị "đã thu — chờ hoàn" | `BookingCancelRulesIntegrationTests`, `RevenueCancelledCollectedTest`, `RevenueServiceImplTest` |
| F-02 | **Fixed + test** | Assign/update/publish kiểm conflict; concurrent publish 1 OK 1 409 | `TripAssignmentOverlapIntegrationTests`, `TripPublishConflictIntegrationTests`, `TripPublishIdempotencyTest#case08` |
| F-03 | **Fixed** (seed là thiết kế, không phải bug) | JWT fail-fast ngoài dev/test; compose `${AUTH_JWT_SECRET:?}`; seed giữ bật mặc định (`64ba81e`) | `JwtServiceTest`, `SecurityProfileConfigTest`, `AuthDemoSeedTest` |
| F-04 | **Fixed** | FE-Admin dùng `collectedRevenue/collectedTickets` + dòng "vé đã hủy chờ hoàn"; BE trả 2 field mới; API doc cập nhật | FE-Admin tests; `RevenueCancelledCollectedTest` |
| F-05 | **Fixed + test** | Chặn hủy khi chuyến IN_PROGRESS/COMPLETED/đã xuất bến, vé PICKED_UP/DROPPED_OFF; confirm kiểm SCHEDULED+OPEN+actualDepartureAt+holdExpiresAt | `BookingHoldConfirmIntegrationTests` (11), `BookingCancelEdgeIntegrationTests` |
| F-06 | **Fixed + test** | Hủy chuyến thiếu body/`{}`/blank/501 ký tự → 400; lý do khách 501 → 400 (không phải 409); 500 → 200; null → mặc định "Khách hàng tự hủy" | `TripCancelValidationIntegrationTests` (10), `BookingCancelRulesIntegrationTests` case 09–11 |
| F-07 | **Fixed** | Map 400/404/405/415/406; log 5xx có `requestId` qua `RequestCorrelationFilter`; sanitize PII; 4xx không log stack ERROR | `GlobalExceptionHandlerTest` (15), `RequestCorrelationFilterTest` (6) |
| F-08 | **Fixed + test + docs** | Public trip ẩn `driverWage` (và `assignment`/`assignedBy`); admin vẫn có `driverWage`; bảng đối chiếu trong API contract | `PublicTripResponseSecurityTest` (8), `API_CONTRACT_OPTIMIZED.md` |
| F-09 | **Fixed (FE-User)** | FE-User dùng `viewStatus`/countdown/`actionError`; BE đã trả `viewStatus`, EXPIRED + 409 khi confirm quá hạn | FE-User tests; `BookingHoldConfirmIntegrationTests#confirmAfterHoldExpired…` |
| F-10 | **Fixed** | Validate SĐT `@Pattern ^\+?[0-9]{9,15}$` trước DB; map constraint phone → 400, constraint lạ → 409 không nhắc ghế | `CreateBookingRequestValidatorTest` (24), `BookingPhoneValidationIntegrationTests` (7) |
| F-11 | **Fixed + test** | Publish lần 2 giữ `availableSeats` theo live seats (không reset về totalSeats); cancel 1 vé/hold hết hạn mở ghế | `TripPublishIdempotencyTest` (6), `TripServiceImplTest` |
| F-12 | **Fixed (Testcontainers)** | PostgreSQL 16 thật qua Testcontainers: schema + trigger + concurrency; Docker off → skip rõ ràng, RTM PARTIAL | `PostgresSchemaIntegrationTest` (4), `PostgresTriggerIntegrationTest` (7), `PostgresConcurrencyIntegrationTest` (1) |
| F-13 | **Fixed (FE-User)** | Playwright smoke 5 luồng; không đủ môi trường → E2E_PARTIAL, RTM ghi PARTIAL | FE-User `e2e/` |
| F-14 | **Fixed** | `LoginAttemptService` (5 lần/15' theo identifier+IP → khóa 15' → 429 `TOO_MANY_REQUESTS` code 7 + `Retry-After: 900`); reset khi đúng; không đếm register/refresh; không log mật khẩu | `LoginAttemptServiceTest` (12), `AuthLoginThrottleIntegrationTests` (9), `AuthServiceImplTest` (14) |
| F-15 | **Fixed (FE-Driver)** | Chuẩn hóa `NEXT_PUBLIC_API_BASE_URL`, fallback biến cũ có cảnh báo | FE-Driver tests |
| F-16, F-24, F-35 | **Fixed** | 5 AC RTM có test thật + cập nhật RTM tên class/method | `docs/REQUIREMENTS_TRACEABILITY.md` |
| F-17 | **Fixed (FE-User)** | Next 16.4.5, `npm audit` ghi rõ kết quả | FE-User `docs/BUILD.md` |
| F-18 | **Accepted — tech-debt** | Không đổi kiến trúc auth trong v4 (token localStorage, JWT tự viết); giảm thiểu security headers; ghi residual risk + kế hoạch httpOnly cookie vào ARCHITECTURE | `docs/ARCHITECTURE.md` §5 |
| F-19 | **Accepted — tech-debt** | `listCompanyBookings` 7 count query + lọc doanh thu trong Java; chưa có benchmark lỗi → không refactor v4, ghi tech-debt | `docs/ARCHITECTURE.md` §5 |
| F-20 | **Accepted — tech-debt** | `TripServiceImpl` ~915 dòng/17 phụ thuộc, lặp map response; không refactor v4; yêu cầu regression test xanh trước khi tách | `docs/ARCHITECTURE.md` §5 |
| F-21 | **Resolved qua F-12** | Đã có PostgreSQL Testcontainers thật | F-12 |
| F-22 | **Fixed (docs)** | API contract tách bảng `PublicTripResponse` (không `driverWage`/`assignedBy`) vs `TripResponse` admin (có `driverWage`) | `API_CONTRACT_OPTIMIZED.md` |
| F-23 | **Fixed — phương án docs base-fare-only** | Chủ dự án chốt bỏ `HolidaySurchargeFareStrategy`; giá vé luôn = `trips.fare_amount`; đã xóa class + docs liệt kê 2 chiến lược; test khoá 1 bean `TripFarePricingStrategy` | `ff6a835`, `PricingStrategySelectionIntegrationTest` (3), `docs/ARCHITECTURE.md` §4 |
| F-25 | **Accepted — quyết định D7** | Không tạo bảng refund; 2 field báo cáo + BR-12 (hoàn tiền thủ công) + UI "chờ hoàn" | `RevenueCancelledCollectedTest`, BR-12a |
| F-26 | **Accepted — ngoài phạm vi v4** | Giữ kiểm tra overlap ở service + PostgreSQL test; không thêm exclusion constraint DB | `TripAssignmentOverlapIntegrationTests`, `PostgresSchemaIntegrationTest` |
| F-27 | **Fixed** | Test fail-fast secret (prod thiếu secret → context fail; dev → ephemeral); **không** tắt seed data | `SecurityProfileConfigTest`, `JwtServiceTest` |
| F-28 | **Fixed** | Mapping constraint chi tiết: ghế → 409 message ghế; phone → 400; lạ → 409 chung không nhắc ghế/không leak tên bảng | `GlobalExceptionHandlerTest`, `BookingPhoneValidationIntegrationTests` |
| F-29 | **Fixed** | `findByIdAndTripIdForUpdate` (PESSIMISTIC_WRITE) + bắt buộc `amount == fareAmount` (D6) + idempotent + bắt DataIntegrity → 409; BR-17 cập nhật | `PaymentCollectionConcurrencyTests` (4), `DriverServiceImplTest` (14) |
| F-30 | **Resolved qua F-12** | Concurrency chạy trên PostgreSQL Testcontainers | `PostgresConcurrencyIntegrationTest` |
| F-31 | **Historical — không sửa lịch sử** | 3 commit sửa code vào thẳng main (88b10e5, eb79666, fbac8ef); từ v4 mọi commit qua nhánh + merge `--no-ff` | Git log v4 |
| F-32 | **Historical — không viết lại lịch sử** | 15 commit message tạm được/sai loại; commit v4 theo Conventional Commits, COMMIT.MD sinh tự động | `COMMIT.MD` |
| F-33 | **Historical — ghi nhận** | CI thêm muộn; v4 có CI chạy test/build mọi repo | `.github/workflows/` |
| F-34 | **Historical — không xác minh được nguồn** | `eb79666` "đồng bộ từ repo gốc" không có nguồn rõ; không tuyên bố quá mức; v4 mọi commit có evidence | §1 câu 6 |
| F-36 | **Historical — không sửa commit cũ** | Đánh số/ghi chú sai trong docs cũ: docs v4 ghi ngày + commit thật sau khi làm | file này |
| F-37 | **Fixed** | 8 câu hỏi review đã trả lời ở §1 | file này |
| F-38 | **Fixed (docs)** | Ghi minh bạch dùng AI hỗ trợ + cách kiểm chứng; giữ file cấu hình công cụ, không phải lỗi | §1 câu 8 |
| F-39 | **Fixed (docs)** | Số test thật sau v4: BE 54 file test / 50 suite / 327 `@Test` / 347 lượt, 0 fail; trước v4 141 `@Test` | log `R2-test-be-anh.log` |
| F-40 | **Fixed (FE-User)** | Bỏ type `driverWage`/`cancelledBy` khỏi FE-User nơi BE không trả; `tsc` xanh | FE-User |
| F-41 | **Fixed (docs + test)** | Ghi quyết định D6 vào BR-17 + API contract + test; TC-VAL-05 đổi kỳ vọng | `BACKEND_FEATURES_AND_BUSINESS_RULES.md` BR-17 |
| F-42 | **Fixed (docs + test)** | Chốt hành vi 409 trong BR-12a (bảng trạng thái) + test | `BACKEND_FEATURES_AND_BUSINESS_RULES.md` BR-12a, `BookingCancelRulesIntegrationTests` |
| F-43 | **Fixed** | Cập nhật khối trạng thái review sau R5 (trong `.agents/plans/docs-nguoi-khac-review.md`), ghi TC-VAL-05 đổi kỳ vọng | docs review |
| F-44 | **No action** | Fixture/mock/setup không phải lỗi | — |
| F-45 | **No action** | Ngoài phạm vi review | — |

## 3. Tech-debt & historical (không tuyên bố đã sửa)

- **F-18**: token lưu localStorage ở 3 FE, JWT tự viết — residual risk, kế hoạch httpOnly cookie + CSP ở phase sau (`docs/ARCHITECTURE.md` §5).
- **F-19 / F-20**: hiệu năng `listCompanyBookings`, kích thước `TripServiceImpl` — tech-debt, không refactor v4.
- **F-31..F-34, F-36**: lịch sử Git/CI/commit message — không sửa lịch sử; quy trình mới áp dụng từ v4.
- **F-37 / F-38**: trả lời 8 câu hỏi + minh bạch AI usage (mục §1); **F-39**: số liệu test đo thật; **F-43**: cập nhật khối trạng thái review.

## 4. Tổng kết mức độ đóng sau v4 (BE)

- 11/11 BUG (BUG-01..11) có fix hoặc chứng minh đã fix + test tự động (tên class ở §2).
- 17/17 ca Fail giờ PASS, trừ TC-VAL-05 đổi kỳ vọng theo D6 có ghi chú.
- 5/5 AC RTM trước chỉ test tay đã có test tự động.
- F-12/F-13 có kết quả thực tế (PASS hoặc PARTIAL có evidence).
- Không còn mục nào trạng thái "mở" mà thiếu disposition; các mục không sửa đều ghi rõ accepted/tech-debt/historical.
