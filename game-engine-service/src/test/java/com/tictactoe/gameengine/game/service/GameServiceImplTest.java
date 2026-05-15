package com.tictactoe.gameengine.game.service;

import com.tictactoe.gameengine.exception.ConcurrentMoveException;
import com.tictactoe.gameengine.exception.GameNotFoundException;
import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gameengine.game.repository.GameRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.PessimisticLockingFailureException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameServiceImplTest {

    @Mock
    private GameRepository gameRepository;

    @InjectMocks
    private GameServiceImpl gameService;

    @Test
    void createGame_Success() {
        when(gameRepository.findById("game-1")).thenReturn(Optional.empty());
        when(gameRepository.save(any(Game.class))).thenAnswer(i -> i.getArgument(0));

        Game result = gameService.createGame("game-1", 3);

        assertNotNull(result);
        assertEquals("game-1", result.getId());
        assertEquals(3, result.getBoardSize());
        verify(gameRepository).save(any(Game.class));
    }

    @Test
    void createGame_AlreadyExists() {
        when(gameRepository.findById("game-1")).thenReturn(Optional.of(new Game("game-1", 3)));

        assertThrows(IllegalArgumentException.class, () -> gameService.createGame("game-1", 3));
        verify(gameRepository, never()).save(any());
    }

    @Test
    void movePlayer_Success() {
        Game existingGame = new Game("game-1", 3);
        when(gameRepository.findByIdForUpdate("game-1")).thenReturn(Optional.of(existingGame));
        when(gameRepository.save(any(Game.class))).thenAnswer(i -> i.getArgument(0));

        Game result = gameService.makeMove("game-1", Player.X, 0, 0);

        assertEquals(Player.X, result.getBoard()[0][0]);
        verify(gameRepository).save(existingGame);
    }

    @Test
    void movePlayer_GameNotFound() {
        when(gameRepository.findByIdForUpdate("game-1")).thenReturn(Optional.empty());

        assertThrows(GameNotFoundException.class, () -> gameService.makeMove("game-1", Player.X, 0, 0));
        verify(gameRepository, never()).save(any());
    }

    @Test
    void getGame_Success() {
        Game existingGame = new Game("game-1", 3);
        when(gameRepository.findById("game-1")).thenReturn(Optional.of(existingGame));

        Game result = gameService.getGame("game-1");
        assertSame(existingGame, result);
    }

    @Test
    void getGame_NotFound() {
        when(gameRepository.findById("game-1")).thenReturn(Optional.empty());
        assertThrows(GameNotFoundException.class, () -> gameService.getGame("game-1"));
    }

    @Test
    void makeMove_withConcurrentUpdateThrowsConflict() {
        when(gameRepository.findByIdForUpdate("game-1"))
                .thenThrow(new PessimisticLockingFailureException("Concurrent move in progress", null));

        Exception exception = assertThrows(ConcurrentMoveException.class, () -> gameService.makeMove("game-1", Player.X, 0, 0));

        assertTrue(exception.getMessage().contains("Concurrent move detected for game: game-1"));
        verify(gameRepository, never()).save(any());
    }
}
