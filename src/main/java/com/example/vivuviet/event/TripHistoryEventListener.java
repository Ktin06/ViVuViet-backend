package com.example.vivuviet.event;

import com.example.vivuviet.entity.trip.TripHistoryEvent;
import com.example.vivuviet.repository.trip.TripHistoryEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Observer Pattern (Concrete Observer): listens to TripStateChangedEvent and appends
 * an immutable timeline entry to trip_history_events.
 */
@Component
@RequiredArgsConstructor
public class TripHistoryEventListener {

    private final TripHistoryEventRepository tripHistoryEventRepository;

    @EventListener
    public void onTripStateChanged(TripStateChangedEvent event) {
        TripHistoryEvent record = new TripHistoryEvent();
        record.setTrip(event.trip());
        record.setEventType(event.eventType());
        record.setOccurredAt(event.occurredAt() != null ? event.occurredAt() : OffsetDateTime.now(ZoneOffset.UTC));
        record.setActorUser(event.actor());
        record.setDescription(event.description());
        tripHistoryEventRepository.save(record);
    }
}
