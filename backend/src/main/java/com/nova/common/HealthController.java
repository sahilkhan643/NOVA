package com.nova.common;

import java.time.Instant;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {
    private final JdbcTemplate database;

    public HealthController(JdbcTemplate database) { this.database = database; }

    @GetMapping("/ready")
    public ResponseEntity<Map<String, Object>> ready() {
        try {
            Integer result = database.queryForObject("select 1", Integer.class);
            if (Integer.valueOf(1).equals(result)) return ResponseEntity.ok(Map.of("status", "UP"));
        } catch (DataAccessException unavailable) {
            // Do not expose connection details.
        }
        return ResponseEntity.status(503).body(Map.of("status", "DOWN"));
    }

    @GetMapping
    public Map<String, Object> health() {
        return Map.of("status", "UP", "service", "nova-api", "timestamp", Instant.now());
    }
}
