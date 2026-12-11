package com.aniket.aniketfitness.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.aniket.aniketfitness.model.SharedVideoAccess;

public interface SharedVideoRepository
        extends JpaRepository<SharedVideoAccess, UUID> {

    List<SharedVideoAccess> findByClientIdOrderBySharedAtDesc(
            UUID clientId
    );

    Optional<SharedVideoAccess>
    findByIdAndClientIdAndRevokedAtIsNullAndExpiresAtAfter(
            UUID id,
            UUID clientId,
            LocalDateTime now
    );
}