package com.example.vivuviet.repository.trip;

import com.example.vivuviet.entity.trip.TripHistoryEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TripHistoryEventRepository extends JpaRepository<TripHistoryEvent, UUID> {

    @Query("""
            select e from TripHistoryEvent e
            left join fetch e.actorUser
            where e.trip.id = :tripId
            order by e.occurredAt asc
            """)
    List<TripHistoryEvent> findAllByTripIdOrderByOccurredAtAsc(@Param("tripId") UUID tripId);

    void deleteByTripId(UUID tripId);
}
