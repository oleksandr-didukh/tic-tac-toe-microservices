package com.tictactoe.gamesession.session.health;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component("database")
@RequiredArgsConstructor
public class DatabaseHealthIndicator implements HealthIndicator {

    private static final String DB_PING_SQL = "SELECT 1";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public Health health() {
        try {
            Integer result = jdbcTemplate.queryForObject(DB_PING_SQL, Integer.class);
            if (!Integer.valueOf(1).equals(result)) {
                return Health.down()
                        .withDetail("database", "Query result was unexpected")
                        .build();
            }
            return Health.up().withDetail("database", "OK").build();
        } catch (DataAccessException e) {
            return Health.down(e)
                    .withDetail("database", "Database is not reachable")
                    .build();
        }
    }
}
