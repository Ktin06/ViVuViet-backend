# Activity Diagrams (Sơ đồ hoạt động — Backend)

## AD-01: Luồng Đặt vé & Hủy vé (Anti-Double-Booking)

```mermaid
flowchart TD
    Start([Khách chọn chuyến & ghế]) --> ValidateReq{Request hợp lệ<br/>& Chuyến OPEN?}
    ValidateReq -->|Không| Err400([Trả 400 / 409])
    ValidateReq -->|Có| LockSeats["Lock hàng ghế<br/>(SELECT ... FOR UPDATE)"]
    LockSeats --> CheckAvail{Tất cả ghế<br/>AVAILABLE?}
    CheckAvail -->|Không| Err409([Trả 409 SEAT_ALREADY_BOOKED])
    CheckAvail -->|Có| CalcFare["Tính giá qua<br/>FarePricingStrategy"]
    CalcFare --> SaveTx["Lưu Booking + Tickets<br/>Cập nhật TripSeat = BOOKED"]
    SaveTx --> Ok([Trả 201 BookingResponse])

    CancelStart([Khách/Admin yêu cầu Hủy vé]) --> CheckOwner{Đúng chủ đơn<br/>hoặc Admin?}
    CheckOwner -->|Không| Err403([Trả 403 Forbidden])
    CheckOwner -->|Có| CheckState{Đơn chưa hủy<br/>& Chuyến chưa chạy?}
    CheckState -->|Không| ErrState([Trả 409 Invalid State])
    CheckState -->|Có| Release["Đổi Booking/Ticket = CANCELLED<br/>Giải phóng TripSeat = AVAILABLE"]
    Release --> CancelOk([Trả 200 OK])
```

---

## AD-02: Luồng Điều hành chuyến xe & Tài xế thực thi

```mermaid
flowchart TD
    S([Admin tạo chuyến SCHEDULED]) --> Assign["Phân công Xe & Tài xế"]
    Assign --> Conflict{Trùng lịch Xe<br/>hoặc Tài xế?}
    Conflict -->|Có| Reject409([409 Schedule Conflict])
    Conflict -->|Không| Pending["Tạo Assignment PENDING<br/>& Ghi TripHistoryEvent"]
    Pending --> DriverResp{Tài xế phản hồi}
    DriverResp -->|Từ chối| Reassign["Đánh dấu REJECTED<br/>Thông báo Admin phân công lại"]
    DriverResp -->|Chấp nhận| Accepted["Assignment = ACCEPTED"]
    Accepted --> Depart["Tài xế bấm Khởi hành<br/>Trip = IN_PROGRESS"]
    Depart --> Boarding["Đón khách (BOARDED / NO_SHOW)<br/>Thu tiền mặt (TicketCollection)"]
    Boarding --> IncidentCheck{Có sự cố?}
    IncidentCheck -->|Có| ReportInc["Tạo TripIncident (OPEN)<br/>Admin tiếp nhận & xử lý"]
    ReportInc --> Finish
    IncidentCheck -->|Không| Finish["Tài xế bấm Hoàn thành<br/>Trip = COMPLETED"]
    Finish --> End([Kết thúc chuyến])
```

---

## AD-03: Luồng Quản lý Tài khoản Admin Nhà xe (Anti-Lockout)

```mermaid
flowchart TD
    Start([Admin gửi yêu cầu thao tác tài khoản]) --> Action{Loại thao tác?}
    Action -->|Tạo mới| CheckDup{Email/SĐT đã có<br/>trong công ty?}
    CheckDup -->|Có| ErrDup([409 Conflict])
    CheckDup -->|Không| CreateAdmin["Tạo/gắn User + CompanyMember<br/>Gán role ADMIN + Trả mật khẩu tạm"]

    Action -->|Khóa / Vô hiệu hóa| SelfCheck{Tự khóa chính mình<br/>hoặc Admin ACTIVE cuối cùng?}
    SelfCheck -->|Có| ErrLockout([409 CANNOT_LOCK_LAST_ADMIN])
    SelfCheck -->|Không| LockAdmin["Cập nhật status = INACTIVE<br/>Thu hồi toàn bộ auth_sessions"]

    Action -->|Reset mật khẩu| ResetPwd["Cập nhật BCrypt password mới<br/>Thu hồi toàn bộ auth_sessions đang mở"]
```

---

## AD-04: Luồng Đăng nhập, Refresh Token & Đăng xuất Blacklist

```mermaid
flowchart TD
    Start([Người dùng gửi yêu cầu Auth]) --> Flow{Loại thao tác?}

    Flow -->|Đăng nhập| FindUser["Tìm User theo Email/SĐT<br/>Kiểm tra mật khẩu BCrypt"]
    FindUser --> ValidCred{Thông tin đúng &<br/>User ACTIVE?}
    ValidCred -->|Không| Err401([Trả 401 Unauthorized])
    ValidCred -->|Có| IssueToken["Sinh Access Token JWT (jti)<br/>Tạo bản ghi auth_sessions"]
    IssueToken --> LoginOk([Trả 200 TokenResponse])

    Flow -->|Refresh Token| CheckSession{Session tồn tại,<br/>chưa thu hồi & còn hạn?}
    CheckSession -->|Không| ErrRefresh([Trả 401 Invalid Refresh Token])
    CheckSession -->|Có| Rotate["Xoay vòng Refresh Token<br/>Sinh Access Token mới"]
    Rotate --> RefreshOk([Trả 200 TokenResponse])

    Flow -->|Đăng xuất| Blacklist["Thêm jti vào blacklist_tokens<br/>Đánh dấu auth_sessions.revoked_at"]
    Blacklist --> LogoutOk([Trả 200 Logged out])
```

---

## AD-05: Luồng Báo cáo & Xử lý Sự cố chuyến xe (Tài xế → Quản trị)

```mermaid
flowchart TD
    Start([Tài xế phát sinh sự cố trên chuyến]) --> Submit["Gửi POST /me/driver-trips/{tripId}/incidents<br/>(Loại sự cố, mức độ, mô tả)"]
    Submit --> CreateInc["Tạo TripIncident (status = OPEN)<br/>Phát TripStateChangedEvent"]
    CreateInc --> AdminView["Quản trị xem danh sách<br/>GET /bus-companies/{companyId}/incidents"]
    AdminView --> StartHandle["Chọn Bắt đầu xử lý<br/>PATCH .../incidents/{incidentId}/start"]
    StartHandle --> InProgress["Cập nhật status = IN_PROGRESS<br/>Gán handledBy, handlingStartedAt"]
    InProgress --> Fix["Đội vận hành khắc phục thực tế<br/>& cập nhật phương án xử lý"]
    Fix --> Resolve["Chọn Hoàn tất xử lý<br/>PATCH .../incidents/{incidentId}/resolve"]
    Resolve --> Closed["Cập nhật status = RESOLVED<br/>Lưu resolutionAction, resolutionNote & Event"]
    Closed --> End([Đóng sự cố & Lưu vết lịch sử])
```
