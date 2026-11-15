package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.dto.response.customer.CompanyCustomerDetailResponse;
import com.example.vivuviet.dto.response.customer.CompanyCustomerResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.BookingRepository;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.service.booking.BookingServiceImpl;
import com.example.vivuviet.service.customer.CompanyCustomerServiceImpl;
import com.example.vivuviet.util.Enums.BookingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyCustomerServiceImplTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private TicketCollectionRepository ticketCollectionRepository;
    @Mock private BookingServiceImpl bookingService;

    @InjectMocks private CompanyCustomerServiceImpl customerService;

    private UUID companyId;
    private UserAccount customer;
    private Booking booking;
    private Ticket ticket;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        customer = new UserAccount();
        customer.setId(UUID.randomUUID());
        customer.setFullName("Pham Van C");
        customer.setPhone("0933445566");
        customer.setEmail("c@test.vn");

        booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setCustomer(customer);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setCreatedAt(OffsetDateTime.now(ZoneOffset.UTC));

        ticket = new Ticket();
        ticket.setId(UUID.randomUUID());
        ticket.setBooking(booking);
        ticket.setFareAmount(180_000L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listCustomers_aggregatesConfirmedSpendAndFiltersByKeyword() {
        when(bookingRepository.findAll(any(Specification.class))).thenReturn(List.of(booking));
        when(ticketRepository.findAllByBookingIds(List.of(booking.getId()))).thenReturn(List.of(ticket));

        List<CompanyCustomerResponse> all = customerService.listCustomers(companyId, "pham");
        assertThat(all).hasSize(1);
        assertThat(all.get(0).getTotalSpentAmount()).isEqualTo(180_000L);
        assertThat(all.get(0).getConfirmedBookingCount()).isEqualTo(1L);

        List<CompanyCustomerResponse> unmatched = customerService.listCustomers(companyId, "khong-ton-tai");
        assertThat(unmatched).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void listCustomers_noBookings_returnsEmpty() {
        when(bookingRepository.findAll(any(Specification.class))).thenReturn(List.of());
        assertThat(customerService.listCustomers(companyId, null)).isEmpty();
    }

    @Test
    void getCustomerDetail_returnsSummaryAndBookings() {
        when(bookingRepository.findAllByCompanyAndCustomer(companyId, customer.getId())).thenReturn(List.of(booking));
        when(ticketRepository.findAllByBookingIds(List.of(booking.getId()))).thenReturn(List.of(ticket));
        when(ticketCollectionRepository.findAllByTicketIdInWithCollector(List.of(ticket.getId()))).thenReturn(List.of());
        when(bookingService.toBookingResponse(any(), any(), any(), any())).thenReturn(BookingResponse.builder().id(booking.getId()).build());

        CompanyCustomerDetailResponse detail = customerService.getCustomerDetail(companyId, customer.getId());
        assertThat(detail.getCustomer().getFullName()).isEqualTo("Pham Van C");
        assertThat(detail.getBookings()).hasSize(1);
    }

    @Test
    void getCustomerDetail_noBookings_throwsNotFound() {
        when(bookingRepository.findAllByCompanyAndCustomer(companyId, customer.getId())).thenReturn(List.of());
        assertThatThrownBy(() -> customerService.getCustomerDetail(companyId, customer.getId()))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Không tìm thấy");
    }
}
