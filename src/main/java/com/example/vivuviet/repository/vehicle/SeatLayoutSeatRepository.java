package com.example.vivuviet.repository.vehicle;

import com.example.vivuviet.entity.vehicle.SeatLayoutSeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SeatLayoutSeatRepository extends JpaRepository<SeatLayoutSeat, UUID> {

    List<SeatLayoutSeat> findAllBySeatLayoutIdOrderByRowNoAscColumnNoAsc(UUID seatLayoutId);

    long countBySeatLayoutId(UUID seatLayoutId);

    @Modifying
    @Query("delete from SeatLayoutSeat s where s.seatLayout.id = :seatLayoutId")
    void deleteAllBySeatLayoutId(@Param("seatLayoutId") UUID seatLayoutId);
}
