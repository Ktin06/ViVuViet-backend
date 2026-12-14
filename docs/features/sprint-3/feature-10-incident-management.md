# Feature 6 (Sprint 3): Xử lý & Đóng Sự cố Chuyến xe cho Admin

- **Sprint:** Sprint 3 (Tính năng nâng cao & Quản trị)
- **Mã công việc:** `3.2`
- **Phụ thuộc:** Feature 2 (`V5`, `V7`), Feature 7 (Tài xế báo sự cố `POST /me/driver-trips/{tripId}/incidents`), Feature 5 Sprint 3 (`GET /bus-companies/{companyId}/admins`)
- **Frontend tích hợp:** `ViVuViet-frontend-admin` (`/chuyen` — badge sự cố, `chuyen-detail-drawer.tsx`, `chuyen-suco-xu-ly-modal.tsx`, `chuyen-suco-ket-qua-modal.tsx`; `/tong-quan` — khối `openIncidents`)

---

## 1. Bối cảnh đối chiếu từ 3 Repo Frontend

Qua rà soát toàn bộ 25 màn hình của 3 repo Frontend (`ViVuViet-frontend-admin`, `ViVuViet-frontend-user`, `ViVuViet-frontend-driver`):
- **Customer FE (`ViVuViet-frontend-user`)** và **Driver FE (`ViVuViet-frontend-driver`)** đã đủ 100% API cần thiết (tài xế đã gửi được sự cố qua `POST /me/driver-trips/{tripId}/incidents`).
- **Admin FE (`ViVuViet-frontend-admin`)** trên màn `/chuyen` đã dựng sẵn giao diện 2 modal **Bắt đầu xử lý sự cố** (`chuyen-suco-xu-ly-modal.tsx`) và **Ghi nhận kết quả & Đóng sự cố** (`chuyen-suco-ket-qua-modal.tsx`), nhưng hiện đang phải dùng bộ nhớ tạm `overrides` và danh sách gõ cứng `NGUOI_XU_LY_OPTIONS` vì Backend còn thiếu luồng xử lý sự cố cho Admin.

---

## 2. Đầu việc Backend cần code

### 2.1. Migration mở rộng bảng `trip_incidents` (giữ chuẩn 4NF)
- Tạo **`V8__extend_trip_incidents_handling.sql`** bổ sung đúng các thuộc tính phụ thuộc trực tiếp vào `trip_incidents.id`:
  - `assigned_to UUID REFERENCES users(id)` — nhân sự/Admin nhận phụ trách xử lý sự cố.
  - `planned_action VARCHAR(255)` — biện pháp dự kiến (`bienPhap`).
  - `handling_note VARCHAR(1000)` — ghi chú điều phối khi tiếp nhận.
  - `started_at TIMESTAMPTZ` — thời điểm chuyển `OPEN → IN_PROGRESS`.
  - `actual_action VARCHAR(255)` — biện pháp thực tế đã thực hiện (`bienPhapThuc`).
  - `resolution_note VARCHAR(2000)` — kết quả xử lý (`ketQua`).
  - `resolved_by UUID REFERENCES users(id)` — người xác nhận đóng sự cố.
- Cập nhật Entity `TripIncident` khớp 100% với `V8` (`ddl-auto=validate`).

### 2.2. Nhúng sự cố vào `TripResponse` & `TripDetailResponse` (0 API thừa)
- Mở rộng `TripResponse` thêm field `activeIncident` (sự cố `OPEN` / `IN_PROGRESS` mới nhất, hoặc sự cố `RESOLVED` gần nhất để FE hiển thị trạng thái).
- Mở rộng `TripDetailResponse` thêm `incidents[]` (toàn bộ lịch sử sự cố của chuyến).
- Batch-load `trip_incidents` theo `tripIds` trong `TripServiceImpl.listCompanyTrips` (1 query `IN`, **không sinh N+1**).

### 2.3. API Admin Xử lý & Đóng Sự cố (`CompanyIncidentController`)
- `GET /bus-companies/{companyId}/incidents` — danh sách sự cố toàn hãng (lọc theo `status`, `tripId`, `type`).
- `PATCH /bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/start` — Admin nhận xử lý (`OPEN → IN_PROGRESS`).
- `PATCH /bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/resolve` — Admin ghi nhận kết quả & đóng sự cố (`IN_PROGRESS → RESOLVED`).

---

## 3. Hợp đồng API

| Method & Path | Mục đích | Request / Response |
|---|---|---|
| `GET /bus-companies/{companyId}/trips` | Danh sách chuyến (tối ưu sẵn) | Mỗi `TripResponse` trả kèm `activeIncident: TripIncidentResponse \| null` (**không gọi thêm API**) |
| `GET /bus-companies/{companyId}/trips/{tripId}` | Chi tiết chuyến (tối ưu sẵn) | `TripDetailResponse` trả kèm `incidents: TripIncidentResponse[]` |
| `PATCH /bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/start` | Bắt đầu xử lý sự cố (`chuyen-suco-xu-ly-modal`) | Body `{ wsRequest: { assignedToUserId, plannedAction, handlingNote? } }` → trả `TripIncidentResponse` |
| `PATCH /bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/resolve` | Ghi nhận kết quả & đóng sự cố (`chuyen-suco-ket-qua-modal`) | Body `{ wsRequest: { actualAction, resolutionNote } }` → trả `TripIncidentResponse` |
| `GET /bus-companies/{companyId}/admins` | Lấy danh sách nhân sự xử lý thay cho `NGUOI_XU_LY_OPTIONS` cứng | Từ Feature 5 Sprint 3 (`3.1`) |

