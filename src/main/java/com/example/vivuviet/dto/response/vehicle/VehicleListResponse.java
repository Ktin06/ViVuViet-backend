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
public class VehicleListResponse {

    private List<VehicleResponse> items;
    private Summary summary;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Summary {
        private long total;
        private long active;
        private long maintenance;
        private long retired;
        private List<Integer> capacities;
    }
}
