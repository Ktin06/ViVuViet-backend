package com.example.vivuviet.repository.booking;

import com.example.vivuviet.entity.booking.Ticket;
import com.example.vivuviet.util.Enums.TicketStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    boolean existsByTicketCode(String ticketCode);

    @Query("""
            select t from Ticket t
            join fetch t.tripSeat
            join fetch t.booking
            where t.booking.id = :bookingId
            order by t.createdAt asc
            """)
    List<Ticket> findAllByBookingId(@Param("bookingId") UUID bookingId);

    /** Khóa các vé của đơn theo thứ tự id. Phải gọi trước khi đọc vé và khoản thu trong cùng transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.booking.id = :bookingId order by t.id")
    List<Ticket> findAllByBookingIdForUpdate(@Param("bookingId") UUID bookingId);

    @Query("""
            select t from Ticket t
            join fetch t.tripSeat
            join fetch t.booking
            where t.booking.id in :bookingIds
            order by t.createdAt asc
            """)
    List<Ticket> findAllByBookingIds(@Param("bookingIds") Collection<UUID> bookingIds);

    @Query("""
            select t from Ticket t
            join fetch t.tripSeat
            join fetch t.booking b
            where b.trip.id = :tripId and t.status in :statuses
            """)
    List<Ticket> findAllByTripIdAndStatuses(
            @Param("tripId") UUID tripId,
            @Param("statuses") Collection<TicketStatus> statuses);

    @Query("""
            select t from Ticket t
            join fetch t.tripSeat
            join fetch t.booking b
            where t.id = :ticketId and b.trip.id = :tripId
            """)
    Optional<Ticket> findByIdAndTripId(@Param("ticketId") UUID ticketId, @Param("tripId") UUID tripId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t join fetch t.booking b where t.id = :ticketId and b.trip.id = :tripId")
    Optional<Ticket> findByIdAndTripIdForUpdate(@Param("ticketId") UUID ticketId,
                                                @Param("tripId") UUID tripId);

    @Query("""
            select b.trip.id as tripId, t.status as status, count(t.id) as ticketCount
            from Ticket t
            join t.booking b
            where b.trip.id in :tripIds
              and (t.status = 'CONFIRMED' or (t.status = 'HOLDING' and b.holdExpiresAt > :now))
            group by b.trip.id, t.status
            """)
    List<TripTicketStatusCountProjection> countActiveByTripIdsAt(
            @Param("tripIds") Collection<UUID> tripIds, @Param("now") OffsetDateTime now);

    /** Giữ chỗ đã quá hạn không còn chiếm ghế, dù trạng thái trong DB chưa được chuyển sang EXPIRED (AC-59.2). */
    default List<TripTicketStatusCountProjection> countActiveByTripIds(Collection<UUID> tripIds) {
        return countActiveByTripIdsAt(tripIds, OffsetDateTime.now(ZoneOffset.UTC));
    }

    @Query("""
            select t from Ticket t
            join fetch t.booking b
            join fetch b.trip tr
            join fetch tr.route r
            where r.company.id = :companyId
              and tr.departureAt >= :fromAt
              and tr.departureAt < :toAt
              and (cast(:routeId as uuid) is null or r.id = :routeId)
            """)
    List<Ticket> findAllForCompanyTripsInRange(
            @Param("companyId") UUID companyId,
            @Param("fromAt") java.time.OffsetDateTime fromAt,
            @Param("toAt") java.time.OffsetDateTime toAt,
            @Param("routeId") UUID routeId);

    interface TripTicketStatusCountProjection {
        UUID getTripId();
        TicketStatus getStatus();
        long getTicketCount();
    }
}
