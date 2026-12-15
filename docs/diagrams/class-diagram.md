# Class Diagram (Sơ đồ lớp — Backend)

## 1. Sơ đồ lớp Domain Core (4NF JPA Entities)

```mermaid
classDiagram
    class BaseEntity {
        <<abstract>>
        #UUID id
        #OffsetDateTime createdAt
        #OffsetDateTime updatedAt
    }

    class UserAccount {
        -String fullName
        -String phone
        -String email
        -String passwordHash
        -UserAccountStatus accountStatus
        -OffsetDateTime phoneVerifiedAt
    }

    class BusCompany {
        -String name
        -String slug
        -String hotline
        -String timezone
        -BusCompanyStatus status
    }

    class CompanyMember {
        -BusCompany company
        -UserAccount user
        -CompanyMemberStatus status
        -OffsetDateTime joinedAt
    }

    class DriverProfile {
        -CompanyMember membership
        -String employeeCode
        -String licenseNumber
        -String licenseClass
        -LocalDate licenseExpiresOn
        -DriverProfileStatus status
    }

    class Route {
        -BusCompany company
        -Area originArea
        -Area destinationArea
        -String code
        -String name
        -Long baseFareAmount
        -RouteStatus status
    }

    class Vehicle {
        -BusCompany company
        -String plateNormalized
        -String vehicleModel
        -Integer passengerCapacity
        -VehicleStatus status
    }

    class SeatLayout {
        -Vehicle vehicle
        -String name
    }

    class Trip {
        -Route route
        -String tripCode
        -Long fareAmount
        -OffsetDateTime departureAt
        -OffsetDateTime expectedArrivalAt
        -OffsetDateTime bookingCutoffAt
        -Long driverWage
        -TripStatus status
        -TripSalesStatus salesStatus
    }

    class TripSeat {
        -Trip trip
        -String seatCode
        -Integer rowNo
        -Integer columnNo
    }

    class Booking {
        -Trip trip
        -UserAccount customer
        -String bookingCode
        -String contactName
        -String contactPhone
        -BookingStatus status
        -OffsetDateTime holdExpiresAt
        -OffsetDateTime confirmedAt
        -OffsetDateTime cancelledAt
    }

    class Ticket {
        -Booking booking
        -TripSeat tripSeat
        -String ticketCode
        -String passengerName
        -Long fareAmount
        -TicketStatus status
        -PassengerTripStatus passengerTripStatus
    }

    class TicketCollection {
        -UUID ticketId
        -Ticket ticket
        -Long collectedAmount
        -OffsetDateTime collectedAt
        -UserAccount collectedBy
    }

    class TripIncident {
        -Trip trip
        -UserAccount reportedBy
        -IncidentType incidentType
        -String description
        -IncidentStatus status
        -UserAccount assignedTo
        -String plannedAction
        -OffsetDateTime startedAt
        -String actualAction
        -String resolutionNote
        -UserAccount resolvedBy
        -OffsetDateTime resolvedAt
    }

    BaseEntity <|-- UserAccount
    BaseEntity <|-- BusCompany
    BaseEntity <|-- CompanyMember
    BaseEntity <|-- DriverProfile
    BaseEntity <|-- Route
    BaseEntity <|-- Vehicle
    BaseEntity <|-- SeatLayout
    BaseEntity <|-- Trip
    BaseEntity <|-- Booking
    BaseEntity <|-- Ticket
    BaseEntity <|-- TripIncident

    BusCompany "1" --> "*" CompanyMember
    UserAccount "1" --> "*" CompanyMember
    CompanyMember "1" --> "0..1" DriverProfile
    BusCompany "1" --> "*" Route
    BusCompany "1" --> "*" Vehicle
    Vehicle "1" --> "0..1" SeatLayout
    Route "1" --> "*" Trip
    Trip "1" --> "*" TripSeat
    Trip "1" --> "*" Booking
    Booking "1" --> "1..*" Ticket
    TripSeat "1" --> "*" Ticket
    Ticket "1" --> "0..1" TicketCollection
    Trip "1" --> "*" TripIncident
```

---

## 2. Sơ đồ lớp Strategy Pattern & Observer Pattern

