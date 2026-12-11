# Use Case Diagrams (Sơ đồ Ca sử dụng — ViVuViet)

Tài liệu mô tả đầy đủ các ca sử dụng (Use Cases) của hệ thống đặt vé & điều hành xe khách liên tỉnh **ViVuViet** theo 4 nhóm tác nhân (**Public**, **Customer**, **Driver**, **Company Admin**) phục vụ 3 cổng ứng dụng (`Design/nmcnpm`, `nmcnpm-admin`, `locdz`).

---

## UC-01: Sơ đồ Use Case Tổng quan Toàn hệ thống

```mermaid
flowchart LR
    Public(["Khách vãng lai\n(Public)"])
    Customer(["Khách hàng\n(CUSTOMER)"])
    Driver(["Tài xế\n(DRIVER)"])
    Admin(["Quản trị Nhà xe\n(COMPANY_ADMIN)"])

    subgraph Sys["Hệ thống Đặt vé & Điều hành Xe khách ViVuViet"]
        direction TB
        subgraph AuthPkg["1. Xác thực & Hồ sơ"]
            UC_REG(("UC01: Đăng ký tài khoản"))
            UC_LOGIN(("UC02: Đăng nhập / Refresh /\nĐăng xuất Blacklist"))
            UC_PROFILE(("UC03: Quản lý hồ sơ cá nhân"))
        end

        subgraph CustPkg["2. Tìm chuyến & Đặt vé (Customer Web)"]
            UC_SEARCH(("UC04: Tra cứu khu vực &\nTìm kiếm chuyến xe"))
            UC_SEAT(("UC05: Xem chi tiết chuyến &\nSơ đồ ghế thời gian thực"))
            UC_BOOK(("UC06: Giữ ghế & Đặt vé\n(Anti-Double-Booking)"))
            UC_MYBOOK(("UC07: Xem lịch sử đặt vé &\nHủy vé"))
        end

        subgraph DriverPkg["3. Tác nghiệp Tài xế (Driver App)"]
            UC_DTRIP(("UC08: Xem lịch chạy &\nThông tin xe được giao"))
            UC_DACC(("UC09: Chấp nhận / Từ chối\nphân công chuyến"))
            UC_DEXEC(("UC10: Khởi hành, Đón khách,\nThu tiền & Hoàn thành chuyến"))
            UC_DINC(("UC11: Báo cáo sự cố chuyến xe"))
        end

        subgraph AdminPkg["4. Quản trị & Điều hành (Admin Portal)"]
            UC_ROUTE(("UC12: Quản lý Tuyến đường &\nChuyến xe"))
            UC_FLEET(("UC13: Quản lý Xe, Sơ đồ ghế,\nGiấy tờ & Tài xế"))
            UC_DISP(("UC14: Phân công Xe & Tài xế\n(Chống trùng lịch)"))
            UC_BOARD(("UC15: Quản lý Đơn đặt 7 tab &\nDanh sách Khách hàng"))
            UC_INC(("UC16: Tiếp nhận & Xử lý\nSự cố chuyến xe"))
            UC_STAT(("UC17: Xem Dashboard &\nĐối soát Doanh thu"))
            UC_ADMIN(("UC18: Quản lý Tài khoản Admin\n(Anti-Lockout)"))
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

## UC-02: Chi tiết Phân hệ Khách hàng & Đặt vé (`Design/nmcnpm`)

```mermaid
flowchart LR
    Customer(["Khách hàng\n(CUSTOMER)"])

    subgraph BookingSys["Phân hệ Khách hàng & Đặt vé"]
        UC_SEARCH(("Tìm chuyến theo điểm đi,\nđiểm đến & ngày"))
        UC_DETAIL(("Xem chi tiết chuyến &\ntrạng thái ghế trống"))
        UC_HOLD(("Chọn ghế & Tạo đơn giữ chỗ\n(5 phút)"))
        UC_LOCK(("Khóa ghế Pessimistic Lock &\nKiểm tra Partial Unique Index"))
        UC_PRICE(("Tính giá vé qua\nFarePricingStrategy"))
        UC_CONFIRM(("Xác nhận đặt vé"))
        UC_CANCEL(("Hủy đơn đặt vé &\nGiải phóng ghế"))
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

## UC-03: Chi tiết Phân hệ Quản trị Nhà xe (`nmcnpm-admin`)

