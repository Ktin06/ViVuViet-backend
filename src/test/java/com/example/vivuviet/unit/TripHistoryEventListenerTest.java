package com.example.vivuviet.unit;

import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.entity.trip.TripHistoryEvent;
import com.example.vivuviet.event.TripHistoryEventListener;
import com.example.vivuviet.event.TripStateChangedEvent;
import com.example.vivuviet.repository.trip.TripHistoryEventRepository;
import com.example.vivuviet.util.Enums.TripHistoryEventType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class TripHistoryEventListenerTest {

    @Test
    void onTripStateChanged_savesHistoryRecordWithProvidedTimestamp() {
        TripHistoryEventRepository repo = mock(TripHistoryEventRepository.class);
        TripHistoryEventListener listener = new TripHistoryEventListener(repo);

        Trip trip = new Trip();
        UserAccount actor = new UserAccount();
        OffsetDateTime ts = OffsetDateTime.of(2026, 12, 10, 8, 30, 0, 0, ZoneOffset.UTC);

        listener.onTripStateChanged(new TripStateChangedEvent(
                trip, TripHistoryEventType.STARTED, ts, actor, "Xe đã xuất bến"
        ));

        ArgumentCaptor<TripHistoryEvent> captor = ArgumentCaptor.forClass(TripHistoryEvent.class);
        verify(repo).save(captor.capture());

        TripHistoryEvent saved = captor.getValue();
        assertThat(saved.getTrip()).isSameAs(trip);
        assertThat(saved.getEventType()).isEqualTo(TripHistoryEventType.STARTED);
        assertThat(saved.getOccurredAt()).isEqualTo(ts);
        assertThat(saved.getActorUser()).isSameAs(actor);
        assertThat(saved.getDescription()).isEqualTo("Xe đã xuất bến");
    }

    @Test
    void onTripStateChanged_defaultsOccurredAtWhenNull() {
        TripHistoryEventRepository repo = mock(TripHistoryEventRepository.class);
        TripHistoryEventListener listener = new TripHistoryEventListener(repo);

        listener.onTripStateChanged(new TripStateChangedEvent(
                new Trip(), TripHistoryEventType.CREATED, null, null, "Khởi tạo chuyến"
        ));

        ArgumentCaptor<TripHistoryEvent> captor = ArgumentCaptor.forClass(TripHistoryEvent.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getOccurredAt()).isNotNull();
    }
}