```mermaid
classDiagram
    class FarePricingStrategy {
        <<interface>>
        +getStrategyCode() String
        +calculateSeatFare(Trip trip, TripSeat seat) long
    }

    class TripFarePricingStrategy {
        +getStrategyCode() String
        +calculateSeatFare(Trip trip, TripSeat seat) long
    }

    class HolidaySurchargeFareStrategy {
        -double SURCHARGE_MULTIPLIER
        +getStrategyCode() String
        +calculateSeatFare(Trip trip, TripSeat seat) long
    }

    class BookingViewFilterStrategy {
        <<interface>>
        +getViewStatus() BookingViewStatus
        +toSpecification(OffsetDateTime now) Specification~Booking~
        +matches(Booking booking, List~Ticket~ tickets, OffsetDateTime now) boolean
    }

    class BookingViewFilterRegistry {
        -Map~BookingViewStatus, BookingViewFilterStrategy~ strategies
        +specificationFor(BookingViewStatus status, OffsetDateTime now) Specification~Booking~
        +resolveViewStatus(Booking booking, List~Ticket~ tickets, OffsetDateTime now) BookingViewStatus
    }

    class BookingServiceImpl {
        -FarePricingStrategy farePricingStrategy
        -BookingViewFilterRegistry viewFilterRegistry
        +createBooking(UserAccount customer, CreateBookingRequest request) BookingResponse
        +confirmBooking(UserAccount customer, UUID bookingId) BookingResponse
        +listCompanyBookings(...) CompanyBookingListResponse
    }

    class TripStateChangedEvent {
        <<record>>
        +Trip trip
        +TripHistoryEventType eventType
        +OffsetDateTime occurredAt
        +UserAccount actor
        +String description
    }

    class TripHistoryEventListener {
        -TripHistoryEventRepository historyEventRepository
        +onTripStateChanged(TripStateChangedEvent event) void
    }

    class TripServiceImpl {
        -ApplicationEventPublisher eventPublisher
        +createTrip(...) TripResponse
        +assignTrip(...) TripResponse
        +publishTrip(...) TripResponse
        +cancelTrip(...) TripResponse
    }

    class DriverServiceImpl {
        -ApplicationEventPublisher eventPublisher
        +acceptTrip(...) DriverTripResponse
        +rejectTrip(...) DriverTripResponse
        +updateTripStatus(...) DriverTripResponse
    }

    FarePricingStrategy <|.. TripFarePricingStrategy
    FarePricingStrategy <|.. HolidaySurchargeFareStrategy
    BookingServiceImpl --> FarePricingStrategy
    BookingServiceImpl --> BookingViewFilterRegistry
    BookingViewFilterRegistry o-- "7" BookingViewFilterStrategy
    TripServiceImpl ..> TripStateChangedEvent : publishes
    DriverServiceImpl ..> TripStateChangedEvent : publishes
    TripHistoryEventListener ..> TripStateChangedEvent : observes
```

---

## 3. Ánh xạ đầy đủ 22 JPA `@Entity` ↔ 22 Bảng PostgreSQL

Sơ đồ lớp ở Mục 1 chỉ biểu diễn **13 Core Domain Entities** (cùng lớp cha trừu tượng `@MappedSuperclass` là `BaseEntity`) để giữ sơ đồ trực quan. Toàn bộ tầng Persistence thực tế gồm **22 `@Entity` JPA** ánh xạ **1-1** với **22 bảng chuẩn 4NF** trong [docs/DATABASE.md](../DATABASE.md):

- **13 Core Domain Entities** (hiển thị trong sơ đồ Mục 1): `UserAccount`, `BusCompany`, `CompanyMember`, `DriverProfile`, `Route`, `Vehicle`, `SeatLayout`, `Trip`, `TripSeat`, `Booking`, `Ticket`, `TicketCollection`, `TripIncident`.
- **9 Supporting Entities** (các bảng xác thực/phiên, phân quyền đa trị, cấu hình khu vực/ghế mẫu và điều hành/audit phụ trợ): `Area`, `AuthSession`, `BlacklistToken`, `CompanyMemberRole`, `SeatLayoutSeat`, `TripDriverAssignment`, `TripHistoryEvent`, `TripVehicleAssignment`, `VehicleDocument`.

| # | JPA `@Entity` Class | Package (`com.example.vivuviet.entity.*`) | Bảng PostgreSQL (`@Table`) | Kế thừa `BaseEntity` | Nhóm trong tài liệu |
|---|---|---|---|---|---|
| 1 | `UserAccount` | `auth` | `users` | Có | Core Domain (Mục 1) |
| 2 | `AuthSession` | `auth` | `auth_sessions` | Không | Supporting |
| 3 | `BlacklistToken` | `auth` | `blacklist_tokens` | Không | Supporting |
| 4 | `BusCompany` | `company` | `bus_companies` | Có | Core Domain (Mục 1) |
| 5 | `CompanyMember` | `company` | `company_members` | Có | Core Domain (Mục 1) |
| 6 | `CompanyMemberRole` | `company` | `company_member_roles` | Không | Supporting |
| 7 | `DriverProfile` | `company` | `driver_profiles` | Có | Core Domain (Mục 1) |
| 8 | `Area` | `route` | `areas` | Có | Supporting |
| 9 | `Route` | `route` | `routes` | Có | Core Domain (Mục 1) |
| 10 | `Vehicle` | `vehicle` | `vehicles` | Có | Core Domain (Mục 1) |
| 11 | `VehicleDocument` | `vehicle` | `vehicle_documents` | Có | Supporting |
| 12 | `SeatLayout` | `vehicle` | `seat_layouts` | Có | Core Domain (Mục 1) |
| 13 | `SeatLayoutSeat` | `vehicle` | `seat_layout_seats` | Không | Supporting |
| 14 | `Trip` | `trip` | `trips` | Có | Core Domain (Mục 1) |
| 15 | `TripVehicleAssignment` | `trip` | `trip_vehicle_assignments` | Có | Supporting |
| 16 | `TripDriverAssignment` | `trip` | `trip_driver_assignments` | Có | Supporting |
| 17 | `TripHistoryEvent` | `trip` | `trip_history_events` | Không | Supporting (Observer — Mục 2) |
| 18 | `TripIncident` | `trip` | `trip_incidents` | Có | Core Domain (Mục 1) |
| 19 | `TripSeat` | `booking` | `trip_seats` | Không | Core Domain (Mục 1) |
| 20 | `Booking` | `booking` | `bookings` | Có | Core Domain (Mục 1) |
| 21 | `Ticket` | `booking` | `tickets` | Có | Core Domain (Mục 1) |
| 22 | `TicketCollection` | `booking` | `ticket_collections` | Không | Core Domain (Mục 1) |
