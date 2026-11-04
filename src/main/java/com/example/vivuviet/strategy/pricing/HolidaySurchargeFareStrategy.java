package com.example.vivuviet.strategy.pricing;

import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.trip.Trip;
import org.springframework.stereotype.Component;

/**
 * Chiến lược mở rộng mẫu: phụ thu ngày lễ (+20%) không cần sửa BookingService.
 */
@Component
public class HolidaySurchargeFareStrategy implements FarePricingStrategy {

    private static final double SURCHARGE_MULTIPLIER = 1.20;

    @Override
    public String getStrategyCode() {
        return "HOLIDAY_SURCHARGE";
    }

    @Override
    public long calculateSeatFare(Trip trip, TripSeat seat) {
        return Math.round(trip.getFareAmount() * SURCHARGE_MULTIPLIER);
    }
}
