package com.example.banking.transfer.reservation;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class FundsCommandResultRepository {
    private final JdbcTemplate jdbcTemplate;
    public FundsCommandResultRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<FundsCommandResult> findByCommandId(UUID commandId){
        String sql= """
                SELECT command_id, saga_id, event_type, payload::text AS payload
                                FROM funds_command_result
                                WHERE command_id = ?
                """;
        return jdbcTemplate.query(sql,(rs,rowNum) -> new FundsCommandResult(
                rs.getObject("command_id", UUID.class),
                rs.getObject("saga_id",UUID.class),
                rs.getString("event_type"),
                rs.getString("payload")
        ),commandId).stream().findFirst();
    }


    public void insert(FundsCommandResult result){
        String sql = """
                INSERT INTO funds_command_result(
                command_id,saga_id,event_type,payload)
                VALUES(?,?,?,CAST(? AS JSONB))
                """;
        jdbcTemplate.update(sql,result.commandId(),result.sagaId(),result.eventType(),result.payload());
    }

    public void markPendingForReplay(UUID commandId) {
        jdbcTemplate.update("""
            UPDATE funds_command_result
            SET published_at = NULL
            WHERE command_id = ?
              AND published_at IS NOT NULL
            """, commandId);
    }
}
