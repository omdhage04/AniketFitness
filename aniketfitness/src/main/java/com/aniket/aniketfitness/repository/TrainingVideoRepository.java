package com.aniket.aniketfitness.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.aniket.aniketfitness.model.TrainingVideo;

public interface TrainingVideoRepository
        extends JpaRepository<TrainingVideo, UUID> {

    List<TrainingVideo> findByTrainerIdAndActiveTrueOrderByCreatedAtDesc(
            UUID trainerId
    );
}