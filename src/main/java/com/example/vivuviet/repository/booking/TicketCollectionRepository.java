package com.example.vivuviet.repository.booking;

import com.example.vivuviet.entity.booking.TicketCollection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TicketCollectionRepository extends JpaRepository<TicketCollection, UUID> {

    @Query("select tc from TicketCollection tc join fetch tc.collectedBy where tc.ticketId in :ticketIds")
    List<TicketCollection> findAllByTicketIdInWithCollector(@Param("ticketIds") Collection<UUID> ticketIds);
}
