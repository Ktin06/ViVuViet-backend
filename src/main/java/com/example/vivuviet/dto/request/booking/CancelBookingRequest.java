package com.example.vivuviet.dto.request.booking;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CancelBookingRequest {

    @Size(max = 500, message = "Lý do hủy tối đa 500 ký tự")
    private String reason;
}
