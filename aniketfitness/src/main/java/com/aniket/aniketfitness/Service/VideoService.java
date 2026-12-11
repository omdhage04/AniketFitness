package com.aniket.aniketfitness.Service;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.aniket.aniketfitness.dto.SharedVideoDto;
import com.aniket.aniketfitness.model.SharedVideoAccess;
import com.aniket.aniketfitness.model.TrainingVideo;
import com.aniket.aniketfitness.model.User;
import com.aniket.aniketfitness.repository.SharedVideoRepository;
import com.aniket.aniketfitness.repository.TrainerClientRepository;
import com.aniket.aniketfitness.repository.TrainingVideoRepository;
import com.aniket.aniketfitness.repository.UserRepository;
import com.aniket.aniketfitness.util.YouTubeUtil;

@Service
public class VideoService {

    private final UserRepository userRepository;
    private final TrainingVideoRepository videoRepository;
    private final SharedVideoRepository sharedRepository;
    private final TrainerClientRepository trainerClientRepository;
    private final JdbcTemplate jdbcTemplate;

    public VideoService(
            UserRepository userRepository,
            TrainingVideoRepository videoRepository,
            SharedVideoRepository sharedRepository,
            TrainerClientRepository trainerClientRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.userRepository = userRepository;
        this.videoRepository = videoRepository;
        this.sharedRepository = sharedRepository;
        this.trainerClientRepository = trainerClientRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    // =====================================================
    // ADD YOUTUBE VIDEO TO TRAINER LIBRARY
    // =====================================================

    @Transactional
    public void addVideo(
            UUID trainerId,
            String title,
            String muscleGroup,
            String youtubeUrl
    ) {

        User trainer = getActiveUser(trainerId);

        if (trainer.getRole() != User.Role.TRAINER
                && trainer.getRole() != User.Role.ADMIN) {
            throw new IllegalStateException(
                    "Only trainers and admins can add videos."
            );
        }

        if (title == null || title.isBlank()
                || title.trim().length() > 150) {
            throw new IllegalArgumentException(
                    "Enter a valid video title."
            );
        }

        if (muscleGroup != null
                && muscleGroup.trim().length() > 60) {
            throw new IllegalArgumentException(
                    "Muscle group is too long."
            );
        }

        String youtubeId =
                YouTubeUtil.extractVideoId(youtubeUrl);

        TrainingVideo video = new TrainingVideo();

        video.setTrainerId(trainerId);
        video.setTitle(title.trim());
        video.setMuscleGroup(
                muscleGroup == null || muscleGroup.isBlank()
                        ? null : muscleGroup.trim()
        );
        video.setYoutubeVideoId(youtubeId);

        videoRepository.save(video);
    }

    // =====================================================
    // SHARE VIDEO WITH CLIENT FOR 24 HOURS
    // =====================================================

    @Transactional
    public void shareVideo(
            UUID trainerId,
            UUID videoId,
            UUID clientId
    ) {

        User trainer = getActiveUser(trainerId);
        User client = getActiveUser(clientId);

        if (trainer.getRole() != User.Role.TRAINER
                && trainer.getRole() != User.Role.ADMIN) {
            throw new IllegalStateException(
                    "Unauthorized user."
            );
        }

        if (client.getRole() != User.Role.CLIENT) {
            throw new IllegalArgumentException(
                    "Selected account is not a client."
            );
        }

        TrainingVideo video = videoRepository.findById(videoId)
                .filter(TrainingVideo::isActive)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Video not found."
                        )
                );

        // Trainers can share only their own videos.
        if (trainer.getRole() == User.Role.TRAINER
                && !video.getTrainerId().equals(trainerId)) {
            throw new IllegalStateException(
                    "You cannot share another trainer's video."
            );
        }

        // Trainers can share only with their assigned clients.
        if (trainer.getRole() == User.Role.TRAINER
                && !trainerClientRepository.isAssigned(
                        trainerId, clientId
                )) {
            throw new IllegalArgumentException(
                    "This client is not assigned to you."
            );
        }

        LocalDateTime now =
                LocalDateTime.now(ZoneOffset.UTC);

        SharedVideoAccess access = new SharedVideoAccess();

        access.setVideoId(videoId);
        access.setClientId(clientId);
        access.setSharedBy(trainerId);
        access.setExpiresAt(now.plusHours(24));

        sharedRepository.save(access);
        jdbcTemplate.update("""
    INSERT INTO app_notification
        (id, user_id, kind, title, body, target_url)
    VALUES (?, ?, 'VIDEO', ?, ?, ?)
    """,
    uuidToBytes(UUID.randomUUID()),
    uuidToBytes(clientId),
    "New Coach Video",
    "Your coach has shared a new video: " + video.getTitle(),
    "/client/shared-videos"
);
    }

    // =====================================================
    // CLIENT VIDEO LIST
    // =====================================================

    @Transactional(readOnly = true)
    public List<SharedVideoDto> getClientVideos(UUID clientId) {

        LocalDateTime now =
                LocalDateTime.now(ZoneOffset.UTC);

        return sharedRepository
                .findByClientIdOrderBySharedAtDesc(clientId)
                .stream()
                .map(access -> {

                    TrainingVideo video = videoRepository
                            .findById(access.getVideoId())
                            .orElse(null);

                    if (video == null) return null;

                    boolean active =
                            access.getRevokedAt() == null
                            && access.getExpiresAt().isAfter(now)
                            && video.isActive();

                    return new SharedVideoDto(
                            access.getId(),
                            video.getId(),
                            video.getTitle(),
                            video.getMuscleGroup(),
                            video.getYoutubeVideoId(),
                            access.getSharedAt(),
                            access.getExpiresAt(),
                            active
                    );

                })
                .filter(dto -> dto != null)
                .toList();
    }

    // =====================================================
    // VERIFY VIDEO PLAYBACK
    // =====================================================

    @Transactional(readOnly = true)
    public String getPlayableVideo(
            UUID clientId,
            UUID shareId
    ) {

        LocalDateTime now =
                LocalDateTime.now(ZoneOffset.UTC);

        SharedVideoAccess access = sharedRepository
                .findByIdAndClientIdAndRevokedAtIsNullAndExpiresAtAfter(
                        shareId,
                        clientId,
                        now
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Video access expired or unavailable."
                        )
                );

        TrainingVideo video = videoRepository
                .findById(access.getVideoId())
                .filter(TrainingVideo::isActive)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Video is unavailable."
                        )
                );

        return video.getYoutubeVideoId();
    }

    // =====================================================
    // TRAINER VIDEO LIBRARY
    // =====================================================

    @Transactional(readOnly = true)
    public List<TrainingVideo> getTrainerVideos(UUID trainerId) {

        User trainer = getActiveUser(trainerId);

        if (trainer.getRole() == User.Role.ADMIN) {
            return videoRepository.findAll()
                    .stream()
                    .filter(TrainingVideo::isActive)
                    .toList();
        }

        return videoRepository
                .findByTrainerIdAndActiveTrueOrderByCreatedAtDesc(
                        trainerId
                );
    }

    private User getActiveUser(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User account not found."
                        )
                );

        if (user.getStatus() != User.Status.ACTIVE) {
            throw new IllegalStateException(
                    "User account is not active."
            );
        }

        return user;
    }
    private byte[] uuidToBytes(UUID uuid) {

    return ByteBuffer.allocate(16)
            .putLong(uuid.getMostSignificantBits())
            .putLong(uuid.getLeastSignificantBits())
            .array();
}
}