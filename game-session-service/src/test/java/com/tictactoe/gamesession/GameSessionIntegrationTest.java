package com.tictactoe.gamesession;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tictactoe.gamesession.exception.GameEngineCommunicationException;
import com.tictactoe.gamesession.exception.GameEngineInvalidRequestException;
import com.tictactoe.gamesession.session.GameState;
import com.tictactoe.gamesession.session.Player;
import com.tictactoe.gamesession.session.client.GameEngineClient;
import com.tictactoe.gamesession.session.dto.CreateSessionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:sessiontestdb;DB_CLOSE_DELAY=-1"
})
class GameSessionIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).build();
    }
    @MockitoBean
    private GameEngineClient gameEngineClientPort;

    @Test
    void testCreateAndSimulateSessionFlow() throws Exception {
        GameState mockState = new GameState();
        mockState.setId("sess-1");
        mockState.setBoardSize(3);
        mockState.setStatus("IN_PROGRESS");
        mockState.setBoard(new Player[3][3]);
        
        when(gameEngineClientPort.createGame(anyString(), eq(3))).thenReturn(mockState);
        when(gameEngineClientPort.getGame(anyString())).thenReturn(mockState);
        
        // Mock a simple ending move
        GameState winState = new GameState();
        winState.setId("sess-1");
        winState.setBoardSize(3);
        winState.setStatus("WIN_X");
        winState.setBoard(new Player[3][3]);
        when(gameEngineClientPort.makeMove(anyString(), any(Player.class), anyInt(), anyInt()))
                .thenReturn(winState);

        // 1. Create session
        CreateSessionRequest req = new CreateSessionRequest(3);
        MvcResult createResult = mockMvc.perform(post("/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andReturn();

        String responseStr = createResult.getResponse().getContentAsString();
        Map<String, Object> sessionMap = objectMapper.readValue(responseStr, Map.class);
        String sessionId = (String) sessionMap.get("id");

        // 2. Simulate with specific strategies and a small delay
        String simulateReq = "{\"strategyX\": \"HEURISTIC\", \"strategyO\": \"RANDOM\", \"delayMs\": 50}";
        mockMvc.perform(post("/sessions/{id}/simulate", sessionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(simulateReq))
                .andExpect(status().isAccepted());

        // Wait for virtual thread to complete
        long startTime = System.currentTimeMillis();
        boolean finished = false;
        while (System.currentTimeMillis() - startTime < 5000) {
            MvcResult checkResult = mockMvc.perform(get("/sessions/{id}", sessionId)).andReturn();
            String checkResponse = checkResult.getResponse().getContentAsString();
            if (checkResponse.contains("\"status\":\"FINISHED\"")) {
                finished = true;
                break;
            }
            Thread.sleep(100);
        }

        assertTrue(finished, "Session should have finished within timeout");

        // 3. Final verification
        mockMvc.perform(get("/sessions/{id}", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINISHED"))
                .andExpect(jsonPath("$.moves").isArray())
                .andExpect(jsonPath("$.moves[0]").exists());
    }

    @Test
    void testInvalidBoardSizeValidation() throws Exception {
        CreateSessionRequest reqTooBig = new CreateSessionRequest(10);
        mockMvc.perform(post("/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqTooBig)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.validation"));

        CreateSessionRequest reqTooSmall = new CreateSessionRequest(2);
        mockMvc.perform(post("/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqTooSmall)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.validation"));
    }

    @Test
    void testInvalidStrategyReturnsErrorBeforeAsyncStart() throws Exception {
        GameState mockState = new GameState();
        mockState.setId("sess-1");
        mockState.setBoardSize(3);
        mockState.setStatus("IN_PROGRESS");
        mockState.setBoard(new Player[3][3]);

        when(gameEngineClientPort.createGame(anyString(), eq(3))).thenReturn(mockState);

        MvcResult createResult = mockMvc.perform(post("/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateSessionRequest(3))))
                .andExpect(status().isOk())
                .andReturn();

        Map<String, Object> sessionMap = objectMapper.readValue(createResult.getResponse().getContentAsString(), Map.class);
        String sessionId = (String) sessionMap.get("id");

        mockMvc.perform(post("/sessions/{id}/simulate", sessionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"strategyX\": \"UNKNOWN\", \"strategyO\": \"RANDOM\", \"delayMs\": 50}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.invalid-params"));

        mockMvc.perform(get("/sessions/{id}", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void testEngineFailureDuringSimulationMarksSessionFailed() throws Exception {
        GameState mockState = new GameState();
        mockState.setId("sess-1");
        mockState.setBoardSize(3);
        mockState.setStatus("IN_PROGRESS");
        mockState.setBoard(new Player[3][3]);

        when(gameEngineClientPort.createGame(anyString(), eq(3))).thenReturn(mockState);
        when(gameEngineClientPort.getGame(anyString())).thenThrow(new RuntimeException("Engine unavailable"));

        MvcResult createResult = mockMvc.perform(post("/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateSessionRequest(3))))
                .andExpect(status().isOk())
                .andReturn();

        Map<String, Object> sessionMap = objectMapper.readValue(createResult.getResponse().getContentAsString(), Map.class);
        String sessionId = (String) sessionMap.get("id");

        mockMvc.perform(post("/sessions/{id}/simulate", sessionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"strategyX\": \"RANDOM\", \"strategyO\": \"RANDOM\", \"delayMs\": 10}"))
                .andExpect(status().isAccepted());

        long startTime = System.currentTimeMillis();
        boolean failed = false;
        while (System.currentTimeMillis() - startTime < 5000) {
            MvcResult checkResult = mockMvc.perform(get("/sessions/{id}", sessionId)).andReturn();
            String checkResponse = checkResult.getResponse().getContentAsString();
            if (checkResponse.contains("\"status\":\"FAILED\"")) {
                failed = true;
                break;
            }
            Thread.sleep(100);
        }

        assertTrue(failed, "Session should be marked failed within timeout");

        mockMvc.perform(get("/sessions/{id}", sessionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureReason").value("Engine unavailable"));
    }

    @Test
    void testCreateSessionReturnsBadRequestWhenEngineRejectsPayload() throws Exception {
        when(gameEngineClientPort.createGame(anyString(), eq(3)))
                .thenThrow(new GameEngineInvalidRequestException("Invalid board size"));

        mockMvc.perform(post("/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSessionRequest(3))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("tictactoe.error.invalid-move"));
    }

    @Test
    void testCreateSessionReturnsConflictWhenEngineTemporarilyUnavailable() throws Exception {
        when(gameEngineClientPort.createGame(anyString(), eq(3)))
                .thenThrow(new GameEngineCommunicationException("Game engine failed"));

        mockMvc.perform(post("/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSessionRequest(3))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("tictactoe.error.communication"));
    }
}
