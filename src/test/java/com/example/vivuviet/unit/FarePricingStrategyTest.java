package com.example.vivuviet.unit;

import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.trip.Trip;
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
    void tripFarePricingStrategy_ignoresSeatAndUsesTripFare() {
        TripFarePricingStrategy strategy = new TripFarePricingStrategy();
        Trip trip = new Trip();
        trip.setFareAmount(220_000L);
        TripSeat seat = new TripSeat();
        seat.setSeatCode("B2");

        assertThat(strategy.calculateSeatFare(trip, seat)).isEqualTo(220_000L);
    }

}
