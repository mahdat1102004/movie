package com.movie.payment_service.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "incidents", indexes = {
        @Index(name = "idx_incident_status", columnList = "status, created_at"),
        @Index(name = "idx_incident_booking", columnList = "booking_id"),
        @Index(name = "idx_incident_txn", columnList = "txn_ref")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Incident {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IncidentType type;

    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IncidentStatus status;

    @Column(nullable = false)
    private String title;

    @Column(name = "booking_id", length = 36)
    private String bookingId;

    @Column(name = "txn_ref", length = 40)
    private String txnRef;

    @Column(name = "user_id", length = 36)
    private String userId;

    @Column(name = "user_name", length = 100)
    private String userName;

    private Long amount;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "source_service", length = 50)
    private String sourceService;

    @Column(name = "source_queue", length = 100)
    private String sourceQueue;

    @Column(name = "routing_key", length = 100)
    private String routingKey;

    @Column(columnDefinition = "TEXT")
    private String payload;

    @Column(nullable = false)
    @Builder.Default
    private int occurrences = 1;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolution_note", length = 1000)
    private String resolutionNote;

    @OneToMany(mappedBy = "incident", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, id ASC")
    @Builder.Default
    private List<IncidentAction> actions = new ArrayList<>();

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage == null || errorMessage.length() <= 1000 ? errorMessage : errorMessage.substring(0, 1000);
    }
}
