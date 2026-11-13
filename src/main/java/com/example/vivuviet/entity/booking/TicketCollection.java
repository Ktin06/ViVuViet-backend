package com.example.vivuviet.entity.booking;

import com.example.vivuviet.entity.auth.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "ticket_collections",
        indexes = @Index(name = "ix_ticket_collections_collector", columnList = "collected_by, collected_at")
)
@Getter
@Setter
@NoArgsConstructor
public class TicketCollection {

    @Id
    @Column(name = "ticket_id", nullable = false)
    private UUID ticketId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @Column(name = "collected_amount", nullable = false)
    private Long collectedAmount;

    @Column(name = "collected_at", nullable = false)
    private OffsetDateTime collectedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "collected_by", nullable = false)
    private UserAccount collectedBy;
}