```mermaid
flowchart LR
    Admin(["Quản trị Nhà xe\n(COMPANY_ADMIN)"])

    subgraph AdminSys["Phân hệ Quản trị & Điều hành Nhà xe"]
        UC_DASH(("Xem Dashboard 1-API\n(KPI + Thống kê tài khoản)"))
        UC_REV(("Xem Doanh thu theo ngày &\nĐối soát theo tuyến"))
        UC_ROUTE(("CRUD Tuyến đường"))
        UC_TRIP(("CRUD Chuyến xe &\nXuất bản / Hủy chuyến"))
        UC_OBS(("Ghi nhật ký trạng thái\n(Observer TripHistoryEvent)"))
        UC_ASSIGN(("Phân công Xe & Tài xế"))
        UC_CONFLICT(("Kiểm tra trùng lịch &\nTrigger cùng nhà xe"))
        UC_VEH(("CRUD Xe, Cấu hình Sơ đồ ghế &\n4 loại Giấy tờ xe"))
        UC_DRV(("CRUD Tài xế, Khóa/Mở &\nReset mật khẩu"))
        UC_BOOK(("Quản lý Đơn đặt 7 tab Strategy &\nHủy đơn / Xem Khách hàng"))
        UC_INC(("Xử lý Sự cố\n(OPEN → IN_PROGRESS → RESOLVED)"))
        UC_ADM(("CRUD Tài khoản Admin &\nKiểm tra Anti-Lockout"))

        UC_TRIP -.->|"«include»"| UC_OBS
        UC_ASSIGN -.->|"«include»"| UC_CONFLICT
        UC_INC -.->|"«include»"| UC_OBS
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

## UC-04: Chi tiết Phân hệ Ứng dụng Tài xế (`locdz`)

```mermaid
flowchart LR
    Driver(["Tài xế\n(DRIVER)"])

    subgraph DriverSys["Phân hệ Tác nghiệp Tài xế"]
        UC_LIST(("Xem danh sách chuyến được phân\n(/me/driver-trips)"))
        UC_VEH(("Xem thông tin & giấy tờ xe\n(/me/driver-vehicle)"))
        UC_RESP(("Chấp nhận / Từ chối chuyến"))
        UC_START(("Khởi hành chuyến\n(SCHEDULED → IN_PROGRESS)"))
        UC_BOARD(("Điểm danh đón khách\n(BOARDED / PASSENGER_NO_SHOW)"))
        UC_PAY(("Thu tiền mặt trên xe\n(Idempotent TicketCollection)"))
        UC_INC(("Báo cáo sự cố dọc đường\n(Tạo TripIncident OPEN)"))
        UC_DONE(("Hoàn thành chuyến\n(IN_PROGRESS → COMPLETED)"))
        UC_HIST(("Tự động ghi TripHistoryEvent\n(Observer)"))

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
| **UC01–UC03** | Đăng ký, Đăng nhập JWT, Refresh, Logout Blacklist, Hồ sơ | Public, Customer, Driver, Admin | `POST /api/v1/auth/{register,login,refresh,logout}`, `GET/PUT /api/v1/me` | F3 (Sprint 1) |
| **UC04–UC05** | Tra cứu Khu vực, Tìm chuyến công khai, Xem sơ đồ ghế | Public, Customer | `GET /api/v1/areas`, `GET /api/v1/public/trips/**` | F4 (Sprint 1) |
| **UC06–UC07** | Giữ ghế 5p chống Double-Booking, Xác nhận, Hủy vé | Customer | `POST/GET /api/v1/bookings/**`, `POST /api/v1/bookings/{id}/cancel` | F6 (Sprint 2) |
| **UC08–UC11** | Lịch chạy, Thông tin xe, Nhận/Khởi hành/Đón khách/Thu tiền/Báo sự cố | Driver | `GET/POST /api/v1/me/driver-trips/**`, `GET /api/v1/me/driver-vehicle` | F7 (Sprint 2) |
| **UC12–UC14** | CRUD Tuyến, Chuyến, Xe/Sơ đồ ghế/Giấy tờ, Tài xế & Phân công | Company Admin | `/api/v1/bus-companies/{companyId}/{routes,trips,vehicles,drivers}/**` | F4 (S1), F7 (S2) |
| **UC15** | Quản lý Đơn đặt 7 tab Strategy & Danh sách Khách hàng | Company Admin | `/api/v1/bus-companies/{companyId}/{bookings,customers}/**` | F6 (Sprint 2) |
| **UC16** | Tiếp nhận & Xử lý Sự cố chuyến xe (`OPEN → IN_PROGRESS → RESOLVED`) | Company Admin | `/api/v1/bus-companies/{companyId}/incidents/**` | F10 (Sprint 3) |
| **UC17–UC18** | Dashboard 1-API, Đối soát Doanh thu & CRUD Tài khoản Admin Anti-Lockout | Company Admin | `/api/v1/bus-companies/{companyId}/{dashboard,revenue,admins}/**` | F8 (S2), F9 (S3) |
