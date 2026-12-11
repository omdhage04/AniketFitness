package com.aniket.aniketfitness.repository;

import com.aniket.aniketfitness.model.ClientAsset;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClientAssetRepository extends JpaRepository<ClientAsset, UUID> {
    List<ClientAsset> findByClientIdAndAssetTypeOrderByCreatedAtDesc(UUID clientId, ClientAsset.AssetType assetType);
    Optional<ClientAsset> findByIdAndClientId(UUID id, UUID clientId);
    boolean existsByClientIdAndAssetTypeAndCreatedAtBetween(
        UUID clientId, ClientAsset.AssetType assetType, Instant startInclusive, Instant endExclusive
    );
}
