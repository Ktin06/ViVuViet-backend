# Use Case Diagrams (Sơ đồ Ca sử dụng — ViVuViet)

Tài liệu mô tả đầy đủ các ca sử dụng (Use Cases) của hệ thống đặt vé & điều hành xe khách liên tỉnh **ViVuViet** theo 4 nhóm tác nhân (**Public**, **Customer**, **Driver**, **Company Admin**) phục vụ 3 cổng ứng dụng (`ViVuViet-frontend-user`, `ViVuViet-frontend-admin`, `ViVuViet-frontend-driver`).

---

## UC-01: Sơ đồ Use Case Tổng quan Toàn hệ thống

```mermaid
flowchart LR
    Public(["Khách vãng lai<br/>(Public)"])
    Customer(["Khách hàng<br/>(CUSTOMER)"])
    Driver(["Tài xế<br/>(DRIVER)"])
    Admin(["Quản trị Nhà xe<br/>(COMPANY_ADMIN)"])

    subgraph Sys["Hệ thống Đặt vé & Điều hành Xe khách ViVuViet"]
        direction TB
        subgraph Row1[" "]
            direction LR
            subgraph AuthPkg["1. Xác thực & Hồ sơ"]
                direction TB
                UC_REG(["UC01: Đăng ký tài khoản"])
                UC_LOGIN(["UC02: Đăng nhập / Refresh /<br/>Đăng xuất Blacklist"])
                UC_PROFILE(["UC03: Quản lý hồ sơ cá nhân"])
            end

            subgraph CustPkg["2. Tìm chuyến & Đặt vé (Customer)"]
                direction TB
                UC_SEARCH(["UC04: Tra cứu khu vực &<br/>Tìm kiếm chuyến xe"])
                UC_SEAT(["UC05: Xem chi tiết chuyến &<br/>Sơ đồ ghế thời gian thực"])
                UC_BOOK(["UC06: Giữ ghế & Đặt vé<br/>(Anti-Double-Booking)"])
                UC_MYBOOK(["UC07: Xem lịch sử đặt vé &<br/>Hủy vé"])
            end
        end

        subgraph Row2[" "]
            direction LR
            subgraph DriverPkg["3. Tác nghiệp Tài xế (Driver)"]
                direction TB
                UC_DTRIP(["UC08: Xem lịch chạy &<br/>Thông tin xe được giao"])
                UC_DACC(["UC09: Chấp nhận / Từ chối<br/>phân công chuyến"])
                UC_DEXEC(["UC10: Khởi hành, Đón khách,<br/>Thu tiền & Hoàn thành chuyến"])
                UC_DINC(["UC11: Báo cáo sự cố chuyến xe"])
            end

            subgraph AdminPkg["4. Quản trị & Điều hành (Admin)"]
                direction TB
                UC_ROUTE(["UC12: Quản lý Tuyến đường & Chuyến xe"])
                UC_FLEET(["UC13: Quản lý Xe, Sơ đồ ghế, Giấy tờ & Tài xế"])
                UC_DISP(["UC14: Phân công Xe & Tài xế (Chống trùng lịch)"])
                UC_BOARD(["UC15: Quản lý Đơn đặt 7 tab & Khách hàng"])
                UC_INC(["UC16: Tiếp nhận & Xử lý Sự cố chuyến xe"])
                UC_STAT(["UC17: Xem Dashboard & Đối soát Doanh thu"])
                UC_ADMIN(["UC18: Quản lý Tài khoản Admin (Anti-Lockout)"])
            end
        end
    end

    Public --> UC_REG
    Public --> UC_LOGIN
    Public --> UC_SEARCH
    Public --> UC_SEAT

    Customer --> UC_LOGIN
    Customer --> UC_PROFILE
    Customer --> UC_SEARCH
    Customer --> UC_SEAT
    Customer --> UC_BOOK
    Customer --> UC_MYBOOK

    Driver --> UC_LOGIN
    Driver --> UC_PROFILE
    Driver --> UC_DTRIP
    Driver --> UC_DACC
    Driver --> UC_DEXEC
    Driver --> UC_DINC

    Admin --> UC_LOGIN
    Admin --> UC_PROFILE
    Admin --> UC_ROUTE
    Admin --> UC_FLEET
    Admin --> UC_DISP
    Admin --> UC_BOARD
    Admin --> UC_INC
    Admin --> UC_STAT
    Admin --> UC_ADMIN
```

