package com.aniket.aniketfitness.model;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "shared_video_access")
public class SharedVideoAccess {

    @Id
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "video_id", nullable = false,
            columnDefinition = "BINARY(16)")
    private UUID videoId;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "client_id", nullable = false,
            columnDefinition = "BINARY(16)")
    private UUID clientId;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "shared_by", nullable = false,
            columnDefinition = "BINARY(16)")
    private UUID sharedBy;

    @Column(name = "shared_at")
    private LocalDateTime sharedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @PrePersist
    public void onCreate() {
        if (id == null) id = UUID.randomUUID();

        if (sharedAt == null) {
            sharedAt = LocalDateTime.now(
                    java.time.ZoneOffset.UTC
            );
        }
    }

    public UUID getId() { return id; }
    public UUID getVideoId() { return videoId; }
    public UUID getClientId() { return clientId; }
    public UUID getSharedBy() { return sharedBy; }
    public LocalDateTime getSharedAt() { return sharedAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public LocalDateTime getRevokedAt() { return revokedAt; }

    public void setVideoId(UUID videoId) {
        this.videoId = videoId;
    }

    public void setClientId(UUID clientId) {
        this.clientId = clientId;
    }

    public void setSharedBy(UUID sharedBy) {
        this.sharedBy = sharedBy;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public void setRevokedAt(LocalDateTime revokedAt) {
        this.revokedAt = revokedAt;
    }
}