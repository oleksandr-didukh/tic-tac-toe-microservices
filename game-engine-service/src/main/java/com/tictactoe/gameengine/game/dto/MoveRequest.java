package com.tictactoe.gameengine.game.dto;

import com.tictactoe.gameengine.game.Player;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MoveRequest(
    @NotNull(message = "Player is required")
    Player player,

    @Min(0)
    @Max(5)
    int row,

    @Min(0)
    @Max(5)
    int col
) {}
