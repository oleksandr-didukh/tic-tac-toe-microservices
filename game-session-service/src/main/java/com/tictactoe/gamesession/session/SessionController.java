package com.tictactoe.gamesession.session;

import com.tictactoe.gamesession.session.dto.CreateSessionRequest;
import com.tictactoe.gamesession.session.dto.SimulateRequest;
import com.tictactoe.gamesession.session.event.SessionSsePublisher;
import com.tictactoe.gamesession.session.event.SessionStreamEvent;
import com.tictactoe.gamesession.session.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "Sessions", description = "Session orchestration and simulation management.")
@RequestMapping({ "", "/api/v1" })
public class SessionController {

    private static final int DEFAULT_BOARD_SIZE = 3;

    private final SessionService sessionService;
    private final SessionSsePublisher ssePublisher;

    @PostMapping(value = {"/sessions", "/sessions/"})
    @Operation(summary = "Create a new session", description = "Creates a simulation session with optional board size.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Session created"),
            @ApiResponse(responseCode = "400", description = "Invalid request"),
            @ApiResponse(responseCode = "404", description = "Session not found"),
            @ApiResponse(responseCode = "503", description = "Engine dependency unavailable")
    })
    public ResponseEntity<GameSession> createSession(@Valid @RequestBody(required = false) CreateSessionRequest request) {
        int boardSize = request == null || request.boardSize() == null ? DEFAULT_BOARD_SIZE : request.boardSize();
        log.info("Received request to create session with boardSize: {}", boardSize);
        return ResponseEntity.ok(sessionService.createSession(boardSize));
    }

    @PostMapping("/sessions/{id}/simulate")
    @Operation(summary = "Start simulation", description = "Starts an automated game simulation for the session.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Simulation started"),
            @ApiResponse(responseCode = "400", description = "Invalid strategy or request"),
            @ApiResponse(responseCode = "409", description = "Session not in correct state"),
            @ApiResponse(responseCode = "503", description = "Engine dependency unavailable")
    })
    public ResponseEntity<Void> simulate(@PathVariable String id, @RequestBody(required = false) SimulateRequest request) {
        log.info("Received request to simulate session: {}", id);
        final SimulateRequest simReq = (request != null) ? request : new SimulateRequest();

        String stratX = resolveStrategy(simReq.getStrategyX(), simReq.getStrategyType());
        String stratO = resolveStrategy(simReq.getStrategyO(), simReq.getStrategyType());

        sessionService.startSimulation(id, stratX, stratO, simReq.getDelayMs());
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/sessions/{id}")
    @Operation(summary = "Get session state", description = "Returns session state, including status, board, and turn.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Session found"),
            @ApiResponse(responseCode = "404", description = "Session not found")
    })
    public ResponseEntity<GameSession> getSession(@PathVariable String id) {
        log.debug("Received request to get session: {}", id);
        return ResponseEntity.ok(sessionService.getSession(id));
    }

    @DeleteMapping("/sessions/{id}")
    @Operation(summary = "Cancel simulation", description = "Cancels an active simulation and marks session as cancelled.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Simulation cancelled"),
            @ApiResponse(responseCode = "404", description = "Session not found")
    })
    public ResponseEntity<Void> cancelSession(@PathVariable String id) {
        log.info("Received request to cancel session: {}", id);
        sessionService.cancelSession(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/stream/sessions/{id}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Stream session updates", description = "Streams real-time session updates using Server-Sent Events.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "SSE stream open")
    })
    public Flux<ServerSentEvent<Object>> streamSession(@PathVariable String id) {
        log.info("Client connected to SSE stream for session: {}", id);
        return ssePublisher.getStream(id)
                .map(this::toServerSentEvent);
    }

    private ServerSentEvent<Object> toServerSentEvent(SessionStreamEvent event) {
        String sseEventId = event.stateVersion() != null ? event.stateVersion().toString() : null;

        ServerSentEvent.Builder<Object> builder = ServerSentEvent.builder()
                .event(event.name());
        if (sseEventId != null) {
            builder.id(sseEventId);
        }

        if (event.session() != null) {
            builder.data(event.session());
        } else {
            builder.data(Map.of("message", "Game Session Service is shutting down."));
        }

        return builder.build();
    }

    private String resolveStrategy(String preferred, String fallback) {
        return (preferred != null && !preferred.isBlank()) ? preferred : fallback;
    }
}
