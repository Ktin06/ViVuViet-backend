package com.example.vivuviet.dto.response.customer;

import com.example.vivuviet.dto.response.booking.BookingResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyCustomerDetailResponse {

    private CompanyCustomerResponse customer;
    private List<BookingResponse> bookings;
}
