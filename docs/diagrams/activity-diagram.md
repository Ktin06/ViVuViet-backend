# Activity Diagrams (Sơ đồ hoạt động — Backend)

## AD-01: Luồng Giữ chỗ 5 phút, Xác nhận & Hủy vé (Anti-Double-Booking)

```mermaid
flowchart TD
    Start(["Khách chọn chuyến & 1..8 ghế"]) --> ValidateReq{"Request hợp lệ,<br/>không trùng seatId?"}
    ValidateReq -->|Không| Err400(["Trả 400 Bad Request"])
    ValidateReq -->|Có| LockTrip["Khóa Trip (PESSIMISTIC_WRITE)<br/>Kiểm tra OPEN & cutoff > now<br/>Chạy expireHolds(tripId, now)"]
    LockTrip --> CheckAvail{"Tất cả ghế chưa có<br/>Ticket HOLDING/CONFIRMED?"}
    CheckAvail -->|Không| Err409(["Trả 409 Conflict"])
    CheckAvail -->|Có| CalcFare["Tính giá qua FarePricingStrategy<br/>Lưu Booking + Tickets (HOLDING, 5 phút)<br/>Bảo vệ thêm bằng uk_tickets_active_seat"]
    CalcFare --> HoldOk(["Trả 200 BookingResponse (HOLDING)"])

    HoldOk --> ConfirmStart(["Khách gọi POST /me/bookings/{id}/confirm"])
    ConfirmStart --> CheckExpired{"hold_expires_at > now?"}
    CheckExpired -->|Không| MarkExp["Cập nhật Booking & Tickets = EXPIRED<br/>(commit noRollbackFor)"] --> ErrExp(["Trả 409 Conflict"])
    CheckExpired -->|Có| MarkConf["Cập nhật Booking & Tickets = CONFIRMED<br/>Ghi confirmed_at = now"] --> ConfOk(["Trả 200 BookingResponse (CONFIRMED)"])

    CancelStart(["Khách/Admin yêu cầu Hủy vé"]) --> CheckOwner{"Đúng chủ đơn hoặc<br/>COMPANY_ADMIN của hãng?"}
    CheckOwner -->|Không| Err403(["Trả 403 / 404"])
    CheckOwner -->|Có| CheckState{"Đơn chưa EXPIRED?<br/>(Admin bắt buộc có reason)"}
    CheckState -->|Không| ErrState(["Trả 400 / 409"])
    CheckState -->|Có| Release["Đổi Booking & Tickets = CANCELLED<br/>(Idempotent nếu đã CANCELLED)<br/>Ghế tự giải phóng trên uk_tickets_active_seat"]
    Release --> CancelOk(["Trả 200 OK"])
```

---

## AD-02: Luồng Điều hành chuyến xe & Tài xế thực thi

```mermaid
flowchart TD
    S(["Admin tạo chuyến DRAFT + CLOSED"]) --> Assign["Phân công Xe & Tài xế PRIMARY"]
    Assign --> Conflict{"Trùng lịch Xe/Tài xế<br/>hoặc đổi xe sai sơ đồ ghế?"}
    Conflict -->|Có| Reject409(["Trả 409 Conflict"])
    Conflict -->|Không| Assigned["Tạo Assignment (status = ASSIGNED)<br/>Ghi Observer TripHistoryEvent"]
    Assigned --> Publish["Admin Publish chuyến<br/>Snapshot trip_seats → SCHEDULED + OPEN"]
    Publish --> DriverResp{"Tài xế phản hồi"}
    DriverResp -->|Từ chối kèm reason| Reassign["Đánh dấu REJECTED<br/>Admin phân công tài xế khác"]
    DriverResp -->|Chấp nhận| Accepted["Assignment = ACCEPTED<br/>(Chuẩn bị: PREPARING → ARRIVED)"]
    Accepted --> Depart["Tài xế bấm Khởi hành<br/>Trip = IN_PROGRESS, sales = CLOSED"]
    Depart --> Boarding["Đón/Trả khách (PICKED_UP / DROPPED_OFF / NO_SHOW)<br/>Thu tiền mặt idempotent (ticket_collections)"]
    Boarding --> IncidentCheck{"Có sự cố dọc đường?"}
    IncidentCheck -->|Có| ReportInc["Tạo TripIncident (status = OPEN)<br/>Admin tiếp nhận & xử lý"]
    ReportInc --> Finish
    IncidentCheck -->|Không| Finish["Tài xế bấm Hoàn thành<br/>Trip = COMPLETED"]
    Finish --> End(["Kết thúc chuyến & Ghi TripHistoryEvent"])
```

---

