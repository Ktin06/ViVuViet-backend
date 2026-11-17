package com.example.vivuviet.dto.request.vehicle;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class ConfigureVehicleSeatsRequest {

    @Size(max = 120)
    private String layoutName;

    @NotEmpty(message = "Danh sách ghế không được để trống")
    private List<@Valid SeatItem> seats;

    @Getter
    @Setter
    @NoArgsConstructor
    public static class SeatItem {

        @NotBlank(message = "Mã ghế không được để trống")
        @Size(max = 20)
        private String seatCode;

        @NotNull(message = "Hàng ghế không được để trống")
        @Min(value = 1, message = "Hàng ghế phải >= 1")
        private Integer rowNo;

        @NotNull(message = "Cột ghế không được để trống")
        @Min(value = 1, message = "Cột ghế phải >= 1")
        private Integer columnNo;
    }
}
