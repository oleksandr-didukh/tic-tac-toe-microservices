package com.tictactoe.gamesession.session.health;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component("gameEngine")
public class GameEngineHealthIndicator implements HealthIndicator {

    private final RestClient restClient;
    private final String gameEngineUrl;

    public GameEngineHealthIndicator(RestClient restClient, @Value("${game-engine.url:http://localhost:28080}") String gameEngineUrl) {
        this.restClient = restClient;
        this.gameEngineUrl = normalizeEngineUrl(gameEngineUrl);
    }

    @Override
    public Health health() {
        try {
            var response = restClient.get()
                    .uri(resolveHealthUrl())
                    .retrieve()
                    .toBodilessEntity();
            if (response.getStatusCode().is2xxSuccessful()) {
                return Health.up().withDetail("game-engine", "available").build();
            }
            return Health.down()
                    .withDetail("game-engine", "status=" + response.getStatusCode())
                    .build();
        } catch (RestClientException ex) {
            log.debug("Game-engine health check failed for '{}'", gameEngineUrl, ex);
            return Health.down(ex)
                    .withDetail("game-engine", "unreachable")
                    .build();
        }
    }

    private String resolveHealthUrl() {
        if (gameEngineUrl.isEmpty()) {
            return "/health";
        }
        return gameEngineUrl + "/health";
    }

    private String normalizeEngineUrl(String gameEngineUrl) {
        if (gameEngineUrl == null || gameEngineUrl.isBlank()) {
            return "";
        }
        return gameEngineUrl.endsWith("/") ? gameEngineUrl.substring(0, gameEngineUrl.length() - 1) : gameEngineUrl;
    }
}
