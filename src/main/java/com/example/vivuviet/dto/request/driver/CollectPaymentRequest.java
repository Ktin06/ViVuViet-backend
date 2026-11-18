package com.example.vivuviet.dto.request.driver;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CollectPaymentRequest {

    @NotNull(message = "Số tiền thu không được để trống")
    @Positive(message = "Số tiền thu phải lớn hơn 0")
    private Long collectedAmount;
}
