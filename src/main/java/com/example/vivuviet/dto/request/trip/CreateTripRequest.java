package com.example.vivuviet.dto.request.trip;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class CreateTripRequest {

    @NotNull(message = "Tuyến đường không được để trống")
    private UUID routeId;

    @NotBlank(message = "Mã chuyến không được để trống")
    @Size(max = 40)
    private String tripCode;

    @NotNull(message = "Giờ khởi hành không được để trống")
    private OffsetDateTime departureAt;

    @NotNull(message = "Giờ đến dự kiến không được để trống")
    private OffsetDateTime expectedArrivalAt;

    private OffsetDateTime bookingCutoffAt;

    @Positive(message = "Giá vé phải lớn hơn 0")
    private Long fareAmount;

    @Min(value = 0, message = "Tiền công tài xế không được âm")
    private Long driverWage;
}
