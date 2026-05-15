package com.tictactoe.gameengine.game.converter;

import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.dto.GameResponse;
import org.springframework.stereotype.Component;

@Component
public class WebConverter {

    public GameResponse toResponse(Game game) {
        return new GameResponse(
                game.getId(),
                game.getBoardSize(),
                game.getBoard(),
                game.getStatus(),
                game.getMoveCount()
        );
    }
}
