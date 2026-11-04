package com.example.vivuviet.strategy.pricing;

import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.trip.Trip;

/**
 * Strategy Pattern: Chính sách tính giá vé cho từng ghế trên chuyến xe.
 */
public interface FarePricingStrategy {

    String getStrategyCode();

    long calculateSeatFare(Trip trip, TripSeat seat);
}