---

## UC-02: Chi tiết Phân hệ Khách hàng & Đặt vé (`ViVuViet-frontend-user`)

```mermaid
flowchart LR
    Customer(["Khách hàng<br/>(CUSTOMER)"])

    subgraph BookingSys["Phân hệ Khách hàng & Đặt vé"]
        UC_SEARCH(("Tìm chuyến theo điểm đi,<br/>điểm đến & ngày"))
        UC_DETAIL(("Xem chi tiết chuyến &<br/>trạng thái ghế trống"))
        UC_HOLD(("Chọn ghế & Tạo đơn giữ chỗ<br/>(5 phút)"))
        UC_LOCK(("Khóa ghế Pessimistic Lock &<br/>Kiểm tra Partial Unique Index"))
        UC_PRICE(("Tính giá vé qua<br/>FarePricingStrategy"))
        UC_CONFIRM(("Xác nhận đặt vé"))
        UC_CANCEL(("Hủy đơn đặt vé &<br/>Giải phóng ghế"))
        UC_HISTORY(("Xem danh sách chuyến của tôi"))

        UC_HOLD -.->|"«include»"| UC_LOCK
        UC_HOLD -.->|"«include»"| UC_PRICE
        UC_CONFIRM -.->|"«extend»"| UC_HOLD
        UC_CANCEL -.->|"«extend»"| UC_HISTORY
    end

    Customer --> UC_SEARCH
    Customer --> UC_DETAIL
    Customer --> UC_HOLD
    Customer --> UC_CONFIRM
    Customer --> UC_HISTORY
    Customer --> UC_CANCEL
```

---

## UC-03: Chi tiết Phân hệ Quản trị Nhà xe (`ViVuViet-frontend-admin`)

```mermaid
flowchart LR
    Admin(["Quản trị Nhà xe<br/>(COMPANY_ADMIN)"])

    subgraph AdminSys["Phân hệ Quản trị & Điều hành Nhà xe"]
        UC_DASH(("Xem Dashboard 1-API<br/>(KPI + Thống kê tài khoản)"))
        UC_REV(("Xem Doanh thu theo ngày &<br/>Đối soát theo tuyến"))
        UC_ROUTE(("CRUD Tuyến đường"))
        UC_TRIP(("CRUD Chuyến xe &<br/>Xuất bản / Hủy chuyến"))
        UC_OBS(("Ghi nhật ký trạng thái<br/>(Observer TripHistoryEvent)"))
        UC_ASSIGN(("Phân công Xe & Tài xế"))
        UC_CONFLICT(("Kiểm tra trùng lịch &<br/>Trigger cùng nhà xe"))
        UC_VEH(("CRUD Xe, Cấu hình Sơ đồ ghế &<br/>4 loại Giấy tờ xe"))
        UC_DRV(("CRUD Tài xế, Khóa/Mở &<br/>Reset mật khẩu"))
        UC_BOOK(("Quản lý Đơn đặt 7 tab Strategy &<br/>Hủy đơn / Xem Khách hàng"))
        UC_INC(("Xử lý Sự cố<br/>(OPEN → IN_PROGRESS → RESOLVED)"))
        UC_ADM(("CRUD Tài khoản Admin &<br/>Kiểm tra Anti-Lockout"))

        UC_TRIP -.->|"«include»"| UC_OBS
        UC_ASSIGN -.->|"«include»"| UC_CONFLICT
        UC_ASSIGN -.->|"«include»"| UC_OBS
    end

    Admin --> UC_DASH
    Admin --> UC_REV
    Admin --> UC_ROUTE
    Admin --> UC_TRIP
    Admin --> UC_ASSIGN
    Admin --> UC_VEH
    Admin --> UC_DRV
    Admin --> UC_BOOK
    Admin --> UC_INC
    Admin --> UC_ADM
```

---

## UC-04: Chi tiết Phân hệ Ứng dụng Tài xế (`ViVuViet-frontend-driver`)

