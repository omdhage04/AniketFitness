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
@Table(name = "training_video")
public class TrainingVideo {

    @Id
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "id", columnDefinition = "BINARY(16)")
    private UUID id;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "trainer_id", nullable = false,
            columnDefinition = "BINARY(16)")
    private UUID trainerId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(name = "muscle_group", length = 60)
    private String muscleGroup;

    @Column(name = "youtube_video_id", nullable = false, length = 11)
    private String youtubeVideoId;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) {
            createdAt = LocalDateTime.now(
                    java.time.ZoneOffset.UTC
            );
        }
    }

    public UUID getId() { return id; }
    public UUID getTrainerId() { return trainerId; }
    public String getTitle() { return title; }
    public String getMuscleGroup() { return muscleGroup; }
    public String getYoutubeVideoId() { return youtubeVideoId; }
    public boolean isActive() { return active; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setTrainerId(UUID trainerId) {
        this.trainerId = trainerId;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setMuscleGroup(String muscleGroup) {
        this.muscleGroup = muscleGroup;
    }

    public void setYoutubeVideoId(String youtubeVideoId) {
        this.youtubeVideoId = youtubeVideoId;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}