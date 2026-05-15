package com.tictactoe.gameengine.game.repository;

import com.tictactoe.gameengine.game.Player;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MoveEmbeddable {
    @Enumerated(EnumType.STRING)
    private Player player;
    private int moveRow;
    private int moveCol;
}