package com.krikbuzz.live;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.simulator.CricketSimulatorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class KrikbuzzIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CricketSimulatorService simulatorService;

    @Test
    void fullMandatoryContractWorkflowPasses() throws Exception {
        mockMvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));

        MvcResult signupRes = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"fan1@example.com\",\"password\":\"SecurePassword123!\",\"name\":\"Fan One\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("fan"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();
        String fanToken = objectMapper.readTree(signupRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"fan1@example.com\",\"password\":\"SecurePassword123!\",\"name\":\"Fan Dup\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"fan1@example.com\",\"password\":\"WrongPassword!\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/simulate")
                .header("Authorization", "Bearer " + fanToken)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@krikbuzz.live\",\"password\":\"AdminTestPassword123!\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.role").value("admin")).andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(post("/api/matches/demo/simulate")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"balls\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.generatedBalls").value(1));

        MvcResult matchesRes = mockMvc.perform(get("/api/matches")).andExpect(status().isOk()).andReturn();
        long innId = objectMapper.readTree(matchesRes.getResponse().getContentAsString()).get(0).get("currentInningsId").asLong();
        assertTrue(innId > 0);

        // Over 1 started -> locked (409)
        mockMvc.perform(post("/api/matches/demo/predictions")
                .header("Authorization", "Bearer " + fanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"innings\":%d,\"over\":1,\"bucket\":\"6-10\"}", innId)))
                .andExpect(status().isConflict());

        // Over 2 open -> 201
        mockMvc.perform(post("/api/matches/demo/predictions")
                .header("Authorization", "Bearer " + fanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"innings\":%d,\"over\":2,\"bucket\":\"6-10\"}", innId)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"));

        // Duplicate over 2 -> 409
        mockMvc.perform(post("/api/matches/demo/predictions")
                .header("Authorization", "Bearer " + fanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"innings\":%d,\"over\":2,\"bucket\":\"0-5\"}", innId)))
                .andExpect(status().isConflict());

        // Complete over 2 and verify leaderboard
        for (int i = 0; i < 16; i++) simulatorService.generateNextBall("demo");
        MvcResult lbRes = mockMvc.perform(get("/api/matches/demo/leaderboard")).andExpect(status().isOk()).andReturn();
        assertTrue(objectMapper.readTree(lbRes.getResponse().getContentAsString()).get("leaderboard").size() >= 1);

        // Replay ascending after since=2
        MvcResult ballsRes = mockMvc.perform(get("/api/matches/demo/balls?since=2")).andExpect(status().isOk()).andReturn();
        JsonNode balls = objectMapper.readTree(ballsRes.getResponse().getContentAsString()).get("balls");
        assertTrue(balls.size() >= 10);
        long prev = 2;
        for (JsonNode b : balls) {
            long seq = b.get("seq").asLong();
            assertTrue(seq > prev);
            prev = seq;
            assertEquals("ball", b.get("type").asText());
        }

        // Grounded Ask + unsupported refusal
        mockMvc.perform(post("/api/matches/demo/ask").contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"Who is the top scorer?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.grounded").value(true));
        mockMvc.perform(post("/api/matches/demo/ask").contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"What is the weather tomorrow in London?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("I cannot answer that question using the available match data."));

        // Moderation 422
        mockMvc.perform(post("/api/matches/demo/chat")
                .header("Authorization", "Bearer " + fanToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"You are an idiot!\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Rate limit: 5 ok then 6th -> 429
        MvcResult f2 = mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"fan2@example.com\",\"password\":\"SecurePassword123!\",\"name\":\"Fan Two\"}"))
                .andExpect(status().isCreated()).andReturn();
        String fan2Token = objectMapper.readTree(f2.getResponse().getContentAsString()).get("token").asText();
        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/matches/demo/chat")
                    .header("Authorization", "Bearer " + fan2Token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("{\"text\":\"Great shot number %d!\"}", i)))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post("/api/matches/demo/chat")
                .header("Authorization", "Bearer " + fan2Token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Sixth message!\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
