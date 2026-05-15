package com.tictactoe.gamesession.session.repository;

import com.tictactoe.gamesession.session.Player;
import jakarta.persistence.Column;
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
    @Column(name = "board_row")
    private int row;
    @Column(name = "board_col")
    private int col;
}
