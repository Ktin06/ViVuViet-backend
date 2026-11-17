package com.example.vivuviet.dto.response.vehicle;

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
public class VehicleDetailResponse {

    private VehicleResponse vehicle;
    private VehicleSeatLayoutResponse seatLayout;
    private List<VehicleDocumentResponse> documents;
}
