package com.example.vivuviet.dto.request.driver;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RejectTripRequest {

    @NotBlank(message = "Vui lòng nhập lý do từ chối chuyến")
    @Size(max = 500)
    private String reason;
}
