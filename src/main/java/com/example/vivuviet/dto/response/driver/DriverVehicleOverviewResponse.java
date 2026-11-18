package com.example.vivuviet.dto.response.driver;

import com.example.vivuviet.dto.response.vehicle.VehicleDocumentResponse;
import com.example.vivuviet.dto.response.vehicle.VehicleResponse;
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
public class DriverVehicleOverviewResponse {

    private VehicleResponse vehicle;
    private List<VehicleDocumentResponse> documents;
    private List<CompanyDriverDetailResponse.RecentTripItem> recentTrips;
}
