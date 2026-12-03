# Class Diagram (Sơ đồ lớp — Backend)

## 1. Sơ đồ lớp Domain Core & Design Patterns (Strategy + Observer)

```mermaid
classDiagram
    class BaseEntity {
        <<abstract>>
        #UUID id
        #OffsetDateTime createdAt
        #OffsetDateTime updatedAt
    }

    class UserAccount {
        -String email
        -String phone
        -String passwordHash
        -String fullName
        -UserStatus status
    }

    class BusCompany {
        -String code
        -String name
        -CompanyStatus status
    }

    class CompanyMember {
        -BusCompany company
        -UserAccount user
        -MemberStatus status
    }

    class DriverProfile {
        -CompanyMember member
        -String licenseNumber
        -String licenseClass
        -LocalDate licenseExpiresAt
        -DriverStatus driverStatus
    }

    class Route {
        -BusCompany company
        -Area originArea
        -Area destinationArea
        -String code
        -Long baseFare
        -RouteStatus status
    }

    class Vehicle {
        -BusCompany company
        -SeatLayout seatLayout
        -String plateNumber
        -Integer passengerCapacity
        -VehicleStatus status
    }

    class Trip {
        -BusCompany company
        -Route route
        -String tripCode
        -OffsetDateTime departureAt
        -OffsetDateTime arrivalAt
        -Long fareAmount
        -TripStatus status
    }

    class Booking {
        -BusCompany company
        -Trip trip
        -UserAccount customer
        -String bookingCode
        -BookingStatus bookingStatus
        -PaymentStatus paymentStatus
        -Long totalAmount
    }

    class Ticket {
        -Booking booking
        -Trip trip
        -TripSeat tripSeat
        -String ticketCode
        -TicketStatus ticketStatus
        -BoardingStatus boardingStatus
        -Long fareAmount
    }

    class TripIncident {
        -Trip trip
        -UserAccount reportedBy
        -UserAccount assignedTo
        -IncidentSeverity severity
        -IncidentStatus status
        -String resolutionAction
    }

    BaseEntity <|-- UserAccount
    BaseEntity <|-- BusCompany
    BaseEntity <|-- CompanyMember
    BaseEntity <|-- Route
    BaseEntity <|-- Vehicle
    BaseEntity <|-- Trip
    BaseEntity <|-- Booking
    BaseEntity <|-- Ticket
    BaseEntity <|-- TripIncident

    BusCompany "1" --> "*" CompanyMember
    UserAccount "1" --> "*" CompanyMember
    CompanyMember "1" --> "0..1" DriverProfile
    BusCompany "1" --> "*" Route
    BusCompany "1" --> "*" Vehicle
    Route "1" --> "*" Trip
    Trip "1" --> "*" Booking
    Booking "1" --> "1..*" Ticket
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
        -BookingViewFilterRegistry bookingViewFilterRegistry
        +createBooking(...) BookingResponse
        +listCompanyBookings(...) CompanyBookingListResponse
    }

    class TripStateChangedEvent {
        -Trip trip
        -UUID actorUserId
        -String eventType
        -String fromStatus
        -String toStatus
        -String note
    }

    class TripHistoryEventListener {
        -TripHistoryEventRepository historyRepo
        +onTripStateChanged(TripStateChangedEvent event) void
    }

    class TripServiceImpl {
        -ApplicationEventPublisher eventPublisher
        +createTrip(...) TripResponse
        +cancelTrip(...) TripResponse
    }

    FarePricingStrategy <|.. TripFarePricingStrategy
    FarePricingStrategy <|.. HolidaySurchargeFareStrategy
    BookingServiceImpl --> FarePricingStrategy
    BookingServiceImpl --> BookingViewFilterRegistry
    BookingViewFilterRegistry o-- "7" BookingViewFilterStrategy
    TripServiceImpl ..> TripStateChangedEvent : publishes
    TripHistoryEventListener ..> TripStateChangedEvent : observes
```
