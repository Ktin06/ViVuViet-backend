package com.example.vivuviet.dto.response.booking;

import com.example.vivuviet.util.Enums.PassengerTripStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketResponse {

    private UUID id;
    private String ticketCode;
    private UUID seatId;
    private String seatCode;
    private Integer rowNo;
    private Integer columnNo;
    private String passengerName;
    private String passengerPhone;
    private String pickupAddress;
    private String dropoffAddress;
    private Long fareAmount;
    private TicketStatus status;
    private PassengerTripStatus passengerTripStatus;
    private OffsetDateTime boardedAt;
    private OffsetDateTime completedAt;
    private Boolean paymentCollected;
    private Long collectedAmount;
    private OffsetDateTime collectedAt;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private UUID collectedBy;
}
