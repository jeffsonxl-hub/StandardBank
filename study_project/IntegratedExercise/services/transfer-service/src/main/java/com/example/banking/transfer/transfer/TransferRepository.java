package com.example.banking.transfer.transfer;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Repository
public class TransferRepository {
    private static final RowMapper<StoredTransfer> ROW_MAPPER =
            (rs, rowNum) -> new StoredTransfer(
                    rs.getObject("id", UUID.class),
                    rs.getObject("from_account_id", UUID.class),
                    rs.getObject("to_account_id", UUID.class),
                    rs.getBigDecimal("amount"),
                    rs.getString("currency"),
                    rs.getTimestamp("created_at").toInstant()
            );
    private final JdbcTemplate jdbcTemplate;

    public TransferRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<StoredTransfer> findByIdempotencyKey(
            String initiatorSub,
            String idempotencyKey
    ) {
        String sql = """
                SELECT id, from_account_id, to_account_id,
                       amount, currency, created_at
                FROM transfer_record
                WHERE initiator_sub = ?
                  AND idempotency_key = ?
                """;

        return jdbcTemplate.query(
                sql,
                ROW_MAPPER,
                initiatorSub,
                idempotencyKey
        ).stream().findFirst();
    }

    public Optional<StoredTransfer> insertIfAbsent(
            UUID transferId,
            String initiatorSub,
            String idempotencyKey,
            TransferRequest transferRequest
    ){
        String sql = """
                INSERT INTO transfer_record (
                id, initiator_sub, idempotency_key,
                from_account_id, to_account_id,
                amount, currency)
                VALUES (?, ?, ?, ?, ?, ?,?)
                ON CONFLICT ON CONSTRAINT uk_transfer_initiator_key 
                DO NOTHING
                RETURNING id, from_account_id, to_account_id, amount, currency, created_at
        """;
        return jdbcTemplate.query(
                sql,
                ROW_MAPPER,
                transferId,
                initiatorSub,
                idempotencyKey,
                transferRequest.fromAccountId(),
                transferRequest.toAccountId(),
                transferRequest.amount(),
                transferRequest.currency()
        ).stream().findFirst();
    }

    public BigDecimal sumReservedAmount(UUID accountId) {
        String sql = """
        SELECT COALESCE(SUM(amount), 0)
        FROM funds_reservation
        WHERE account_id = ?
          AND status = 'RESERVED'
        """;

        return jdbcTemplate.queryForObject(
                sql,
                BigDecimal.class,
                accountId
        );
    }


}
