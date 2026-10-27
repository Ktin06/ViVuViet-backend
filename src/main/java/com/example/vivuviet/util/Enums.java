package com.example.vivuviet.util;

public final class Enums {

    private Enums() {
    }

    public enum UserAccountStatus {
        ACTIVE, PENDING, SUSPENDED, CLOSED
    }

    public enum BusCompanyStatus {
        ACTIVE, SUSPENDED
    }

    public enum CompanyMemberStatus {
        ACTIVE, SUSPENDED
    }

    public enum CompanyMemberRoleType {
        COMPANY_ADMIN, DRIVER
    }

    public enum DriverProfileStatus {
        ACTIVE, SUSPENDED
    }

    public enum CompanyDriverStatus {
        ACTIVE, LOCKED
    }

    public enum LicenseClass {
        B1, B2, C1, C, D1, D2, E
    }

    public enum AreaStatus {
        ACTIVE, INACTIVE
    }

    public enum RouteStatus {
        ACTIVE, INACTIVE
    }

    public enum VehicleStatus {
        ACTIVE, MAINTENANCE, RETIRED
    }

    public enum VehicleDocumentType {
        REGISTRATION, INSPECTION, LIABILITY_INSURANCE, PHYSICAL_DAMAGE_INSURANCE
    }

    public enum VehicleDocumentStatus {
        VALID, EXPIRED, NOT_YET_VALID, UNKNOWN
    }

    public enum TripStatus {
        DRAFT, SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED
    }

    public enum TripSalesStatus {
        CLOSED, OPEN
    }

    public enum VehicleAssignmentStatus {
        ACTIVE, REPLACED
    }

    public enum DriverDutyRole {
        PRIMARY, SECONDARY
    }

    public enum DriverAssignmentStatus {
        ASSIGNED, ACCEPTED, REJECTED, PREPARING, ARRIVED, REPLACED
    }

    public enum TripHistoryEventType {
        CREATED, ASSIGNED, PUBLISHED, ACCEPTED, REJECTED, STARTED, COMPLETED, CANCELLED
    }

    public enum IncidentType {
        VEHICLE_BREAKDOWN, ACCIDENT, TRAFFIC, PASSENGER, PASSENGER_NO_SHOW, HEALTH, OTHER
    }

    public enum IncidentStatus {
        OPEN, IN_PROGRESS, RESOLVED
    }

    public enum BookingStatus {
        HOLDING, CONFIRMED, CANCELLED, EXPIRED
    }

    public enum BookingViewStatus {
        BOOKED, PICKED_UP, COMPLETED, NO_SHOW, CANCELLED, HOLDING, EXPIRED
    }

    public enum TicketStatus {
        HOLDING, CONFIRMED, CANCELLED, EXPIRED
    }

    public enum PassengerTripStatus {
        WAITING_PICKUP, PICKED_UP, DROPPED_OFF, NO_SHOW
    }
}
