package com.aniket.aniketfitness.repository;

import com.aniket.aniketfitness.model.Membership;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {
    Optional<Membership> findTopByClientIdOrderByEndDateDesc(UUID clientId);
}
