package com.tictactoe.gameengine.game;

import com.tictactoe.gameengine.game.converter.WebConverter;
import com.tictactoe.gameengine.game.dto.CreateGameRequest;
import com.tictactoe.gameengine.game.dto.GameResponse;
import com.tictactoe.gameengine.game.dto.MoveRequest;
import com.tictactoe.gameengine.game.service.GameService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/games", "/api/v1/games"})
@RequiredArgsConstructor
@Tag(name = "Games", description = "Game lifecycle and move operations.")
public class GameController {

    private final GameService gameService;
    private final WebConverter converter;

    @PostMapping
    @Operation(summary = "Create a new game", description = "Creates a game with the provided board size and game identifier.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Game created"),
            @ApiResponse(responseCode = "400", description = "Invalid request")
    })
    public ResponseEntity<GameResponse> createGame(@Valid @RequestBody CreateGameRequest request) {
        log.info("Received request to create game: {}", request.gameId());
        Game game = gameService.createGame(request.gameId(), request.boardSize());
        return ResponseEntity.ok(converter.toResponse(game));
    }

    @PostMapping("/{gameId}/move")
    @Operation(summary = "Submit a move", description = "Posts a move for a player and returns the updated game state.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Move accepted"),
            @ApiResponse(responseCode = "400", description = "Invalid move or request"),
            @ApiResponse(responseCode = "404", description = "Game not found"),
            @ApiResponse(responseCode = "409", description = "Game already finished")
    })
    public ResponseEntity<GameResponse> makeMove(@PathVariable String gameId, @Valid @RequestBody MoveRequest request) {
        log.info("Received move request for gameId: {}, player: {}, row: {}, col: {}", gameId, request.player(), request.row(), request.col());
        Game game = gameService.makeMove(gameId, request.player(), request.row(), request.col());
        return ResponseEntity.ok(converter.toResponse(game));
    }

    @GetMapping("/{gameId}")
    @Operation(summary = "Get game state", description = "Returns the current state for a game by identifier.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Game found"),
            @ApiResponse(responseCode = "404", description = "Game not found")
    })
    public ResponseEntity<GameResponse> getGame(@PathVariable String gameId) {
        log.info("Received request to get game: {}", gameId);
        Game game = gameService.getGame(gameId);
        return ResponseEntity.ok(converter.toResponse(game));
    }
}
