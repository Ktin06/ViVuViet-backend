package com.example.vivuviet.service.driver;

import com.example.vivuviet.dto.request.driver.CollectPaymentRequest;
import com.example.vivuviet.dto.request.driver.CreateIncidentRequest;
import com.example.vivuviet.dto.request.driver.RejectTripRequest;
import com.example.vivuviet.dto.request.driver.UpdateAssignmentStatusRequest;
import com.example.vivuviet.dto.request.driver.UpdateDriverProfileRequest;
import com.example.vivuviet.dto.request.driver.UpdatePassengerStatusRequest;
import com.example.vivuviet.dto.request.driver.UpdateTripStatusRequest;
import com.example.vivuviet.dto.response.booking.TicketResponse;
import com.example.vivuviet.dto.response.driver.CompanyDriverResponse;
import com.example.vivuviet.dto.response.driver.DriverTripResponse;
import com.example.vivuviet.dto.response.driver.DriverVehicleOverviewResponse;
import com.example.vivuviet.entity.auth.UserAccount;
import com.example.vivuviet.util.Enums.TripStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface DriverService {

    CompanyDriverResponse getMyDriverProfile(UserAccount user);

    CompanyDriverResponse updateMyDriverProfile(UserAccount user, UpdateDriverProfileRequest request);

    List<DriverTripResponse> listMyDriverTrips(UserAccount user, LocalDate from, LocalDate to, TripStatus status);

    DriverTripResponse getMyDriverTripDetail(UserAccount user, UUID tripId);

    DriverTripResponse acceptTrip(UserAccount user, UUID tripId);

    DriverTripResponse rejectTrip(UserAccount user, UUID tripId, RejectTripRequest request);

    DriverTripResponse updateAssignmentStatus(UserAccount user, UUID tripId, UpdateAssignmentStatusRequest request);

    DriverTripResponse updateTripStatus(UserAccount user, UUID tripId, UpdateTripStatusRequest request);

    TicketResponse updatePassengerStatus(UserAccount user, UUID tripId, UUID ticketId, UpdatePassengerStatusRequest request);

    TicketResponse collectPayment(UserAccount user, UUID tripId, UUID ticketId, CollectPaymentRequest request);

    DriverTripResponse.IncidentItem reportIncident(UserAccount user, UUID tripId, CreateIncidentRequest request);

    DriverVehicleOverviewResponse getMyDriverVehicle(UserAccount user);
}
