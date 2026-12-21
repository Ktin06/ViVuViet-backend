package com.example.vivuviet.unit;

import com.example.vivuviet.entity.booking.TripSeat;
import com.example.vivuviet.entity.trip.Trip;
import com.example.vivuviet.strategy.pricing.FarePricingStrategy;
import com.example.vivuviet.strategy.pricing.TripFarePricingStrategy;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE-P12 (F-23 — phương án docs base-fare-only theo yêu cầu chủ dự án):
 * - Context chỉ đăng ký duy nhất FarePricingStrategy = TripFarePricingStrategy (giá vé = trips.fare_amount).
 * - Không còn bean HolidaySurchargeFareStrategy; không có property app.pricing.strategy.
 * - Test cũ TripFarePricingStrategyTest/FarePricingStrategyTest vẫn xanh, không đổi hành vi mặc định.
 */
class PricingStrategySelectionIntegrationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TripFarePricingStrategy.class);

    @Test
    void contextRegistersSingleBaseFareStrategy() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(FarePricingStrategy.class);
            assertThat(context.getBean(FarePricingStrategy.class)).isInstanceOf(TripFarePricingStrategy.class);
            assertThat(context.getBean(FarePricingStrategy.class).getStrategyCode()).isEqualTo("TRIP_BASE_FARE");
        });
    }

    @Test
    void defaultStrategyChargesTripBaseFare() {
        FarePricingStrategy strategy = new TripFarePricingStrategy();
        Trip trip = new Trip();
        trip.setFareAmount(200_000L);
        TripSeat seat = new TripSeat();
        seat.setSeatCode("A1");

        assertThat(strategy.calculateSeatFare(trip, seat)).isEqualTo(200_000L);
    }

    @Test
    void baseFareStrategy_isDefaultWithoutAnyPricingProperty() {
        runner.withPropertyValues("app.pricing.strategy=HOLIDAY_SURCHARGE").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(FarePricingStrategy.class);
            assertThat(context.getBean(FarePricingStrategy.class).getStrategyCode()).isEqualTo("TRIP_BASE_FARE");
        });
    }
}
