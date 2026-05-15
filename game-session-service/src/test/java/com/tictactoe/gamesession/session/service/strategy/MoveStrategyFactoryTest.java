package com.tictactoe.gamesession.session.service.strategy;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class MoveStrategyFactoryTest {

    @Test
    void getStrategy_Success() {
        MoveStrategy strategy = mock(MoveStrategy.class);
        MoveStrategyFactory factory = new MoveStrategyFactory(Map.of("randomMoveStrategy", strategy));

        MoveStrategy result = factory.getStrategy("randomMoveStrategy");

        assertSame(strategy, result);
    }

    @Test
    void getStrategy_NotFound() {
        MoveStrategyFactory factory = new MoveStrategyFactory(Map.of());

        assertThrows(IllegalArgumentException.class, () -> factory.getStrategy("unknownStrategy"));
    }
}
