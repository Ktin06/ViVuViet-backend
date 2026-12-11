package com.example.vivuviet.controller.company;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.booking.CancelBookingRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.dto.response.booking.CompanyBookingDetailResponse;
import com.example.vivuviet.dto.response.booking.CompanyBookingListResponse;
import com.example.vivuviet.security.CompanyAuthorization;
import com.example.vivuviet.service.booking.BookingService;
import com.example.vivuviet.util.Enums.BookingViewStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/bus-companies/{companyId}/bookings")
@RequiredArgsConstructor
public class CompanyBookingController {

    private final BookingService bookingService;

    @GetMapping
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyBookingListResponse> listBookings(
            @PathVariable UUID companyId,
            @RequestParam(required = false) BookingViewStatus viewStatus,
            @RequestParam(required = false) UUID routeId,
            @RequestParam(required = false) UUID tripId,
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate departureFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate departureTo,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return BaseResponse.ok(bookingService.listCompanyBookings(
                companyId, viewStatus, routeId, tripId, customerId,
                fromDate, toDate, departureFrom, departureTo, q, page, size));
    }

    @GetMapping("/{bookingId}")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<CompanyBookingDetailResponse> getBookingDetail(
            @PathVariable UUID companyId,
            @PathVariable UUID bookingId
    ) {
        return BaseResponse.ok(bookingService.getCompanyBookingDetail(companyId, bookingId));
    }

    @PostMapping("/{bookingId}/cancel")
    @PreAuthorize("@companyAuth.isAdmin(authentication, #companyId)")
    public BaseResponse<BookingResponse> cancelBooking(
            @PathVariable UUID companyId,
            @PathVariable UUID bookingId,
            @Valid @RequestBody BaseRequest<CancelBookingRequest> request,
            Authentication authentication
    ) {
        return BaseResponse.ok(bookingService.cancelCompanyBooking(
                companyId, bookingId, request.getWsRequest(), CompanyAuthorization.requireUser(authentication)));
    }
}
