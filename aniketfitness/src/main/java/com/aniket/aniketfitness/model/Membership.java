package com.aniket.aniketfitness.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Client membership plan & activation state stored in client_membership. */
@Entity
@Table(name = "client_membership")
public class Membership {
    public enum Status { ACTIVE, INACTIVE, EXPIRED }

    @Id
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID id;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "client_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID clientId;

    @Column(name = "plan_name", nullable = false, length = 80)
    private String planName = "Monthly Membership";

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "last_paid_at")
    private LocalDate lastPaidAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.INACTIVE;

    @Column(name = "delay_days", nullable = false)
    private Integer delayDays = 0;

    @Column(name = "delay_payment_until")
    private LocalDate delayPaymentUntil;

    @Column(name = "delay_note", length = 255)
    private String delayNote;

    @Column(name = "delayed_at")
    private LocalDate delayedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getClientId() { return clientId; }
    public void setClientId(UUID clientId) { this.clientId = clientId; }
    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public LocalDate getLastPaidAt() { return lastPaidAt; }
    public void setLastPaidAt(LocalDate lastPaidAt) { this.lastPaidAt = lastPaidAt; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Integer getDelayDays() { return delayDays != null ? delayDays : 0; }
    public void setDelayDays(Integer delayDays) { this.delayDays = delayDays != null ? delayDays : 0; }
    public LocalDate getDelayPaymentUntil() { return delayPaymentUntil; }
    public void setDelayPaymentUntil(LocalDate delayPaymentUntil) { this.delayPaymentUntil = delayPaymentUntil; }
    public String getDelayNote() { return delayNote; }
    public void setDelayNote(String delayNote) { this.delayNote = delayNote; }
    public LocalDate getDelayedAt() { return delayedAt; }
    public void setDelayedAt(LocalDate delayedAt) { this.delayedAt = delayedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
