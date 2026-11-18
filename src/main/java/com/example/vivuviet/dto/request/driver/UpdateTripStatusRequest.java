package com.example.vivuviet.dto.request.driver;

import com.example.vivuviet.util.Enums.TripStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
public class UpdateTripStatusRequest {

    @NotNull(message = "Trạng thái chuyến không được để trống")
    private TripStatus status;

    private OffsetDateTime actualAt;
}
