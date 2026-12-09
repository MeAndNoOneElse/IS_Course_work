package ru.itmo.is.health.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.is.common.config.AppProperties;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.health.web.dto.HealthResponse;

/** FR-SYS-1: публичная проверка работоспособности. */
@RestController
public class HealthController {

    private final AppProperties appProperties;
    private final DbClock dbClock;

    public HealthController(AppProperties appProperties, DbClock dbClock) {
        this.appProperties = appProperties;
        this.dbClock = dbClock;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("UP", appProperties.health().version(), dbClock.now());
    }
}