```mermaid
flowchart LR
    Driver(["Tài xế<br/>(DRIVER)"])

    subgraph DriverSys["Phân hệ Tác nghiệp Tài xế"]
        UC_LIST(("Xem danh sách chuyến được phân<br/>(/me/driver-trips)"))
        UC_VEH(("Xem thông tin & giấy tờ xe<br/>(/me/driver-vehicle)"))
        UC_RESP(("Chấp nhận / Từ chối chuyến"))
        UC_START(("Khởi hành chuyến<br/>(SCHEDULED → IN_PROGRESS)"))
        UC_BOARD(("Điểm danh đón/trả khách<br/>(PICKED_UP / DROPPED_OFF / NO_SHOW)"))
        UC_PAY(("Thu tiền mặt trên xe<br/>(Idempotent TicketCollection)"))
        UC_INC(("Báo cáo sự cố dọc đường<br/>(Tạo TripIncident OPEN)"))
        UC_DONE(("Hoàn thành chuyến<br/>(IN_PROGRESS → COMPLETED)"))
        UC_HIST(("Tự động ghi TripHistoryEvent<br/>(Observer)"))

        UC_START -.->|"«include»"| UC_HIST
        UC_DONE -.->|"«include»"| UC_HIST
        UC_PAY -.->|"«extend»"| UC_BOARD
        UC_INC -.->|"«extend»"| UC_START
    end

    Driver --> UC_LIST
    Driver --> UC_VEH
    Driver --> UC_RESP
    Driver --> UC_START
    Driver --> UC_BOARD
    Driver --> UC_PAY
    Driver --> UC_INC
    Driver --> UC_DONE
```

---

## Bảng ánh xạ Use Case ↔ Tác nhân ↔ API Endpoints ↔ Feature

| Mã UC | Nhóm chức năng | Tác nhân chính | Endpoint tiêu biểu | Feature / Sprint |
|---|---|---|---|---|
| **UC01–UC03** | Đăng ký, Đăng nhập JWT, Refresh, Logout Blacklist, Hồ sơ | Public, Customer, Driver, Admin | `POST /auth/{register,login,refresh,logout}`, `GET/PATCH /me/profile` | F3 (Sprint 1) |
| **UC04–UC05** | Tra cứu Khu vực, Tìm chuyến công khai, Xem sơ đồ ghế | Public, Customer | `GET /areas`, `GET /trips/**` | F4 (Sprint 1) |
| **UC06–UC07** | Giữ ghế 5p chống Double-Booking, Xác nhận, Hủy vé | Customer | `POST/GET /me/bookings/**`, `POST /me/bookings/{id}/{confirm,cancel}` | F6 (Sprint 2) |
| **UC08–UC11** | Lịch chạy, Thông tin xe, Nhận/Khởi hành/Đón khách/Thu tiền/Báo sự cố | Driver | `GET/POST/PATCH /me/driver-trips/**`, `GET /me/driver-vehicle` | F7 (Sprint 2) |
| **UC12–UC14** | CRUD Tuyến, Chuyến, Xe/Sơ đồ ghế/Giấy tờ, Tài xế & Phân công | Company Admin | `/bus-companies/{companyId}/{routes,trips,vehicles,drivers}/**` | F4 (S1), F7 (S2) |
| **UC15** | Quản lý Đơn đặt 7 tab Strategy & Danh sách Khách hàng | Company Admin | `/bus-companies/{companyId}/{bookings,customers}/**` | F6 (Sprint 2) |
| **UC16** | Tiếp nhận & Xử lý Sự cố chuyến xe (`OPEN → IN_PROGRESS → RESOLVED`) | Company Admin | `/bus-companies/{companyId}/incidents`, `/bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/{start,resolve}` | F10 (Sprint 3) |
| **UC17–UC18** | Dashboard 1-API, Đối soát Doanh thu & CRUD Tài khoản Admin Anti-Lockout | Company Admin | `GET /bus-companies/{companyId}/dashboard/overview`, `GET /bus-companies/{companyId}/reports/revenue/overview`, `/bus-companies/{companyId}/admins/**` | F8 (S2), F9 (S3) |
