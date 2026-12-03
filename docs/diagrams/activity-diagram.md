# Activity Diagrams (Sơ đồ hoạt động — Backend)

## AD-01: Luồng Đặt vé & Hủy vé (Anti-Double-Booking)

```mermaid
flowchart TD
    Start([Khách chọn chuyến & ghế]) --> ValidateReq{Request hợp lệ\n& Chuyến OPEN?}
    ValidateReq -->|Không| Err400([Trả 400 / 409])
    ValidateReq -->|Có| LockSeats["Lock hàng ghế\n(SELECT ... FOR UPDATE)"]
    LockSeats --> CheckAvail{Tất cả ghế\nAVAILABLE?}
    CheckAvail -->|Không| Err409([Trả 409 SEAT_ALREADY_BOOKED])
    CheckAvail -->|Có| CalcFare["Tính giá qua\nFarePricingStrategy"]
    CalcFare --> SaveTx["Lưu Booking + Tickets\nCập nhật TripSeat = BOOKED"]
    SaveTx --> Ok([Trả 201 BookingResponse])

    CancelStart([Khách/Admin yêu cầu Hủy vé]) --> CheckOwner{Đúng chủ đơn\nhoặc Admin?}
    CheckOwner -->|Không| Err403([Trả 403 Forbidden])
    CheckOwner -->|Có| CheckState{Đơn chưa hủy\n& Chuyến chưa chạy?}
    CheckState -->|Không| ErrState([Trả 409 Invalid State])
    CheckState -->|Có| Release["Đổi Booking/Ticket = CANCELLED\nGiải phóng TripSeat = AVAILABLE"]
    Release --> CancelOk([Trả 200 OK])
```

---

## AD-02: Luồng Điều hành chuyến xe & Tài xế thực thi

```mermaid
flowchart TD
    S([Admin tạo chuyến SCHEDULED]) --> Assign["Phân công Xe & Tài xế"]
    Assign --> Conflict{Trùng lịch Xe\nhoặc Tài xế?}
    Conflict -->|Có| Reject409([409 Schedule Conflict])
    Conflict -->|Không| Pending["Tạo Assignment PENDING\n& Ghi TripHistoryEvent"]
    Pending --> DriverResp{Tài xế phản hồi}
    DriverResp -->|Từ chối| Reassign["Đánh dấu REJECTED\nThông báo Admin phân công lại"]
    DriverResp -->|Chấp nhận| Accepted["Assignment = ACCEPTED"]
    Accepted --> Depart["Tài xế bấm Khởi hành\nTrip = IN_PROGRESS"]
    Depart --> Boarding["Đón khách (BOARDED / NO_SHOW)\nThu tiền mặt (TicketCollection)"]
    Boarding --> IncidentCheck{Có sự cố?}
    IncidentCheck -->|Có| ReportInc["Tạo TripIncident (OPEN)\nAdmin tiếp nhận & xử lý"]
    ReportInc --> Finish
    IncidentCheck -->|Không| Finish["Tài xế bấm Hoàn thành\nTrip = COMPLETED"]
    Finish --> End([Kết thúc chuyến])
```

---

## AD-03: Luồng Quản lý Tài khoản Admin Nhà xe (Anti-Lockout)

```mermaid
flowchart TD
    Start([Admin gửi yêu cầu thao tác tài khoản]) --> Action{Loại thao tác?}
    Action -->|Tạo mới| CheckDup{Email/SĐT đã có\ntrong công ty?}
    CheckDup -->|Có| ErrDup([409 Conflict])
    CheckDup -->|Không| CreateAdmin["Tạo/gắn User + CompanyMember\nGán role ADMIN + Trả mật khẩu tạm"]

    Action -->|Khóa / Vô hiệu hóa| SelfCheck{Tự khóa chính mình\nhoặc Admin ACTIVE cuối cùng?}
    SelfCheck -->|Có| ErrLockout([409 CANNOT_LOCK_LAST_ADMIN])
    SelfCheck -->|Không| LockAdmin["Cập nhật status = INACTIVE\nThu hồi toàn bộ auth_sessions"]

    Action -->|Reset mật khẩu| ResetPwd["Cập nhật BCrypt password mới\nThu hồi toàn bộ auth_sessions đang mở"]
```
