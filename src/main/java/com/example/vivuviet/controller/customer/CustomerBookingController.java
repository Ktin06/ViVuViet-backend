package com.example.vivuviet.controller.customer;

import com.example.vivuviet.dto.request.BaseRequest;
import com.example.vivuviet.dto.request.booking.CancelBookingRequest;
import com.example.vivuviet.dto.request.booking.CreateBookingRequest;
import com.example.vivuviet.dto.response.BaseResponse;
import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.security.CompanyAuthorization;
import com.example.vivuviet.service.booking.BookingService;
import com.example.vivuviet.util.Enums.BookingStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/me/bookings")
@RequiredArgsConstructor
public class CustomerBookingController {

    private final BookingService bookingService;

    @PostMapping
    public BaseResponse<BookingResponse> createBooking(
            Authentication authentication,
            @Valid @RequestBody BaseRequest<CreateBookingRequest> request
    ) {
        return BaseResponse.ok(bookingService.createBooking(
                CompanyAuthorization.requireUser(authentication), request.getWsRequest()));
    }

    @GetMapping
    public BaseResponse<PageResponse<BookingResponse>> listMyBookings(
            Authentication authentication,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false) UUID routeId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return BaseResponse.ok(bookingService.listCustomerBookings(
                CompanyAuthorization.requireUser(authentication), status, routeId, q, page, size));
    }

    @GetMapping("/{bookingId}")
    public BaseResponse<BookingResponse> getMyBooking(
            Authentication authentication,
            @PathVariable UUID bookingId
    ) {
        return BaseResponse.ok(bookingService.getCustomerBooking(
                CompanyAuthorization.requireUser(authentication), bookingId));
    }

    @PostMapping("/{bookingId}/confirm")
    public BaseResponse<BookingResponse> confirmBooking(
            Authentication authentication,
            @PathVariable UUID bookingId
    ) {
        return BaseResponse.ok(bookingService.confirmBooking(
                CompanyAuthorization.requireUser(authentication), bookingId));
    }

    @PostMapping("/{bookingId}/cancel")
    public BaseResponse<BookingResponse> cancelBooking(
            Authentication authentication,
            @PathVariable UUID bookingId,
            @RequestBody(required = false) BaseRequest<CancelBookingRequest> request
    ) {
        CancelBookingRequest payload = request != null ? request.getWsRequest() : null;
        return BaseResponse.ok(bookingService.cancelCustomerBooking(
                CompanyAuthorization.requireUser(authentication), bookingId, payload));
    }
}
