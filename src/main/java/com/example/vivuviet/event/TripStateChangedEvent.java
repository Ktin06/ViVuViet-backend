package com.example.vivuviet.event;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.util.Enums.TripHistoryEventType;

import java.time.OffsetDateTime;

/**
 * Observer Pattern (Subject event): published whenever a trip transitions state
 * or undergoes a major operational action.
 */
public record TripStateChangedEvent(
        Trip trip,
        TripHistoryEventType eventType,
        OffsetDateTime occurredAt,
        UserAccount actor,
        String description
) {
}
