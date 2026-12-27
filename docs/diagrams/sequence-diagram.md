# Sequence Diagrams (Sơ đồ tuần tự — Backend)

## SD-01: Xác thực JWT, Refresh Token Rotation & Logout Blacklist

```mermaid
sequenceDiagram
    actor User as Client (Admin / Customer / Driver)
    participant AuthCtrl as AuthController
    participant AuthSvc as AuthServiceImpl
    participant JwtSvc as JwtService
    participant DB as PostgreSQL (users, auth_sessions, blacklist_tokens)

    User->>AuthCtrl: POST /auth/login (identifier, password)
    AuthCtrl->>AuthSvc: login(request, deviceInfo)
    AuthSvc->>DB: findByIdentifier & BCrypt.matches() & check account_status=ACTIVE
    AuthSvc->>JwtSvc: generateAccessToken(user) + generateRefreshToken()
    AuthSvc->>DB: INSERT auth_sessions (refresh_token_hash, expires_at)
    AuthSvc-->>AuthCtrl: TokenResponse (tokens + user + companies[])
    AuthCtrl-->>User: 200 OK

    User->>AuthCtrl: POST /auth/refresh (refreshToken)
    AuthCtrl->>AuthSvc: refresh(request, deviceInfo)
    AuthSvc->>DB: Kiểm tra auth_sessions & UPDATE revoked_at = NOW() & INSERT session mới
    AuthSvc-->>AuthCtrl: TokenResponse mới
    AuthCtrl-->>User: 200 OK

    User->>AuthCtrl: POST /auth/logout (Authorization: Bearer JWT, refreshToken)
    AuthCtrl->>AuthSvc: logout(refreshToken, rawAccessToken)
    AuthSvc->>DB: UPDATE auth_sessions SET revoked_at = NOW()
    AuthSvc->>DB: INSERT blacklist_tokens (token_hash, expires_at)
    AuthCtrl-->>User: 200 OK
```

---

## SD-02: Giữ chỗ 5 phút, Chống đặt trùng ghế & Xác nhận đặt vé (Lock + Strategy + Partial Index)

```mermaid
sequenceDiagram
    actor Customer as Customer Web
    participant Ctrl as CustomerBookingController
    participant Svc as BookingServiceImpl
    participant TripRepo as TripRepository
    participant Fare as FarePricingStrategy
    participant DB as PostgreSQL (trips, bookings, tickets)

    Customer->>Ctrl: POST /me/bookings (tripId, passengers[])
    Ctrl->>Svc: createBooking(customer, request)
    Svc->>TripRepo: findPublishedTripByIdForUpdate(tripId) [PESSIMISTIC_WRITE]
    TripRepo->>DB: Acquire Pessimistic Write Lock on Trip
    Svc->>DB: expireHolds(tripId, now) -> UPDATE expired HOLDING to EXPIRED
    Svc->>DB: Kiểm tra seatIds thuộc trip & chưa có Ticket HOLDING/CONFIRMED
    alt Ghế đã bị giữ / đã đặt hoặc hết hạn bookingCutoffAt
        Svc-->>Customer: 409 CONFLICT
    else Tất cả ghế trống
        Svc->>Fare: calculateSeatFare(trip, seat)
        Fare-->>Svc: fareAmount
        Svc->>DB: INSERT bookings (HOLDING, hold_expires_at = now + 5m) & tickets (bảo vệ thêm bởi uk_tickets_active_seat)
        Svc-->>Ctrl: BookingResponse (HOLDING)
        Ctrl-->>Customer: 200 OK
    end

    Customer->>Ctrl: POST /me/bookings/{bookingId}/confirm
    Ctrl->>Svc: confirmBooking(customer, bookingId)
    Svc->>DB: findByIdAndCustomerIdForUpdate [PESSIMISTIC_WRITE]
    alt Đã quá hold_expires_at (5 phút)
        Svc->>DB: UPDATE bookings & tickets SET status = 'EXPIRED' (noRollbackFor)
        Svc-->>Customer: 409 CONFLICT
    else Còn hạn HOLDING (hoặc idempotent nếu đã CONFIRMED)
        Svc->>DB: UPDATE bookings & tickets SET status = 'CONFIRMED', confirmed_at = NOW()
        Svc-->>Ctrl: BookingResponse (CONFIRMED)
        Ctrl-->>Customer: 200 OK
    end
```

