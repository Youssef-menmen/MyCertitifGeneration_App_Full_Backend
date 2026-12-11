package com.emsi.certgen.controller;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * État du backend. Fait aussi une requête très légère à la base (SELECT 1) :
 * un appel régulier (ex. cron-job.org) garde ainsi le backend réveillé et la base active.
 * Répond toujours 200 pour ne pas faire échouer le health check de Render si la base est éteinte.
 */
@RestController
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final JdbcTemplate jdbc;

    public HealthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/health")
    public Map<String, String> health() {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("database", databaseStatus());
        body.put("time", Instant.now().toString());
        return body;
    }

    /**
     * Surveillance de la base (pour cron-job.org) : 200 si la base répond,
     * 503 sinon, pour que l'outil de surveillance envoie une alerte.
     * Ne pas l'utiliser comme health check de Render.
     */
    @GetMapping("/api/health/db")
    public ResponseEntity<Map<String, String>> databaseHealth() {
        String db = databaseStatus();
        Map<String, String> body = new LinkedHashMap<>();
        body.put("database", db);
        body.put("time", Instant.now().toString());
        HttpStatus code = "UP".equals(db) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(code).body(body);
    }

    private String databaseStatus() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return "UP";
        } catch (RuntimeException e) {
            log.warn("Base de données injoignable : {}", e.getMessage());
            return "DOWN";
        }
    }
}