### Cấu trúc `TripIncidentResponse`
```json
{
  "id": "uuid",
  "incidentCode": "INC-1A2B3C4D",
  "tripId": "uuid",
  "tripCode": "HCMDL-001",
  "type": "TRAFFIC",
  "typeLabel": "Kẹt xe / Giao thông",
  "description": "Ùn tắc nhẹ tại trạm thu phí...",
  "status": "IN_PROGRESS",
  "reportedById": "uuid",
  "reportedByName": "Trần Văn Tài",
  "openedAt": "2026-12-10T09:30:00+07:00",
  "assignedToId": "uuid",
  "assignedToName": "Nguyễn Quản Trị",
  "plannedAction": "Điều xe dự phòng",
  "handlingNote": "Đã liên hệ xe trực gần nhất",
  "startedAt": "2026-12-10T09:35:00+07:00",
  "actualAction": null,
  "resolutionNote": null,
  "resolvedById": null,
  "resolvedAt": null
}
```

---

## 4. Quy tắc nghiệp vụ (Business Rules)

1. **Cô lập Multi-Tenant:** Chỉ `COMPANY_ADMIN` của đúng hãng sở hữu `tripId` mới được nhận xử lý và đóng sự cố (`403` nếu khác hãng).
2. **Người nhận xử lý hợp lệ (`assignedToUserId`):** Phải là `company_members` đang `ACTIVE` có role `COMPANY_ADMIN` thuộc cùng `companyId`; không tồn tại hoặc khác hãng → `400 Bad Request`.
3. **Luồng trạng thái chặt (State Machine):**
   - `start`: Chỉ hợp lệ khi `incident.status == OPEN`. Bắt buộc có `assignedToUserId` và `plannedAction` (không rỗng). Chuyển sang `IN_PROGRESS`, ghi `started_at = now`.
   - `resolve`: Chỉ hợp lệ khi `incident.status == IN_PROGRESS` (hoặc cho phép đóng trực tiếp từ `OPEN` nếu xử lý nhanh, nhưng bắt buộc `actualAction` và `resolutionNote` không rỗng). Chuyển sang `RESOLVED`, ghi `resolved_by = currentUser`, `resolved_at = now`.
   - Sự cố đã `RESOLVED` không cho sửa hoặc mở lại (`409 Conflict`).
4. **Đồng bộ Dashboard Tổng quan:** Ngay khi sự cố chuyển `RESOLVED`, khối `openIncidents` trên `GET /bus-companies/{companyId}/dashboard/overview` tự động giảm tương ứng.

---

## 5. User Flow

### `UC-16`: Tiếp nhận, Xử lý & Đóng Sự cố Chuyến xe (`GET .../incidents`, `PATCH .../start`, `PATCH .../resolve`)
- **Happy Path:**
  1. Sau khi tài xế gửi sự cố (`OPEN`, `UC-11`), Admin thấy badge sự cố ngay trên `GET .../trips` (`activeIncident`) và lịch sử `incidents[]` trên chi tiết chuyến (không gọi thêm API).
  2. Admin mở modal Tiếp nhận, chọn nhân sự phụ trách `assignedToUserId` (Admin `ACTIVE` của hãng) và nhập `plannedAction` → gọi `PATCH .../incidents/{id}/start` chuyển `OPEN → IN_PROGRESS`, lưu `started_at = now` (`BR-25`).
  3. Sau khi xử lý xong, Admin nhập `actualAction` và `resolutionNote` → gọi `PATCH .../incidents/{id}/resolve` chuyển `IN_PROGRESS → RESOLVED`, lưu `resolved_by`, `resolved_at = now`; khối `openIncidents` trên Dashboard tự động giảm tương ứng.
- **Edge Cases:**
  - Chọn `assignedToUserId` không tồn tại hoặc không phải `COMPANY_ADMIN` `ACTIVE` thuộc cùng hãng → `400 Bad Request`.
  - Gọi `start` khi sự cố không ở trạng thái `OPEN`, hoặc bỏ trống `plannedAction` → `400`/`409`.
  - Gọi `resolve` nhưng bỏ trống `actualAction` hoặc `resolutionNote` → `400 Bad Request`.
  - Gọi `start` hoặc `resolve` lặp lại trên sự cố đã `RESOLVED` (cố sửa/mở lại) → chặn `409 Conflict`.
  - Admin hãng A thao tác trên sự cố thuộc chuyến của hãng B → `403 Forbidden` (`BR-04`).

---

## 6. Acceptance Criteria

- [ ] Flyway `V8` chạy sạch trên PostgreSQL 16; Hibernate `ddl-auto=validate` pass 100%.
- [ ] `GET /bus-companies/{id}/trips` trả `activeIncident` trên chuyến `HCMDL-001` (sự cố mẫu từ `DemoDataSeeder`).
- [ ] `PATCH .../incidents/{id}/start` chuyển `OPEN → IN_PROGRESS`, lưu đúng `assignedTo` + `plannedAction` + `startedAt`.
- [ ] `PATCH .../incidents/{id}/resolve` chuyển `IN_PROGRESS → RESOLVED`, lưu `actualAction` + `resolutionNote` + `resolvedAt`; gọi lại lần 2 trả `409 Conflict`.
- [ ] Trên `ViVuViet-frontend-admin/chuyen`: xóa hoàn toàn `overrides` tạm cho sự cố và `NGUOI_XU_LY_OPTIONS` cứng; bấm xử lý & đóng sự cố rồi **F5 trình duyệt** vẫn giữ nguyên trạng thái đã lưu trong DB.