## AD-03: Luồng Quản lý Tài khoản Admin Nhà xe (Anti-Lockout)

```mermaid
flowchart TD
    Start(["Admin gửi yêu cầu thao tác tài khoản"]) --> Action{"Loại thao tác?"}
    Action -->|Tạo mới| CheckDup{"Email/SĐT đã tồn tại<br/>trong bảng users?"}
    CheckDup -->|Có| ErrDup(["Trả 409 Conflict"])
    CheckDup -->|Không| CreateAdmin["Tạo User + CompanyMember (ACTIVE)<br/>Gán role COMPANY_ADMIN<br/>Trả temporaryPassword 1 lần"]

    Action -->|Khóa / Đình chỉ| SelfCheck{"Tự khóa chính mình<br/>hoặc Admin ACTIVE cuối cùng?"}
    SelfCheck -->|Có| ErrLockout(["Trả 409 Conflict (Anti-Lockout)"])
    SelfCheck -->|Không| LockAdmin["Cập nhật member.status = SUSPENDED<br/>Thu hồi toàn bộ auth_sessions"]

    Action -->|Reset mật khẩu| ResetPwd["Sinh temporaryPassword mới (BCrypt)<br/>Thu hồi toàn bộ auth_sessions đang mở"]
```

---

## AD-04: Luồng Đăng nhập, Refresh Token & Đăng xuất Blacklist

```mermaid
flowchart TD
    Start(["Người dùng gửi yêu cầu Auth"]) --> Flow{"Loại thao tác?"}

    Flow -->|Đăng nhập| FindUser["Tìm User theo Email/SĐT<br/>Kiểm tra mật khẩu BCrypt"]
    FindUser --> ValidCred{"Thông tin đúng?"}
    ValidCred -->|Không| Err401(["Trả 401 Unauthorized"])
    ValidCred -->|Có| CheckActive{"account_status == ACTIVE?"}
    CheckActive -->|Không| Err403(["Trả 403 USER_DEACTIVATE"])
    CheckActive -->|Có| IssueToken["Sinh Access Token JWT & Refresh Token<br/>Lưu SHA-256 hash vào auth_sessions"]
    IssueToken --> LoginOk(["Trả 200 TokenResponse (kèm user + companies[])"])

    Flow -->|Refresh Token| CheckSession{"Session tồn tại,<br/>chưa revoked & còn hạn?"}
    CheckSession -->|Không| ErrRefresh(["Trả 401 INVALID_TOKEN"])
    CheckSession -->|Có| Rotate["Thu hồi session cũ (revoked_at = now)<br/>Phát cặp Access + Refresh Token mới"]
    Rotate --> RefreshOk(["Trả 200 TokenResponse"])

    Flow -->|Đăng xuất| Blacklist["Lưu SHA-256 token_hash vào blacklist_tokens<br/>Đánh dấu auth_sessions.revoked_at = now"]
    Blacklist --> LogoutOk(["Trả 200 OK"])
```

---

## AD-05: Luồng Báo cáo & Xử lý Sự cố chuyến xe (Tài xế → Quản trị)

```mermaid
flowchart TD
    Start(["Tài xế phát sinh sự cố trên chuyến"]) --> Submit["Gửi POST /me/driver-trips/{tripId}/incidents<br/>(incidentType, description)"]
    Submit --> CreateInc["Lưu TripIncident (status = OPEN, opened_at = now)"]
    CreateInc --> AdminView["Quản trị xem danh sách<br/>GET /bus-companies/{companyId}/incidents<br/>hoặc activeIncident trên GET .../trips"]
    AdminView --> StartHandle["Chọn Bắt đầu xử lý<br/>PATCH .../incidents/{incidentId}/start"]
    StartHandle --> CheckOpen{"Sự cố đang OPEN &<br/>assignee là Admin ACTIVE?"}
    CheckOpen -->|Không| ErrStart(["Trả 400 / 409"])
    CheckOpen -->|Có| InProgress["Cập nhật status = IN_PROGRESS<br/>Lưu assigned_to, planned_action, handling_note, started_at"]
    InProgress --> Resolve["Chọn Ghi nhận kết quả & Đóng sự cố<br/>PATCH .../incidents/{incidentId}/resolve"]
    Resolve --> CheckNotClosed{"Sự cố chưa RESOLVED &<br/>đủ actualAction, resolutionNote?"}
    CheckNotClosed -->|Không| ErrResolve(["Trả 400 / 409"])
    CheckNotClosed -->|Có| Closed["Cập nhật status = RESOLVED<br/>Lưu actual_action, resolution_note, resolved_by, resolved_at"]
    Closed --> End(["Đóng sự cố & Tự động giảm openIncidents trên Dashboard"])
```
