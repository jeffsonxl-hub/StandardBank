package com.example.banking.transfer.reservation;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class FundsReservationRepository {
    private static final RowMapper<FundsReservation> ROW_MAPPER =
            (rs, rowNum) -> new FundsReservation(
                    rs.getObject("saga_id", UUID.class),
                    rs.getObject("account_id", UUID.class),
                    rs.getString("initiator_sub"),
                    rs.getBigDecimal("amount"),
                    rs.getString("currency"),
                    rs.getString("status")
            );
    private final JdbcTemplate jdbcTemplate;

    public  FundsReservationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<FundsReservation> findBySagaId(UUID sagaId) {
        String sql = """
            SELECT saga_id, account_id, initiator_sub,
                   amount, currency, status
            FROM funds_reservation
            WHERE saga_id = ?
            """;

        return jdbcTemplate.query(sql, ROW_MAPPER, sagaId)
                .stream()
                .findFirst();
    }

    public boolean insertIfAbsent(FundsReservation reservation) {
        String sql = """
            INSERT INTO funds_reservation (
                saga_id, account_id, initiator_sub,
                amount, currency, status
            )
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (saga_id) DO NOTHING
            """;

        int inserted = jdbcTemplate.update(
                sql,
                reservation.sagaId(),
                reservation.accountId(),
                reservation.initiatorSub(),
                reservation.amount(),
                reservation.currency(),
                reservation.status()
        );

        return inserted == 1;
    }

    public boolean releaseReserved(UUID sagaId) {
        String sql = """
        UPDATE funds_reservation
        SET status = 'RELEASED',
            updated_at = CURRENT_TIMESTAMP
        WHERE saga_id = ?
          AND status = 'RESERVED'
        """;

        return jdbcTemplate.update(sql, sagaId) == 1;
    }

    public boolean captureReserved(UUID sagaId) {
        String sql = """
        UPDATE funds_reservation
        SET status = 'CAPTURED',
            updated_at = CURRENT_TIMESTAMP
        WHERE saga_id = ?
          AND status = 'RESERVED'
        """;

        return jdbcTemplate.update(sql, sagaId) == 1;
    }


}
