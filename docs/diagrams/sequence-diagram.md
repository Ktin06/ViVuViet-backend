# Sequence Diagrams (Sơ đồ tuần tự — Backend)

## SD-01: Xác thực JWT, Refresh Token & Logout Blacklist

```mermaid
sequenceDiagram
    actor User as Client (Admin / Customer / Driver)
    participant AuthCtrl as AuthController
    participant AuthSvc as AuthServiceImpl
    participant JwtSvc as JwtService
    participant DB as PostgreSQL (users, auth_sessions, blacklist_tokens)

    User->>AuthCtrl: POST /auth/login (email/phone, password)
    AuthCtrl->>AuthSvc: login(request)
    AuthSvc->>DB: findByEmailOrPhone & BCrypt.matches()
    AuthSvc->>JwtSvc: generateAccessToken(user) + generateRefreshToken()
    AuthSvc->>DB: INSERT auth_sessions (refresh_token_hash, expires_at)
    AuthSvc-->>AuthCtrl: TokenResponse (accessToken, refreshToken)
    AuthCtrl-->>User: 200 OK

    User->>AuthCtrl: POST /auth/refresh (refreshToken)
    AuthCtrl->>AuthSvc: refresh(request)
    AuthSvc->>DB: Kiểm tra auth_sessions & xoay vòng token mới
    AuthSvc-->>AuthCtrl: TokenResponse mới
    AuthCtrl-->>User: 200 OK

    User->>AuthCtrl: POST /auth/logout (Authorization: Bearer JWT, refreshToken)
    AuthCtrl->>AuthSvc: logout(jti, refreshToken)
    AuthSvc->>DB: INSERT blacklist_tokens (jti, expires_at)
    AuthSvc->>DB: UPDATE auth_sessions SET revoked_at = NOW()
    AuthCtrl-->>User: 200 OK
```

---

## SD-02: Đặt vé & Chống đặt trùng ghế (Pessimistic Lock + Strategy + Partial Index)

```mermaid
sequenceDiagram
    actor Customer as Customer Web
    participant Ctrl as CustomerBookingController
    participant Svc as BookingServiceImpl
    participant Fare as FarePricingStrategy
    participant SeatRepo as TripSeatRepository
    participant DB as PostgreSQL (trip_seats, bookings, tickets)

    Customer->>Ctrl: POST /me/bookings (tripId, seatIds[], passengers[])
    Ctrl->>Svc: createBooking(userId, request)
    Svc->>SeatRepo: findByTripIdAndIdInForUpdate() [SELECT ... FOR UPDATE]
    SeatRepo->>DB: Acquire Pessimistic Write Lock on requested seats
    alt Ghế đã bị giữ / đã đặt hoặc chuyến không mở bán
        Svc-->>Customer: 409 CONFLICT (SEAT_ALREADY_BOOKED / TRIP_NOT_BOOKABLE)
    else Tất cả ghế AVAILABLE
        Svc->>Fare: calculateSeatFare(trip, seat)
        Fare-->>Svc: fareAmount
        Svc->>DB: INSERT bookings & tickets (bảo vệ thêm bởi uq_tickets_active_trip_seat)
        Svc->>DB: UPDATE trip_seats SET status = 'BOOKED'
        Svc-->>Ctrl: BookingResponse
        Ctrl-->>Customer: 201 CREATED
    end
```

---

## SD-03: Điều hành phân công Xe & Tài xế + Observer History

```mermaid
sequenceDiagram
    actor Admin as Admin Portal
    participant Ctrl as CompanyTripController
    participant Svc as TripServiceImpl
    participant Auth as CompanyAuthorization
    participant Pub as ApplicationEventPublisher
    participant Listener as TripHistoryEventListener
    participant DB as PostgreSQL

    Admin->>Ctrl: PUT /bus-companies/{companyId}/trips/{tripId}/assignment
    Ctrl->>Auth: requireCompanyRole(ADMIN/DISPATCHER)
    Ctrl->>Svc: assignVehicleAndDriver(companyId, tripId, request)
    Svc->>DB: Kiểm tra trùng khung giờ xe & tài xế trong [departureAt, arrivalAt]
    alt Trùng lịch xe hoặc tài xế
        Svc-->>Admin: 409 CONFLICT (VEHICLE_SCHEDULE_CONFLICT / DRIVER_SCHEDULE_CONFLICT)
    else Hợp lệ
        Svc->>DB: Deactivate phân công cũ, INSERT trip_vehicle_assignments & trip_driver_assignments
        Svc->>Pub: publishEvent(TripStateChangedEvent)
        Pub->>Listener: onTripStateChanged(event)
        Listener->>DB: INSERT trip_history_events
        Svc-->>Ctrl: TripResponse
        Ctrl-->>Admin: 200 OK
    end
```

---

