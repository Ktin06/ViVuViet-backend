package com.example.vivuviet.unit;

import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.strategy.booking.BookingViewFilterRegistry;
import com.example.vivuviet.strategy.booking.BookingViewFilterStrategies;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.BookingViewStatus;
import com.example.vivuviet.util.Enums.PassengerTripStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BookingViewFilterRegistryTest {

    private BookingViewFilterRegistry registry;
    private OffsetDateTime now;

    @BeforeEach
    void setUp() {
        registry = new BookingViewFilterRegistry(List.of(
                new BookingViewFilterStrategies.HoldingBookingStrategy(),
                new BookingViewFilterStrategies.ExpiredBookingStrategy(),
                new BookingViewFilterStrategies.CancelledBookingStrategy(),
                new BookingViewFilterStrategies.CompletedBookingStrategy(),
                new BookingViewFilterStrategies.PickedUpBookingStrategy(),
                new BookingViewFilterStrategies.NoShowBookingStrategy(),
                new BookingViewFilterStrategies.BookedBookingStrategy()
        ));
        now = OffsetDateTime.of(2026, 12, 10, 12, 0, 0, 0, ZoneOffset.UTC);
    }

    @Test
    void resolveViewStatus_returnsHoldingWhenBeforeHoldExpiry() {
        Booking booking = bookingWith(BookingStatus.HOLDING, TripStatus.SCHEDULED, now.plusMinutes(10));
        assertThat(registry.resolveViewStatus(booking, List.of(), now)).isEqualTo(BookingViewStatus.HOLDING);
    }

    @Test
    void resolveViewStatus_returnsExpiredWhenHoldTimedOutOrExplicitlyExpired() {
        Booking timedOut = bookingWith(BookingStatus.HOLDING, TripStatus.SCHEDULED, now.minusMinutes(1));
        Booking explicit = bookingWith(BookingStatus.EXPIRED, TripStatus.SCHEDULED, now.plusMinutes(5));

        assertThat(registry.resolveViewStatus(timedOut, List.of(), now)).isEqualTo(BookingViewStatus.EXPIRED);
        assertThat(registry.resolveViewStatus(explicit, List.of(), now)).isEqualTo(BookingViewStatus.EXPIRED);
    }

    @Test
    void resolveViewStatus_returnsCancelledForCancelledBooking() {
        Booking booking = bookingWith(BookingStatus.CANCELLED, TripStatus.SCHEDULED, null);
        assertThat(registry.resolveViewStatus(booking, List.of(), now)).isEqualTo(BookingViewStatus.CANCELLED);
    }

    @Test
    void resolveViewStatus_returnsCompletedWhenTripCompletedOrAllTicketsDroppedOff() {
        Booking byTrip = bookingWith(BookingStatus.CONFIRMED, TripStatus.COMPLETED, null);
        Booking byTickets = bookingWith(BookingStatus.CONFIRMED, TripStatus.IN_PROGRESS, null);
        Ticket dropped = ticketWith(PassengerTripStatus.DROPPED_OFF);

        assertThat(registry.resolveViewStatus(byTrip, List.of(ticketWith(PassengerTripStatus.WAITING_PICKUP)), now))
                .isEqualTo(BookingViewStatus.COMPLETED);
        assertThat(registry.resolveViewStatus(byTickets, List.of(dropped), now))
                .isEqualTo(BookingViewStatus.COMPLETED);
    }

    @Test
    void resolveViewStatus_returnsPickedUpWhenAnyPassengerPickedUp() {
        Booking booking = bookingWith(BookingStatus.CONFIRMED, TripStatus.IN_PROGRESS, null);
        List<Ticket> tickets = List.of(
                ticketWith(PassengerTripStatus.PICKED_UP),
                ticketWith(PassengerTripStatus.WAITING_PICKUP)
        );
        assertThat(registry.resolveViewStatus(booking, tickets, now)).isEqualTo(BookingViewStatus.PICKED_UP);
    }

    @Test
    void resolveViewStatus_returnsNoShowWhenAllPassengersNoShow() {
        Booking booking = bookingWith(BookingStatus.CONFIRMED, TripStatus.IN_PROGRESS, null);
        List<Ticket> tickets = List.of(ticketWith(PassengerTripStatus.NO_SHOW));
        assertThat(registry.resolveViewStatus(booking, tickets, now)).isEqualTo(BookingViewStatus.NO_SHOW);
    }

    @Test
    void resolveViewStatus_returnsBookedForConfirmedWaitingPickup() {
        Booking booking = bookingWith(BookingStatus.CONFIRMED, TripStatus.SCHEDULED, null);
        List<Ticket> tickets = List.of(ticketWith(PassengerTripStatus.WAITING_PICKUP));
        assertThat(registry.resolveViewStatus(booking, tickets, now)).isEqualTo(BookingViewStatus.BOOKED);
    }

    @Test
    void specificationFor_returnsNonNullSpecForAllStatusesAndNullFallback() {
        for (BookingViewStatus status : BookingViewStatus.values()) {
            assertThat(registry.specificationFor(status, now)).isNotNull();
        }
        assertThat(registry.specificationFor(null, now)).isNotNull();
    }

    private Booking bookingWith(BookingStatus status, TripStatus tripStatus, OffsetDateTime holdExpiresAt) {
        Trip trip = new Trip();
        trip.setStatus(tripStatus);
        Booking b = new Booking();
        b.setStatus(status);
        b.setTrip(trip);
        b.setHoldExpiresAt(holdExpiresAt);
        return b;
    }

    private Ticket ticketWith(PassengerTripStatus passengerStatus) {
        Ticket t = new Ticket();
        t.setPassengerTripStatus(passengerStatus);
        return t;
    }
}
