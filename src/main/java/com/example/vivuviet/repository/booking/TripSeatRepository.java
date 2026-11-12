package com.example.vivuviet.repository.booking;

import com.example.vivuviet.entity.booking.TripSeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripSeatRepository extends JpaRepository<TripSeat, UUID> {

    List<TripSeat> findAllByTripIdOrderByRowNoAscColumnNoAsc(UUID tripId);

    Optional<TripSeat> findByIdAndTripId(UUID id, UUID tripId);

    long countByTripId(UUID tripId);

    @Query("select ts.trip.id as tripId, count(ts.id) as seatCount from TripSeat ts where ts.trip.id in :tripIds group by ts.trip.id")
    List<TripSeatCountProjection> countByTripIds(@Param("tripIds") Collection<UUID> tripIds);

    @Modifying
    @Query("delete from TripSeat ts where ts.trip.id = :tripId")
    void deleteByTripId(@Param("tripId") UUID tripId);

    interface TripSeatCountProjection {
        UUID getTripId();
        long getSeatCount();
    }
}
