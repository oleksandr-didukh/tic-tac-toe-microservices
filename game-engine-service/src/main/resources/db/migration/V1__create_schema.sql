CREATE TABLE IF NOT EXISTS games
(
    id         VARCHAR(255) NOT NULL PRIMARY KEY,
    board_size INT          NOT NULL,
    status     VARCHAR(255) NOT NULL,
    move_count INT          NOT NULL,
    version    BIGINT
);

CREATE TABLE IF NOT EXISTS game_moves
(
    game_id    VARCHAR(255) NOT NULL,
    player     VARCHAR(255) NOT NULL,
    move_row   INT          NOT NULL,
    move_col   INT          NOT NULL,
    CONSTRAINT fk_game_moves_game
        FOREIGN KEY (game_id) REFERENCES games (id) ON DELETE CASCADE
);
