package com.example.vivuviet.strategy.booking;

import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.BookingViewStatus;
import com.example.vivuviet.util.Enums.PassengerTripStatus;
import com.example.vivuviet.util.Enums.TripStatus;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;

public final class BookingViewFilterStrategies {

    private BookingViewFilterStrategies() {
    }

    @Component
    public static class HoldingBookingStrategy implements BookingViewFilterStrategy {
        @Override
        public BookingViewStatus getViewStatus() {
            return BookingViewStatus.HOLDING;
        }

        @Override
        public Specification<Booking> toSpecification(OffsetDateTime now) {
            return (root, query, cb) -> cb.and(
                    cb.equal(root.get("status"), BookingStatus.HOLDING),
                    cb.greaterThan(root.get("holdExpiresAt"), now)
            );
        }

        @Override
        public boolean matches(Booking b, List<Ticket> tickets, OffsetDateTime now) {
            return b.getStatus() == BookingStatus.HOLDING && b.getHoldExpiresAt().isAfter(now);
        }
    }

    @Component
    public static class ExpiredBookingStrategy implements BookingViewFilterStrategy {
        @Override
        public BookingViewStatus getViewStatus() {
            return BookingViewStatus.EXPIRED;
        }

        @Override
        public Specification<Booking> toSpecification(OffsetDateTime now) {
            return (root, query, cb) -> cb.or(
                    cb.equal(root.get("status"), BookingStatus.EXPIRED),
                    cb.and(
                            cb.equal(root.get("status"), BookingStatus.HOLDING),
                            cb.lessThanOrEqualTo(root.get("holdExpiresAt"), now)
                    )
            );
        }

        @Override
        public boolean matches(Booking b, List<Ticket> tickets, OffsetDateTime now) {
            return b.getStatus() == BookingStatus.EXPIRED
                    || (b.getStatus() == BookingStatus.HOLDING && !b.getHoldExpiresAt().isAfter(now));
        }
    }

    @Component
    public static class CancelledBookingStrategy implements BookingViewFilterStrategy {
        @Override
        public BookingViewStatus getViewStatus() {
            return BookingViewStatus.CANCELLED;
        }

        @Override
        public Specification<Booking> toSpecification(OffsetDateTime now) {
            return (root, query, cb) -> cb.equal(root.get("status"), BookingStatus.CANCELLED);
        }

        @Override
        public boolean matches(Booking b, List<Ticket> tickets, OffsetDateTime now) {
            return b.getStatus() == BookingStatus.CANCELLED;
        }
    }

    @Component
    public static class CompletedBookingStrategy implements BookingViewFilterStrategy {
        @Override
        public BookingViewStatus getViewStatus() {
            return BookingViewStatus.COMPLETED;
        }

        @Override
        public Specification<Booking> toSpecification(OffsetDateTime now) {
            return (root, query, cb) -> {
                Subquery<Long> nonDropped = query.subquery(Long.class);
                Root<Ticket> t = nonDropped.from(Ticket.class);
                nonDropped.select(cb.literal(1L)).where(
                        cb.equal(t.get("booking"), root),
                        cb.notEqual(t.get("passengerTripStatus"), PassengerTripStatus.DROPPED_OFF)
                );
                return cb.and(
                        cb.equal(root.get("status"), BookingStatus.CONFIRMED),
                        cb.or(
                                cb.equal(root.get("trip").get("status"), TripStatus.COMPLETED),
                                cb.not(cb.exists(nonDropped))
                        )
                );
            };
        }

        @Override
        public boolean matches(Booking b, List<Ticket> tickets, OffsetDateTime now) {
            if (b.getStatus() != BookingStatus.CONFIRMED) return false;
            if (b.getTrip().getStatus() == TripStatus.COMPLETED) return true;
            return !tickets.isEmpty() && tickets.stream()
                    .allMatch(t -> t.getPassengerTripStatus() == PassengerTripStatus.DROPPED_OFF);
        }
    }

    @Component
    public static class PickedUpBookingStrategy implements BookingViewFilterStrategy {
        @Override
        public BookingViewStatus getViewStatus() {
            return BookingViewStatus.PICKED_UP;
        }

