package com.example.vivuviet.strategy.pricing;

import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.trip.Trip;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Chiến lược mặc định: áp dụng trực tiếp trips.fare_amount của chuyến xe.
 */
@Component
@Primary
public class TripFarePricingStrategy implements FarePricingStrategy {

    @Override
    public String getStrategyCode() {
        return "TRIP_BASE_FARE";
    }

    @Override
    public long calculateSeatFare(Trip trip, TripSeat seat) {
        return trip.getFareAmount();
    }
}
