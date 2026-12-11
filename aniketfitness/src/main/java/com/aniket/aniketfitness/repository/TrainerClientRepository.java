package com.aniket.aniketfitness.repository;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TrainerClientRepository {

    private final JdbcTemplate jdbcTemplate;

    public TrainerClientRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean isAssigned(UUID trainerId, UUID clientId) {

        String sql = """
            SELECT COUNT(*)
            FROM trainer_client
            WHERE trainer_id = ?
              AND client_id = ?
              AND status = 'ACTIVE'
        """;

        Integer count = jdbcTemplate.queryForObject(
                sql,
                Integer.class,
                toBytes(trainerId),
                toBytes(clientId)
        );

        return count != null && count > 0;
    }

    public List<ClientOption> findAssignedClients(UUID trainerId) {

        String sql = """
            SELECT u.id, u.display_name, u.email
            FROM trainer_client tc
            INNER JOIN app_user u ON u.id = tc.client_id
            WHERE tc.trainer_id = ?
              AND tc.status = 'ACTIVE'
              AND u.role = 'CLIENT'
              AND u.status = 'ACTIVE'
              AND u.deleted_at IS NULL
            ORDER BY u.display_name
        """;

        return jdbcTemplate.query(sql, (rs, rowNum) ->
                new ClientOption(
                        fromBytes(rs.getBytes("id")),
                        rs.getString("display_name"),
                        rs.getString("email")
                ),
                toBytes(trainerId)
        );
    }

    public List<ClientOption> findAllClients() {

        String sql = """
            SELECT id, display_name, email
            FROM app_user
            WHERE role = 'CLIENT'
              AND status = 'ACTIVE'
              AND deleted_at IS NULL
            ORDER BY display_name
        """;

        return jdbcTemplate.query(sql, (rs, rowNum) ->
                new ClientOption(
                        fromBytes(rs.getBytes("id")),
                        rs.getString("display_name"),
                        rs.getString("email")
                )
        );
    }

    private byte[] toBytes(UUID uuid) {
        return ByteBuffer.allocate(16)
                .putLong(uuid.getMostSignificantBits())
                .putLong(uuid.getLeastSignificantBits())
                .array();
    }

    private UUID fromBytes(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        return new UUID(buffer.getLong(), buffer.getLong());
    }

    public record ClientOption(
            UUID id,
            String name,
            String email
    ) {}
}