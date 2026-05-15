package com.tictactoe.gamesession.session.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SimulateRequest {
    private static final String DEFAULT_STRATEGY = "RANDOM";

    private String strategyType = DEFAULT_STRATEGY;
    private String strategyX = DEFAULT_STRATEGY;
    private String strategyO = DEFAULT_STRATEGY;
    private long delayMs = 500;
}
