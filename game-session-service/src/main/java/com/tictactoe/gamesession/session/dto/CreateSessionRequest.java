package com.tictactoe.gamesession.session.dto;

import com.tictactoe.gamesession.validation.ValidBoardSize;
import org.springframework.boot.context.properties.bind.DefaultValue;

public record CreateSessionRequest(
        @ValidBoardSize
        @DefaultValue("3")
        Integer boardSize
) {
}
