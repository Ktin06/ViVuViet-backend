package com.example.vivuviet.dto.response.trip;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TripSeatResponse {

    private UUID id;
    private String seatCode;
    private String seatClass;
    private int deck;
    private int rowNo;
    private int columnNo;
    private boolean available;
}
