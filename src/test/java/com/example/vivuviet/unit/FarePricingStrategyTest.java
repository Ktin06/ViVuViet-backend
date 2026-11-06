package com.example.vivuviet.unit;

import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.strategy.pricing.HolidaySurchargeFareStrategy;
import com.example.vivuviet.strategy.pricing.TripFarePricingStrategy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FarePricingStrategyTest {

    @Test
    void tripFarePricingStrategy_returnsExactTripBaseFare() {
        TripFarePricingStrategy strategy = new TripFarePricingStrategy();
        Trip trip = new Trip();
        trip.setFareAmount(250_000L);
        TripSeat seat = new TripSeat();

        assertThat(strategy.getStrategyCode()).isEqualTo("TRIP_BASE_FARE");
        assertThat(strategy.calculateSeatFare(trip, seat)).isEqualTo(250_000L);
    }

    @Test
    void holidaySurchargeFareStrategy_applies20PercentSurcharge() {
        HolidaySurchargeFareStrategy strategy = new HolidaySurchargeFareStrategy();
        Trip trip = new Trip();
        trip.setFareAmount(250_000L);
        TripSeat seat = new TripSeat();

        assertThat(strategy.getStrategyCode()).isEqualTo("HOLIDAY_SURCHARGE");
        assertThat(strategy.calculateSeatFare(trip, seat)).isEqualTo(300_000L);
    }
}