---

## SD-03: Điều hành phân công Xe & Tài xế, mở bán chuyến + Observer History

```mermaid
sequenceDiagram
    actor Admin as Admin Portal
    participant Ctrl as CompanyTripController
    participant Auth as CompanyAuthorization
    participant Svc as TripServiceImpl
    participant Pub as ApplicationEventPublisher
    participant Listener as TripHistoryEventListener
    participant DB as PostgreSQL

    Admin->>Ctrl: PUT /bus-companies/{companyId}/trips/{tripId}/assignment
    Ctrl->>Auth: isAdmin(authentication, companyId) [COMPANY_ADMIN]
    Ctrl->>Svc: assignTrip(companyId, tripId, request, actor)
    Svc->>DB: Khóa chuyến → khóa xe → khóa tài xế (SELECT ... FOR UPDATE)
    Svc->>DB: Kiểm tra trùng khung giờ xe & tài xế trong [departureAt, expectedArrivalAt]
    alt Trùng lịch xe/tài xế hoặc đổi xe sai sơ đồ ghế khi đã có booking
        Svc-->>Admin: 409 CONFLICT
    else Hợp lệ
        Svc->>DB: Đánh dấu phân công cũ REPLACED, INSERT trip_vehicle_assignments & trip_driver_assignments
        Svc->>Pub: publishEvent(TripStateChangedEvent: ASSIGNED)
        Pub->>Listener: onTripStateChanged(event)
        Listener->>DB: INSERT trip_history_events
        Svc-->>Ctrl: TripResponse
        Ctrl-->>Admin: 200 OK
    end

    Note over Admin,DB: Mở bán chuyến (publish)
    Admin->>Ctrl: POST /bus-companies/{companyId}/trips/{tripId}/publish
    Ctrl->>Auth: isAdmin(authentication, companyId) [COMPANY_ADMIN]
    Ctrl->>Svc: publishTrip(companyId, tripId, actor)
    Svc->>DB: Khóa chuyến (SELECT ... FOR UPDATE)
    alt Đã SCHEDULED + OPEN
        Svc-->>Ctrl: TripResponse hiện tại (gọi lại không đổi gì)
        Ctrl-->>Admin: 200 OK
    else Không phải chuyến nháp, đã quá hạn đặt vé hoặc chưa đủ xe, tài xế
        Svc-->>Admin: 409 CONFLICT / 400 BAD REQUEST
    else Chuyến nháp đủ điều kiện
        Svc->>DB: Khóa xe → khóa tài xế (cùng thứ tự với phân công để tránh deadlock)
        Svc->>DB: Kiểm tra trùng khung giờ xe & tài xế với chuyến SCHEDULED / IN_PROGRESS khác
        alt Trùng lịch
            Svc-->>Admin: 409 CONFLICT
        else Không trùng
            Svc->>DB: Chép sơ đồ ghế của xe vào trip_seats (bỏ qua nếu đã giống)
            Svc->>DB: UPDATE trips SET status = 'SCHEDULED', sales_status = 'OPEN'
            Svc->>Pub: publishEvent(TripStateChangedEvent: PUBLISHED)
            Pub->>Listener: onTripStateChanged(event) [đồng bộ, cùng transaction]
            Listener->>DB: INSERT trip_history_events
            Svc-->>Ctrl: TripResponse
            Ctrl-->>Admin: 200 OK
        end
    end
```

---

## SD-04: Báo cáo & Xử lý Sự cố chuyến xe (Driver → Admin)

