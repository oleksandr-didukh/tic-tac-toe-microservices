package com.tictactoe.gameengine.game.repository;

import com.tictactoe.gameengine.game.Game;
import com.tictactoe.gameengine.game.Player;
import com.tictactoe.gameengine.game.converter.GamePersistenceConverter;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.main.web-application-type=NONE"
})
@Testcontainers(disabledWithoutDocker = true)
@Import({GameRepositoryImpl.class, GamePersistenceConverter.class})
class GameRepositoryImplDataJpaTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private GameRepositoryImpl gameRepository;

    @BeforeAll
    static void ensureDockerAvailable() {
        Assumptions.assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not available");
    }

    @Test
    void shouldPersistAndReloadGameWithIncrementalMoves() {
        Game game = new Game("game-repo-1", 3);
        game.movePlayer(Player.X, 0, 0);
        game.movePlayer(Player.O, 1, 1);

        gameRepository.save(game);

        Optional<Game> persisted = gameRepository.findById("game-repo-1");
        assertTrue(persisted.isPresent());

        Game loaded = persisted.orElseThrow();
        assertEquals(2, loaded.getMoveCount());
        assertEquals(Player.X, loaded.getBoard()[0][0]);
        assertEquals(Player.O, loaded.getBoard()[1][1]);
        assertEquals(2, loaded.getMoveCount());
    }

    @Test
    void shouldSupportPessimisticUpdateReadAndLockPath() {
        Game game = new Game("game-repo-2", 3);
        game.movePlayer(Player.X, 0, 0);
        gameRepository.save(game);

        Optional<Game> persisted = gameRepository.findByIdForUpdate("game-repo-2");
        assertTrue(persisted.isPresent());
        assertNotNull(persisted.orElseThrow().getId());
    }

    @Test
    void shouldReturnEmptyWhenGameMissing() {
        Optional<Game> missing = gameRepository.findById("not-found-game");
        assertTrue(missing.isEmpty());
    }
}
