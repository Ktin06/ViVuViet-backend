package com.example.vivuviet.strategy.booking;

import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.util.Enums.BookingViewStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Strategy Pattern: Định nghĩa tiêu chí lọc & phân loại đơn đặt vé cho từng tab BookingViewStatus.
 */
public interface BookingViewFilterStrategy {

    BookingViewStatus getViewStatus();

    Specification<Booking> toSpecification(OffsetDateTime now);

    boolean matches(Booking booking, List<Ticket> tickets, OffsetDateTime now);
}
