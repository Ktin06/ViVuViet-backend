package com.example.vivuviet.dto.request.trip;

import jakarta.validation.constraints.Min;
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
public class UpdateTripRequest {

    /** Tuyến mới của chuyến nháp; không gửi thì giữ nguyên tuyến hiện tại. */
    private UUID routeId;

    /** Xe và tài xế mới, xét cùng giờ mới trong một lần lưu; không gửi thì giữ nguyên phân công hiện tại. */
    private UUID vehicleId;
    private UUID driverId;

    @Size(max = 40)
    private String tripCode;

    private OffsetDateTime departureAt;
    private OffsetDateTime expectedArrivalAt;
    private OffsetDateTime bookingCutoffAt;

    @Positive(message = "Giá vé phải lớn hơn 0")
    private Long fareAmount;

    @Min(value = 0, message = "Tiền công tài xế không được âm")
    private Long driverWage;
}
