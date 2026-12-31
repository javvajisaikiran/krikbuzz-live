package com.krikbuzz.live;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.AiProvider;
import com.krikbuzz.live.ai.AiService;
import com.krikbuzz.live.dto.AiDtos.AskResponse;
import com.krikbuzz.live.dto.MatchDtos.*;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.InningsSummaryRepository;
import com.krikbuzz.live.websocket.MatchEventBroadcaster;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiServiceTest {
    @Test
    void topScorerAnswerAllowsDuplicateNumericFacts() {
        AiProvider provider = mock(AiProvider.class);
        when(provider.isConfigured()).thenReturn(false);
        AiService service = new AiService(provider, new ObjectMapper(), mock(BallRepository.class),
                mock(InningsSummaryRepository.class), mock(MatchEventBroadcaster.class), false);
        ScoreSummaryDto score = new ScoreSummaryDto(1L, 1, 1, "Team A", "A", "Team B", "B",
                0, 0, 0, "0.0", 0.0, null, null, 120, 0, "IN_PROGRESS");
        InningsScorecardDto innings = new InningsScorecardDto(1L, 1, 1, "Team A", "A", "Team B", "B",
                0, 0, 0, "0.0", 0.0, null, null, "IN_PROGRESS",
                new ExtrasDto(0, 0, 0, 0, 0),
                List.of(new BattingRowDto("Batter", 0, 0, 0, 0, 0.0, "not out", true)),
                List.of(), List.of(), List.of(), List.of());
        ScorecardResponse scorecard = new ScorecardResponse("demo", "Test match", "LIVE", true, null,
                0, 1, 1, score, List.of(innings), List.of());

        AskResponse response = service.askMatch("Who is the top scorer?", scorecard, List.of());

        assertTrue(response.grounded());
        assertTrue(response.answer().contains("Batter"));
    }
}
