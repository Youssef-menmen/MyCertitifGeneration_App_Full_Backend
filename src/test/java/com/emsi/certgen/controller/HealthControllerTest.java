package com.emsi.certgen.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

class HealthControllerTest {

    @Test
    void databaseDownGives503OnDbEndpointButHealthStaysUp() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class)))
                .thenThrow(new DataAccessResourceFailureException("base éteinte"));
        HealthController controller = new HealthController(jdbc);

        var db = controller.databaseHealth();
        assertThat(db.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(db.getBody()).containsEntry("database", "DOWN");

        assertThat(controller.health()).containsEntry("status", "UP").containsEntry("database", "DOWN");
    }
}
