package com.tictactoe.gameengine.game.dto;

import com.tictactoe.gameengine.validation.ValidBoardSize;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.bind.DefaultValue;

public record CreateGameRequest(
        @NotBlank(message = "Game ID is required")
        String gameId,

        @ValidBoardSize
        @DefaultValue("3")
        Integer boardSize
) {
}
