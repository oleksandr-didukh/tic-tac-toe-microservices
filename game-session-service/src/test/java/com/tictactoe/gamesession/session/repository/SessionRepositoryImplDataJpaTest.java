package com.tictactoe.gamesession.session.repository;

import com.tictactoe.gamesession.session.GameSession;
import com.tictactoe.gamesession.session.Move;
import com.tictactoe.gamesession.session.Player;
import com.tictactoe.gamesession.session.SessionStatus;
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
@Import({SessionRepositoryImpl.class})
@Testcontainers(disabledWithoutDocker = true)
class SessionRepositoryImplDataJpaTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private SessionRepositoryImpl repository;

    @BeforeAll
    static void ensureDockerAvailable() {
        Assumptions.assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not available");
    }

    @Test
    void shouldPersistAndReloadSessionWithMoves() {
        GameSession session = new GameSession("session-repo-1", 3);
        session.start();
        session.getMoves().add(new Move(Player.X, 0, 0));
        session.getMoves().add(new Move(Player.O, 1, 1));
        session.switchPlayer();

        GameSession created = repository.save(session);
        assertNotNull(created.getVersion());

        Optional<GameSession> loaded = repository.findById("session-repo-1");
        assertTrue(loaded.isPresent());

        GameSession persisted = loaded.orElseThrow();
        assertEquals(SessionStatus.IN_PROGRESS, persisted.getStatus());
        assertEquals(2, persisted.getMoves().size());
        assertEquals(3, persisted.getBoardSize());

        persisted.getMoves().add(new Move(Player.X, 2, 2));
        GameSession updated = repository.save(persisted);

        Optional<GameSession> reloaded = repository.findById("session-repo-1");
        assertTrue(reloaded.isPresent());
        assertEquals(3, reloaded.orElseThrow().getMoves().size());
        assertTrue(updated.getVersion() > created.getVersion());
    }

    @Test
    void shouldReturnEmptyForUnknownSessionId() {
        Optional<GameSession> missing = repository.findById("unknown-session");
        assertTrue(missing.isEmpty());
    }

    @Test
    void shouldLoadSessionWithPessimisticLockForUpdate() {
        GameSession session = new GameSession("session-repo-lock", 3);
        GameSession created = repository.save(session);
        assertNotNull(created.getId());

        Optional<GameSession> locked = repository.findByIdForUpdate("session-repo-lock");
        assertTrue(locked.isPresent());
        assertEquals(3, locked.orElseThrow().getBoardSize());
    }
}
