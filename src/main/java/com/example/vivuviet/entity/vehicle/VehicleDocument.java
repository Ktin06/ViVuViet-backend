package com.example.vivuviet.entity.vehicle;

import com.example.vivuviet.entity.common.BaseEntity;
import com.example.vivuviet.util.Enums.VehicleDocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(
        name = "vehicle_documents",
        uniqueConstraints = @UniqueConstraint(name = "uk_vehicle_documents_type", columnNames = {"vehicle_id", "document_type"}),
        indexes = @Index(name = "ix_vehicle_documents_expires", columnList = "document_type, expires_on")
)
@Getter
@Setter
@NoArgsConstructor
public class VehicleDocument extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 40)
    private VehicleDocumentType documentType;

    @Column(name = "document_number", length = 120)
    private String documentNumber;

    @Column(name = "issuer", length = 120)
    private String issuer;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "issued_on")
    private LocalDate issuedOn;

    @Column(name = "expires_on")
    private LocalDate expiresOn;
}
