package com.tictactoe.gameengine.game.repository;

import com.tictactoe.gameengine.game.GameStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "games")
@Getter
@Setter
@NoArgsConstructor
public class GameEntity {

    @Id
    private String id;

    private int boardSize;

    @Enumerated(EnumType.STRING)
    private GameStatus status;

    private int moveCount;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "game_moves", joinColumns = @JoinColumn(name = "game_id"))
    @OrderColumn(name = "move_index")
    private java.util.List<MoveEmbeddable> moves = new java.util.ArrayList<>();

    @Version
    private Long version;
}
