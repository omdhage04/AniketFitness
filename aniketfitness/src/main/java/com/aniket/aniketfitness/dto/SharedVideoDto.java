package com.aniket.aniketfitness.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record SharedVideoDto(
        UUID shareId,
        UUID videoId,
        String title,
        String muscleGroup,
        String youtubeId,
        LocalDateTime sharedAt,
        LocalDateTime expiresAt,
        boolean active
) {}