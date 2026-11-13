package com.example.vivuviet.dto.response.customer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyCustomerResponse {

    private UUID customerId;
    private String fullName;
    private String phone;
    private String email;
    private long bookingCount;
    private long confirmedBookingCount;
    private long totalSpentAmount;
    private OffsetDateTime lastBookingAt;
}
