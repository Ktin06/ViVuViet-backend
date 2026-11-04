package com.example.vivuviet.dto.response.trip;

import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.PassengerTripStatus;
import com.example.vivuviet.util.Enums.TicketStatus;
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
public class TripDetailResponse {

    private TripResponse trip;
    private String timezone;
    private String currency;
    private TripResponse.SeatSummary seats;
    private TripResponse.AssignmentSummary assignment;
    private int ticketCount;
    private int activeTicketCount;
    private List<PassengerItem> passengers;
    private List<TripIncidentResponse> incidents;
    private List<HistoryItem> history;
    private boolean historyComplete;
    private Actions actions;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PassengerItem {
        private UUID id;
        private String ticketCode;
        private UUID bookingId;
        private String bookingCode;
        private BookingStatus bookingStatus;
        private String contactName;
        private String contactPhone;
        private String passengerName;
        private String passengerPhone;
        private String pickupAddress;
        private String dropoffAddress;
        private UUID seatId;
        private String seatCode;
        private Long fareAmount;
        private Boolean paymentCollected;
        private Long collectedAmount;
        private OffsetDateTime collectedAt;
        private UUID collectedBy;
        private TicketStatus status;
        private PassengerTripStatus passengerTripStatus;
        private OffsetDateTime createdAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HistoryItem {
        private String eventType;
        private String title;
        private OffsetDateTime occurredAt;
        private UUID actorId;
        private String actorName;
        private String description;
        private String state;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Actions {
        private boolean canEdit;
        private boolean canAssign;
        private boolean canPublish;
        private boolean canCancel;
    }
}
