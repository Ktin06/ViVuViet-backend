package com.example.vivuviet.dto.response.vehicle;

import com.example.vivuviet.util.Enums.VehicleDocumentStatus;
import com.example.vivuviet.util.Enums.VehicleDocumentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleDocumentResponse {

    private UUID id;
    private VehicleDocumentType documentType;
    private String documentNumber;
    private String issuer;
    private String description;
    private LocalDate issuedOn;
    private LocalDate expiresOn;
    private VehicleDocumentStatus status;
}
