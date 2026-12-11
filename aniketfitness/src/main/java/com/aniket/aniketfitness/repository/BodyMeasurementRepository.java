package com.aniket.aniketfitness.repository;

import com.aniket.aniketfitness.model.BodyMeasurement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BodyMeasurementRepository extends JpaRepository<BodyMeasurement, UUID> {
    List<BodyMeasurement> findByClientIdOrderByMeasuredAtDesc(UUID clientId);
    Optional<BodyMeasurement> findByIdAndClientId(UUID id, UUID clientId);
}
