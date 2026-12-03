# Sequence Diagrams (Sơ đồ tuần tự — Backend)

## SD-01: Xác thực JWT, Refresh Token & Logout Blacklist

```mermaid
sequenceDiagram
    actor User as Client (Admin / Customer / Driver)
    participant AuthCtrl as AuthController
    participant AuthSvc as AuthServiceImpl
    participant JwtSvc as JwtService
    participant DB as PostgreSQL (users, auth_sessions, blacklist_tokens)

    User->>AuthCtrl: POST /api/v1/auth/login (email/phone, password)
    AuthCtrl->>AuthSvc: login(request)
    AuthSvc->>DB: findByEmailOrPhone & BCrypt.matches()
    AuthSvc->>JwtSvc: generateAccessToken(user) + generateRefreshToken()
    AuthSvc->>DB: INSERT auth_sessions (refresh_token_hash, expires_at)
    AuthSvc-->>AuthCtrl: TokenResponse (accessToken, refreshToken)
    AuthCtrl-->>User: 200 OK

    User->>AuthCtrl: POST /api/v1/auth/logout (Authorization: Bearer JWT, refreshToken)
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

    Customer->>Ctrl: POST /api/v1/bookings (tripId, seatIds[], passengers[])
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

    Admin->>Ctrl: PUT /api/v1/bus-companies/{companyId}/trips/{tripId}/assignment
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
