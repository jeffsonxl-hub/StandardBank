package com.example.banking.transfer.account;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class AccountRepository {
    private JdbcTemplate jdbcTemplate;
    public AccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<AccountResponse> findById(UUID id,String ownerSub) {
        String sql = """
                SELECT id, display_name, currency, status
                FROM account
                WHERE id = ? AND owner_sub = ?;
                """;
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new AccountResponse(
                        rs.getObject("id", UUID.class),
                        rs.getString("display_name"),
                        rs.getString("currency"),
                        rs.getString("status")
                ),
                id, ownerSub
        ).stream().findFirst();
    }

    public List<AccountForTransfer> lockAccounts(
            UUID fromAccountId,
            UUID toAccountId
    ) {
        String sql = """
            SELECT id, owner_sub, currency, balance, status
            FROM account
            WHERE id IN (?, ?)
            ORDER BY id
            FOR UPDATE
            """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new AccountForTransfer(
                        rs.getObject("id", UUID.class),
                        rs.getString("owner_sub"),
                        rs.getString("currency"),
                        rs.getBigDecimal("balance"),
                        rs.getString("status")
                ),
                fromAccountId,
                toAccountId
        );
    }


    public Optional<AccountForTransfer> lockAccount(UUID accountId) {
        String sql = """
        SELECT id, owner_sub, currency, balance, status
        FROM account
        WHERE id = ?
        FOR UPDATE
        """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new AccountForTransfer(
                        rs.getObject("id", UUID.class),
                        rs.getString("owner_sub"),
                        rs.getString("currency"),
                        rs.getBigDecimal("balance"),
                        rs.getString("status")
                ),
                accountId
        ).stream().findFirst();
    }

    public void updateBalance(UUID accountId, BigDecimal balance) {
        String sql = """
            UPDATE account
            SET balance = ?
            WHERE id = ?
            """;

        jdbcTemplate.update(sql, balance, accountId);
    }

    public Optional<AccountBalanceResponse> findBalanceById(UUID id, Jwt jwt) {
        String sql = """
            SELECT id, balance, currency
            FROM account
            WHERE id = ? AND owner_sub = ?;
            """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new AccountBalanceResponse(
                        rs.getObject("id", UUID.class),
                        rs.getBigDecimal("balance").toPlainString(),
                        rs.getString("currency")
                ),
                id, jwt.getSubject()
        ).stream().findFirst();
    }

    public Boolean existByIdAndOwnerSub(UUID id, String ownerSub) {
        String sql = """
            SELECT EXISTS (SELECT 1 FROM account 
            WHERE id = ? AND owner_sub = ?)
        """;
        Boolean exist = jdbcTemplate.queryForObject(sql, Boolean.class, id, ownerSub);
        return Boolean.TRUE.equals(exist);
    }
}