        @Override
        public Specification<Booking> toSpecification(OffsetDateTime now) {
            return (root, query, cb) -> {
                Subquery<Long> picked = query.subquery(Long.class);
                Root<Ticket> t = picked.from(Ticket.class);
                picked.select(cb.literal(1L)).where(
                        cb.equal(t.get("booking"), root),
                        cb.equal(t.get("passengerTripStatus"), PassengerTripStatus.PICKED_UP)
                );
                return cb.and(
                        cb.equal(root.get("status"), BookingStatus.CONFIRMED),
                        cb.notEqual(root.get("trip").get("status"), TripStatus.COMPLETED),
                        cb.exists(picked)
                );
            };
        }

        @Override
        public boolean matches(Booking b, List<Ticket> tickets, OffsetDateTime now) {
            return b.getStatus() == BookingStatus.CONFIRMED
                    && b.getTrip().getStatus() != TripStatus.COMPLETED
                    && tickets.stream().anyMatch(t -> t.getPassengerTripStatus() == PassengerTripStatus.PICKED_UP);
        }
    }

    @Component
    public static class NoShowBookingStrategy implements BookingViewFilterStrategy {
        @Override
        public BookingViewStatus getViewStatus() {
            return BookingViewStatus.NO_SHOW;
        }

        @Override
        public Specification<Booking> toSpecification(OffsetDateTime now) {
            return (root, query, cb) -> {
                Subquery<Long> noShow = query.subquery(Long.class);
                Root<Ticket> t = noShow.from(Ticket.class);
                noShow.select(cb.literal(1L)).where(
                        cb.equal(t.get("booking"), root),
                        cb.equal(t.get("passengerTripStatus"), PassengerTripStatus.NO_SHOW)
                );
                return cb.and(
                        cb.equal(root.get("status"), BookingStatus.CONFIRMED),
                        cb.notEqual(root.get("trip").get("status"), TripStatus.COMPLETED),
                        cb.exists(noShow)
                );
            };
        }

        @Override
        public boolean matches(Booking b, List<Ticket> tickets, OffsetDateTime now) {
            return b.getStatus() == BookingStatus.CONFIRMED
                    && b.getTrip().getStatus() != TripStatus.COMPLETED
                    && tickets.stream().noneMatch(t -> t.getPassengerTripStatus() == PassengerTripStatus.PICKED_UP)
                    && tickets.stream().anyMatch(t -> t.getPassengerTripStatus() == PassengerTripStatus.NO_SHOW);
        }
    }

    @Component
    public static class BookedBookingStrategy implements BookingViewFilterStrategy {
        @Override
        public BookingViewStatus getViewStatus() {
            return BookingViewStatus.BOOKED;
        }

        @Override
        public Specification<Booking> toSpecification(OffsetDateTime now) {
            return (root, query, cb) -> {
                Subquery<Long> waiting = query.subquery(Long.class);
                Root<Ticket> t = waiting.from(Ticket.class);
                waiting.select(cb.literal(1L)).where(
                        cb.equal(t.get("booking"), root),
                        cb.equal(t.get("passengerTripStatus"), PassengerTripStatus.WAITING_PICKUP)
                );
                return cb.and(
                        cb.equal(root.get("status"), BookingStatus.CONFIRMED),
                        cb.notEqual(root.get("trip").get("status"), TripStatus.COMPLETED),
                        cb.exists(waiting)
                );
            };
        }

        @Override
        public boolean matches(Booking b, List<Ticket> tickets, OffsetDateTime now) {
            return b.getStatus() == BookingStatus.CONFIRMED
                    && b.getTrip().getStatus() != TripStatus.COMPLETED
                    && tickets.stream().noneMatch(t -> t.getPassengerTripStatus() == PassengerTripStatus.PICKED_UP)
                    && tickets.stream().noneMatch(t -> t.getPassengerTripStatus() == PassengerTripStatus.NO_SHOW)
                    && (tickets.isEmpty() || tickets.stream().anyMatch(t -> t.getPassengerTripStatus() == PassengerTripStatus.WAITING_PICKUP));
        }
    }
}
