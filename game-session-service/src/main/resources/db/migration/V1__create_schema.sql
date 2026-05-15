CREATE TABLE IF NOT EXISTS sessions
(
    id              VARCHAR(255) NOT NULL PRIMARY KEY,
    board_size      INT          NOT NULL,
    status          VARCHAR(255) NOT NULL,
    current_player  VARCHAR(255) NOT NULL,
    failure_reason  VARCHAR(1000),
    version         BIGINT
);

CREATE TABLE IF NOT EXISTS session_moves
(
    session_id  VARCHAR(255) NOT NULL,
    player      VARCHAR(255) NOT NULL,
    board_row   INT          NOT NULL,
    board_col   INT          NOT NULL,
    CONSTRAINT fk_session_moves_session
        FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE
);
