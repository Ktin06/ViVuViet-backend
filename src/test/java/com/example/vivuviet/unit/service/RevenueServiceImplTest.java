package com.example.vivuviet.unit.service;

import com.example.vivuviet.dto.response.dashboard.RevenueOverviewResponse;
import com.example.vivuviet.entity.booking.Booking;
import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.entity.route.Area;
import com.example.vivuviet.entity.route.Route;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.exception.ApplicationException;
import com.example.vivuviet.repository.booking.TicketCollectionRepository;
import com.example.vivuviet.repository.booking.TicketRepository;
import com.example.vivuviet.repository.company.BusCompanyRepository;
import com.example.vivuviet.repository.trip.TripRepository;
import com.example.vivuviet.service.dashboard.RevenueServiceImpl;
import com.example.vivuviet.util.Enums.TicketStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RevenueServiceImplTest {

    @Mock private BusCompanyRepository busCompanyRepository;
    @Mock private TripRepository tripRepository;
    @Mock private TicketRepository ticketRepository;
    @Mock private TicketCollectionRepository ticketCollectionRepository;

    @InjectMocks private RevenueServiceImpl revenueService;

    private UUID companyId;
    private BusCompany company;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        company = new BusCompany();
        company.setId(companyId);
        company.setTimezone("Asia/Ho_Chi_Minh");
    }

    @Test
    void getRevenueOverview_fromAfterTo_throwsBadRequest() {
        when(busCompanyRepository.findById(companyId)).thenReturn(Optional.of(company));
        assertThatThrownBy(() -> revenueService.getRevenueOverview(
                companyId, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 5), null, null))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("Ngày bắt đầu");
    }

}
