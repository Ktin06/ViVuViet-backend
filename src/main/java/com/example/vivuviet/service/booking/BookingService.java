package com.example.vivuviet.service.booking;

import com.example.vivuviet.dto.request.booking.CancelBookingRequest;
import com.example.vivuviet.dto.request.booking.CreateBookingRequest;
import com.example.vivuviet.dto.response.PageResponse;
import com.example.vivuviet.dto.response.booking.BookingResponse;
import com.example.vivuviet.dto.response.booking.CompanyBookingDetailResponse;
import com.example.vivuviet.dto.response.booking.CompanyBookingListResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.util.Enums.BookingStatus;
import com.example.vivuviet.util.Enums.BookingViewStatus;

import java.time.LocalDate;
import java.util.UUID;

public interface BookingService {

    BookingResponse createBooking(UserAccount customer, CreateBookingRequest request);

    BookingResponse confirmBooking(UserAccount customer, UUID bookingId);

    BookingResponse cancelCustomerBooking(UserAccount customer, UUID bookingId, CancelBookingRequest request);

    PageResponse<BookingResponse> listCustomerBookings(
            UserAccount customer, BookingStatus status, UUID routeId, String q, int page, int size);

    BookingResponse getCustomerBooking(UserAccount customer, UUID bookingId);

    CompanyBookingListResponse listCompanyBookings(
            UUID companyId, BookingViewStatus viewStatus, UUID routeId, UUID tripId, UUID customerId,
            LocalDate fromDate, LocalDate toDate, LocalDate departureFrom, LocalDate departureTo,
            String q, int page, int size);

    CompanyBookingDetailResponse getCompanyBookingDetail(UUID companyId, UUID bookingId);

    BookingResponse cancelCompanyBooking(UUID companyId, UUID bookingId, CancelBookingRequest request, UserAccount actor);
}
