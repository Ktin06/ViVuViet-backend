package com.example.vivuviet.strategy.booking;

import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.util.Enums.BookingViewStatus;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class BookingViewFilterRegistry {

    private static final List<BookingViewStatus> RESOLUTION_ORDER = List.of(
            BookingViewStatus.HOLDING,
            BookingViewStatus.EXPIRED,
            BookingViewStatus.CANCELLED,
            BookingViewStatus.COMPLETED,
            BookingViewStatus.PICKED_UP,
            BookingViewStatus.NO_SHOW,
            BookingViewStatus.BOOKED
    );

    private final Map<BookingViewStatus, BookingViewFilterStrategy> strategies = new EnumMap<>(BookingViewStatus.class);

    public BookingViewFilterRegistry(List<BookingViewFilterStrategy> strategyList) {
        for (BookingViewFilterStrategy strategy : strategyList) {
            strategies.put(strategy.getViewStatus(), strategy);
        }
    }

    public Specification<Booking> specificationFor(BookingViewStatus status, OffsetDateTime now) {
        BookingViewFilterStrategy strategy = strategies.get(status);
        if (strategy == null) {
            return (root, query, cb) -> cb.conjunction();
        }
        return strategy.toSpecification(now);
    }

    public BookingViewStatus resolveViewStatus(Booking booking, List<Ticket> tickets, OffsetDateTime now) {
        for (BookingViewStatus status : RESOLUTION_ORDER) {
            BookingViewFilterStrategy strategy = strategies.get(status);
            if (strategy != null && strategy.matches(booking, tickets, now)) {
                return status;
            }
        }
        return BookingViewStatus.BOOKED;
    }
}
