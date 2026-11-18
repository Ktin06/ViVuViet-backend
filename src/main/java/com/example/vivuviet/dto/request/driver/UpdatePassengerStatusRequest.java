package com.example.vivuviet.dto.request.driver;

import com.example.vivuviet.util.Enums.PassengerTripStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdatePassengerStatusRequest {

    @NotNull(message = "Trạng thái hành khách không được để trống")
    private PassengerTripStatus status;
}
