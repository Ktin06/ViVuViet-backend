package com.example.vivuviet.dto.response.booking;

import com.example.vivuviet.dto.response.trip.TripResponse;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.BookingViewStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingResponse {

    private UUID id;
    private String bookingCode;
    private UUID tripId;
    private UUID customerId;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private BookingStatus status;
    private BookingViewStatus viewStatus;
    private Long quotedTotalAmount;
    private String currency;
    private OffsetDateTime holdExpiresAt;
    private OffsetDateTime confirmedAt;
    private OffsetDateTime cancelledAt;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private UUID cancelledBy;
    private String cancellationReason;
    private OffsetDateTime createdAt;
    private TripResponse trip;
    private List<TicketResponse> tickets;
}
