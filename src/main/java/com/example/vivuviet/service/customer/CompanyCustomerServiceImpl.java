package com.example.vivuviet.service.customer;

import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.dto.response.customer.CompanyCustomerDetailResponse;
import com.example.vivuviet.dto.response.customer.CompanyCustomerResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.booking.TicketCollection;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.service.booking.BookingServiceImpl;
import com.example.vivuviet.util.Enums.BookingStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompanyCustomerServiceImpl implements CompanyCustomerService {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final TicketCollectionRepository ticketCollectionRepository;
    private final BookingServiceImpl bookingService;

    @Override
    @Transactional(readOnly = true)
    public List<CompanyCustomerResponse> listCustomers(UUID companyId, String q) {
        Specification<Booking> spec = (root, query, cb) ->
                cb.equal(root.get("trip").get("route").get("company").get("id"), companyId);
        List<Booking> bookings = bookingRepository.findAll(spec);
        if (bookings.isEmpty()) {
            return List.of();
        }

        List<UUID> bookingIds = bookings.stream().map(Booking::getId).toList();
        Map<UUID, List<Ticket>> ticketsByBooking = ticketRepository.findAllByBookingIds(bookingIds).stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getId()));

        Map<UUID, List<Booking>> bookingsByCustomer = bookings.stream()
                .collect(Collectors.groupingBy(b -> b.getCustomer().getId()));

        String needle = q != null && !q.isBlank() ? q.trim().toLowerCase() : null;

        return bookingsByCustomer.values().stream()
                .map(custBookings -> toCustomerSummary(custBookings, ticketsByBooking))
                .filter(c -> needle == null
                        || (c.getFullName() != null && c.getFullName().toLowerCase().contains(needle))
                        || (c.getPhone() != null && c.getPhone().toLowerCase().contains(needle))
                        || (c.getEmail() != null && c.getEmail().toLowerCase().contains(needle)))
                .sorted(Comparator.comparing(CompanyCustomerResponse::getLastBookingAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyCustomerDetailResponse getCustomerDetail(UUID companyId, UUID customerId) {
        List<Booking> bookings = bookingRepository.findAllByCompanyAndCustomer(companyId, customerId);
        if (bookings.isEmpty()) {
            throw ApplicationException.notFound("Không tìm thấy khách hàng tại nhà xe này");
        }

        List<UUID> bookingIds = bookings.stream().map(Booking::getId).toList();
        List<Ticket> allTickets = ticketRepository.findAllByBookingIds(bookingIds);
        Map<UUID, List<Ticket>> ticketsByBooking = allTickets.stream()
                .collect(Collectors.groupingBy(t -> t.getBooking().getId()));

        Map<UUID, TicketCollection> collections = new HashMap<>();
        if (!allTickets.isEmpty()) {
            for (TicketCollection tc : ticketCollectionRepository.findAllByTicketIdInWithCollector(
                    allTickets.stream().map(Ticket::getId).toList())) {
                collections.put(tc.getTicketId(), tc);
            }
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<BookingResponse> bookingResponses = bookings.stream()
                .map(b -> bookingService.toBookingResponse(b, ticketsByBooking.getOrDefault(b.getId(), List.of()), collections, now))
                .toList();

        return CompanyCustomerDetailResponse.builder()
                .customer(toCustomerSummary(bookings, ticketsByBooking))
                .bookings(bookingResponses)
                .build();
    }

    private CompanyCustomerResponse toCustomerSummary(List<Booking> custBookings, Map<UUID, List<Ticket>> ticketsByBooking) {
        UserAccount user = custBookings.get(0).getCustomer();
        long confirmedCount = custBookings.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count();
        long totalSpent = custBookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CONFIRMED)
                .flatMap(b -> ticketsByBooking.getOrDefault(b.getId(), List.of()).stream())
                .mapToLong(Ticket::getFareAmount)
                .sum();
        OffsetDateTime lastAt = custBookings.stream()
                .map(Booking::getCreatedAt)
                .max(Comparator.naturalOrder())
                .orElse(null);

        return CompanyCustomerResponse.builder()
                .customerId(user.getId())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .bookingCount(custBookings.size())
                .confirmedBookingCount(confirmedCount)
                .totalSpentAmount(totalSpent)
                .lastBookingAt(lastAt)
                .build();
    }
}
