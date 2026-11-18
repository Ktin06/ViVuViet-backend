package com.example.vivuviet.dto.request.vehicle;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class VehicleDocumentRequest {

    @Size(max = 120)
    private String documentNumber;

    @Size(max = 120)
    private String issuer;

    @Size(max = 255)
    private String description;

    private LocalDate issuedOn;

    private LocalDate expiresOn;
}
