# Báo Cáo Lỗi (Bug Report — Backend & Integration)

Tổng hợp các lỗi thực tế phát hiện trong quá trình kiểm thử tích hợp trên PostgreSQL 16 và E2E với Frontend, kèm trạng thái khắc phục.

| Mã lỗi | Mức độ | Phân hệ | Mô tả lỗi | Nguyên nhân gốc | Cách khắc phục | Trạng thái |
|---|---|---|---|---|---|---|
| **BUG-001** | High | Repository / PG16 | Lỗi `ERROR: could not determine data type of parameter` / `function upper(bytea) does not exist` khi gọi API lọc với tham số `null` trên PostgreSQL 16 | Hibernate 7 bind tham số `null` chưa ép kiểu trong JPQL (`:param is null or ...`) | Bổ sung `cast(:param as uuid/string/OffsetDateTime)` trong 8 Repository (`Area`, `Trip`, `Booking`, `Ticket`, `Route`, `Vehicle`, `DriverProfile`, `TripDriverAssignment`) | **FIXED & VERIFIED** |
| **BUG-002** | High | Admin FE ↔ Trip API | Tạo chuyến mới từ Admin FE trả về `400 Bad Request` | FE gửi `departureAt` dạng `LocalDateTime` thiếu timezone offset (`+07:00`) trong khi BE yêu cầu `OffsetDateTime` | Bổ sung `formatOffset(d)` trong `map-trip.ts` xuất chuẩn ISO-8601 có offset | **FIXED & VERIFIED** |
| **BUG-003** | Medium | Booking Detail API | Chi tiết đơn đặt vé hiển thị sức chứa xe `0 chỗ` thay vì `9 chỗ` | `BookingServiceImpl` thiếu `.passengerCapacity(vehicle.getPassengerCapacity())` khi dựng `AssignmentDto` | Bổ sung map `passengerCapacity` trong `BookingServiceImpl.java` | **FIXED & VERIFIED** |
| **BUG-004** | Medium | Booking Board KPI | Bộ đếm `totalTicketsToday` cộng cả các vé đã bị hủy (`CANCELLED`) | Query/stream đếm vé hôm nay chưa lọc `status != CANCELLED` | Lọc loại trừ vé `CANCELLED` trong `BookingServiceImpl.java` | **FIXED & VERIFIED** |
| **BUG-005** | Medium | Admin FE ↔ Incident API | Khối xử lý sự cố trong Drawer chi tiết chuyến không hiển thị dù backend trả `activeIncident` | `use-chuyen-detail-drawer.ts` gán cứng `sucoState: null` | Tính `sucoState` động từ `trip.suco` và gắn mutation `/start` & `/resolve` thật | **FIXED & VERIFIED** |
| **BUG-006** | Low | Docker / Windows | Chạy `./mvnw` trong Linux Docker container báo lỗi `\r` (CRLF) khi checkout trên Windows | File `mvnw` mang line-ending CRLF | Thêm bước `sed -i 's/\r$//' mvnw` trong `Dockerfile` & `.github/workflows/backend.yml` | **FIXED & VERIFIED** |
