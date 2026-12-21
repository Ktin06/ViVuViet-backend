package com.example.vivuviet.unit;

import com.example.vivuviet.dto.request.booking.CreateBookingRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE-P06 (BUG-10, TC-VAL-03): validator DTO truc tiep —
 * contactPhone/passengerPhone phai dung regex ^\+?[0-9]{9,15}$ (khong khoang trang, dau cham/gach, chu).
 */
class CreateBookingRequestValidatorTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    @AfterAll
    static void tearDownValidator() {
        validator = null;
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "---",
            "abc",
            "   ",
            "12345",
            "+84 912 345 678",
            "0912 345 678",
            "0912.345.678",
            "091-234-5678",
            "09123456789012345",
            "+",
            "0912345678abc"
    })
    void contactPhone_rejectsMalformedValues(String phone) {
        CreateBookingRequest request = validRequest();
        request.setContactPhone(phone);

        Set<ConstraintViolation<CreateBookingRequest>> violations = validator.validate(request);

        assertThat(violations)
                .filteredOn(v -> v.getPropertyPath().toString().equals("contactPhone"))
                .extracting(ConstraintViolation::getMessage)
                .anyMatch(message -> message.equals("Số điện thoại không hợp lệ") || message.contains("không được để trống"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "0912345678",
            "+84912345678",
            "912345678",
            "123456789012345"
    })
    void contactPhone_acceptsNineToFifteenDigitsWithOptionalPlus(String phone) {
        CreateBookingRequest request = validRequest();
        request.setContactPhone(phone);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void contactPhone_missingOrBlank_rejectedByNotBlank() {
        CreateBookingRequest missing = validRequest();
        missing.setContactPhone(null);
        assertThat(validator.validate(missing))
                .filteredOn(v -> v.getPropertyPath().toString().equals("contactPhone"))
                .isNotEmpty();

        CreateBookingRequest blank = validRequest();
        blank.setContactPhone("   ");
        assertThat(validator.validate(blank))
                .filteredOn(v -> v.getPropertyPath().toString().equals("contactPhone"))
                .extracting(ConstraintViolation::getMessage)
                .contains("Số điện thoại liên hệ không được để trống");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "---",
            "abc",
            "12345",
            "+84 912 345 678",
            "09123456789012345"
    })
    void passengerPhone_rejectsMalformedValues(String phone) {
        CreateBookingRequest request = validRequest();
        request.getPassengers().get(0).setPassengerPhone(phone);

        assertThat(validator.validate(request))
                .filteredOn(v -> v.getPropertyPath().toString().endsWith("passengerPhone"))
                .extracting(ConstraintViolation::getMessage)
                .contains("Số điện thoại không hợp lệ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0912345678", "+84912345678"})
    void passengerPhone_acceptsValidNumber(String phone) {
        CreateBookingRequest request = validRequest();
        request.getPassengers().get(0).setPassengerPhone(phone);

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void passengerPhone_optionalNullOrBlank_isAccepted() {
        CreateBookingRequest withNull = validRequest();
        withNull.getPassengers().get(0).setPassengerPhone(null);
        assertThat(validator.validate(withNull)).isEmpty();

        CreateBookingRequest withEmpty = validRequest();
        withEmpty.getPassengers().get(0).setPassengerPhone("");
        assertThat(validator.validate(withEmpty)).isEmpty();
    }

    private CreateBookingRequest validRequest() {
        CreateBookingRequest.PassengerItem item = new CreateBookingRequest.PassengerItem();
        item.setSeatId(UUID.randomUUID());
        item.setPassengerName("Khách A");
        item.setPickupAddress("Bến xe Mỹ Đình");
        item.setDropoffAddress("Bến xe Ninh Bình");

        CreateBookingRequest request = new CreateBookingRequest();
        request.setTripId(UUID.randomUUID());
        request.setContactName("Khách A");
        request.setContactPhone("0912345678");
        request.setContactEmail("khach@test.vn");
        request.setPassengers(new ArrayList<>(List.of(item)));
        return request;
    }
}
