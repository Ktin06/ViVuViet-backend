package com.example.vivuviet.dto.request.booking;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class CreateBookingRequest {

    @NotNull(message = "Chuyến xe không được để trống")
    private UUID tripId;

    @NotBlank(message = "Tên người liên hệ không được để trống")
    @Size(max = 120)
    private String contactName;

    @NotBlank(message = "Số điện thoại liên hệ không được để trống")
    @Pattern(regexp = "^\\+?[0-9]{9,15}$", message = "Số điện thoại không hợp lệ")
    private String contactPhone;

    @Email(message = "Email không hợp lệ")
    @Size(max = 255)
    private String contactEmail;

    @NotEmpty(message = "Cần ít nhất 1 hành khách")
    @Size(min = 1, max = 8, message = "Mỗi đơn đặt tối đa 8 hành khách")
    private List<@Valid PassengerItem> passengers;

    @Getter
    @Setter
    @NoArgsConstructor
    public static class PassengerItem {

        @NotNull(message = "Ghế không được để trống")
        private UUID seatId;

        @NotBlank(message = "Tên hành khách không được để trống")
        @Size(max = 120)
        private String passengerName;

        @Pattern(regexp = "^$|^\\+?[0-9]{9,15}$", message = "Số điện thoại không hợp lệ")
        private String passengerPhone;

        @NotBlank(message = "Điểm đón không được để trống")
        @Size(max = 500)
        private String pickupAddress;

        @NotBlank(message = "Điểm trả không được để trống")
        @Size(max = 500)
        private String dropoffAddress;
    }
}
