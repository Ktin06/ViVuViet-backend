package com.example.vivuviet.dto.request.trip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CancelTripRequest {

    @NotBlank(message = "Lý do hủy chuyến không được để trống")
    @Size(max = 500)
    private String reason;

    @Size(max = 2000)
    private String description;
}
