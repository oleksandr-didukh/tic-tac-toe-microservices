package com.tictactoe.gamesession.session.service.strategy;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
public class MoveStrategyFactory {
    private final Map<String, MoveStrategy> strategies;

    public MoveStrategyFactory(Map<String, MoveStrategy> strategies) {
        this.strategies = strategies;
    }

    public MoveStrategy getStrategy(String type) {
        return Optional.ofNullable(strategies.get(type))
                .orElseThrow(() -> new IllegalArgumentException("Unknown move strategy: " + type));
    }
}