## SD-04: Báo cáo & Xử lý Sự cố chuyến xe (Driver → Admin)

```mermaid
sequenceDiagram
    actor Driver as Driver App
    actor Admin as Admin Portal
    participant DrvCtrl as DriverController
    participant IncCtrl as CompanyIncidentController
    participant IncSvc as CompanyIncidentServiceImpl
    participant DB as PostgreSQL (trip_incidents, trip_history_events)

    Driver->>DrvCtrl: POST /me/driver-trips/{tripId}/incidents
    DrvCtrl->>DB: INSERT trip_incidents (status = 'OPEN')
    DrvCtrl-->>Driver: 201 CREATED

    Admin->>IncCtrl: PATCH /bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/start
    IncCtrl->>IncSvc: startHandling(companyId, tripId, incidentId, request)
    IncSvc->>DB: UPDATE trip_incidents SET status='IN_PROGRESS', handling_started_at=NOW()
    IncSvc-->>Admin: 200 OK (TripIncidentResponse)

    Admin->>IncCtrl: PATCH /bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/resolve
    IncCtrl->>IncSvc: resolveIncident(companyId, tripId, incidentId, request)
    IncSvc->>DB: UPDATE trip_incidents SET status='RESOLVED', resolved_at=NOW()
    IncSvc-->>Admin: 200 OK (TripIncidentResponse)
```

---

## SD-05: Hủy đặt vé & Giải phóng ghế (Customer)

```mermaid
sequenceDiagram
    actor Customer as Customer Web
    participant Ctrl as CustomerBookingController
    participant Svc as BookingServiceImpl
    participant DB as PostgreSQL (bookings, tickets, trip_seats)

    Customer->>Ctrl: POST /me/bookings/{bookingId}/cancel
    Ctrl->>Svc: cancelBooking(userId, bookingId, request)
    Svc->>DB: SELECT booking & kiểm tra quyền sở hữu customer_user_id
    alt Không phải chủ đơn hoặc trạng thái không hợp lệ
        Svc-->>Customer: 403 FORBIDDEN / 409 CONFLICT
    else Hợp lệ (chuyến chưa khởi hành, đơn chưa hủy)
        Svc->>DB: UPDATE bookings SET booking_status = 'CANCELLED'
        Svc->>DB: UPDATE tickets SET ticket_status = 'CANCELLED'
        Svc->>DB: UPDATE trip_seats SET status = 'AVAILABLE'
        Svc-->>Ctrl: BookingResponse (CANCELLED)
        Ctrl-->>Customer: 200 OK
    end
```

---

## SD-06: Tài xế Khởi hành, Điểm danh & Thu tiền mặt Idempotent

```mermaid
sequenceDiagram
    actor Driver as Driver App
    participant Ctrl as DriverController
    participant Svc as DriverServiceImpl
    participant Pub as ApplicationEventPublisher
    participant Listener as TripHistoryEventListener
    participant DB as PostgreSQL (trips, tickets, ticket_collections)

    Driver->>Ctrl: PATCH /me/driver-trips/{tripId}/status (IN_PROGRESS)
    Ctrl->>Svc: updateTripStatus(userId, tripId, IN_PROGRESS)
    Svc->>DB: UPDATE trips SET status = 'IN_PROGRESS'
    Svc->>Pub: publishEvent(TripStateChangedEvent)
    Pub->>Listener: INSERT trip_history_events
    Ctrl-->>Driver: 200 OK

    Driver->>Ctrl: PATCH /me/driver-trips/{tripId}/passengers/{ticketId}/status (BOARDED)
    Ctrl->>Svc: updatePassengerBoarding(userId, tripId, ticketId, BOARDED)
    Svc->>DB: UPDATE tickets SET boarding_status = 'BOARDED'
    Ctrl-->>Driver: 200 OK

    Driver->>Ctrl: POST /me/driver-trips/{tripId}/passengers/{ticketId}/collect-payment
    Ctrl->>Svc: collectPayment(userId, tripId, ticketId, request)
    Svc->>DB: Kiểm tra ticket_collections hiện có (chống thu trùng)
    alt Đã thu tiền trước đó
        Svc-->>Driver: Trả kết quả Idempotent / 409 CONFLICT
    else Chưa thu
        Svc->>DB: INSERT ticket_collections & UPDATE bookings.payment_status = 'PAID'
        Svc-->>Ctrl: TicketCollectionResponse
        Ctrl-->>Driver: 200 OK
    end

    Driver->>Ctrl: PATCH /me/driver-trips/{tripId}/status (COMPLETED)
    Ctrl->>Svc: updateTripStatus(userId, tripId, COMPLETED)
    Svc->>DB: UPDATE trips SET status = 'COMPLETED'
    Svc->>Pub: publishEvent(TripStateChangedEvent)
    Ctrl-->>Driver: 200 OK
```