```mermaid
sequenceDiagram
    actor Driver as Driver App
    actor Admin as Admin Portal
    participant DrvCtrl as DriverController
    participant DrvSvc as DriverServiceImpl
    participant IncCtrl as CompanyIncidentController
    participant IncSvc as CompanyIncidentServiceImpl
    participant DB as PostgreSQL (trip_incidents)

    Driver->>DrvCtrl: POST /me/driver-trips/{tripId}/incidents
    DrvCtrl->>DrvSvc: reportIncident(user, tripId, request)
    DrvSvc->>DB: INSERT trip_incidents (status = 'OPEN', opened_at = NOW())
    DrvCtrl-->>Driver: 200 OK (IncidentItem)

    Admin->>IncCtrl: PATCH /bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/start
    IncCtrl->>IncSvc: startHandling(companyId, tripId, incidentId, request, actor)
    IncSvc->>DB: Kiểm tra assignee là COMPANY_ADMIN ACTIVE & UPDATE status='IN_PROGRESS', assigned_to, planned_action, started_at
    IncCtrl-->>Admin: 200 OK (TripIncidentResponse)

    Admin->>IncCtrl: PATCH /bus-companies/{companyId}/trips/{tripId}/incidents/{incidentId}/resolve
    IncCtrl->>IncSvc: resolveIncident(companyId, tripId, incidentId, request, actor)
    IncSvc->>DB: UPDATE trip_incidents SET status='RESOLVED', actual_action, resolution_note, resolved_by, resolved_at
    IncCtrl-->>Admin: 200 OK (TripIncidentResponse)
```

---

## SD-05: Hủy đặt vé & Giải phóng ghế (Customer)

```mermaid
sequenceDiagram
    actor Customer as Customer Web
    participant Ctrl as CustomerBookingController
    participant Svc as BookingServiceImpl
    participant DB as PostgreSQL (bookings, tickets)

    Customer->>Ctrl: POST /me/bookings/{bookingId}/cancel
    Ctrl->>Svc: cancelCustomerBooking(customer, bookingId, request)
    Svc->>DB: findByIdAndCustomerIdForUpdate(bookingId, customerId)
    alt Không tìm thấy đơn thuộc customer
        Svc-->>Customer: 404 NOT FOUND
    else Đơn đã EXPIRED
        Svc-->>Customer: 409 CONFLICT
    else Hợp lệ (hoặc idempotent nếu đã CANCELLED)
        Svc->>DB: UPDATE bookings SET status = 'CANCELLED', cancelled_at, cancelled_by, cancellation_reason
        Svc->>DB: UPDATE tickets SET status = 'CANCELLED' (ghế tự mở lại trên uk_tickets_active_seat)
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
    participant DB as PostgreSQL (trips, tickets, ticket_collections, trip_history_events)

    Driver->>Ctrl: PATCH /me/driver-trips/{tripId}/status (IN_PROGRESS)
    Ctrl->>Svc: updateTripStatus(user, tripId, request)
    Svc->>DB: UPDATE trips SET status = 'IN_PROGRESS', sales_status = 'CLOSED', actual_departure_at
    Svc->>Pub: publishEvent(TripStateChangedEvent: STARTED)
    Pub->>Listener: INSERT trip_history_events
    Ctrl-->>Driver: 200 OK

    Driver->>Ctrl: PATCH /me/driver-trips/{tripId}/passengers/{ticketId}/status (PICKED_UP)
    Ctrl->>Svc: updatePassengerStatus(user, tripId, ticketId, request)
    Svc->>DB: UPDATE tickets SET passenger_trip_status = 'PICKED_UP', boarded_at = NOW()
    Ctrl-->>Driver: 200 OK (TicketResponse)

    Driver->>Ctrl: POST /me/driver-trips/{tripId}/passengers/{ticketId}/collect-payment
    Ctrl->>Svc: collectPayment(user, tripId, ticketId, request)
    Svc->>DB: findById(ticketId) trong ticket_collections
    alt Đã tồn tại với cùng collected_amount
        Svc-->>Driver: 200 OK (Idempotent — trả TicketResponse hiện có)
    else Đã tồn tại nhưng khác collected_amount
        Svc-->>Driver: 409 CONFLICT
    else Chưa thu
        Svc->>DB: INSERT ticket_collections (ticket_id PK, collected_amount, collected_by, collected_at)
        Svc-->>Ctrl: TicketResponse (paymentCollected = true)
        Ctrl-->>Driver: 200 OK
    end

    Driver->>Ctrl: PATCH /me/driver-trips/{tripId}/status (COMPLETED)
    Ctrl->>Svc: updateTripStatus(user, tripId, request)
    Svc->>DB: UPDATE trips SET status = 'COMPLETED', actual_arrival_at
    Svc->>Pub: publishEvent(TripStateChangedEvent: COMPLETED)
    Pub->>Listener: INSERT trip_history_events
    Ctrl-->>Driver: 200 OK
```
