package com.trainreservation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TrainReservationApplicationTests {

    @Autowired
    private Clock clock;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoadsAndClockUsesAsiaKolkata() {
        assertThat(clock).isNotNull();
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Kolkata"));
    }

    @Test
    void flywayCreatesAllFiveContractTables() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT LOWER(TABLE_NAME) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = SCHEMA()",
                String.class
        );

        assertThat(tables).contains(
                "users",
                "trains",
                "train_stops",
                "reservations",
                "passengers"
        );
    }
}
