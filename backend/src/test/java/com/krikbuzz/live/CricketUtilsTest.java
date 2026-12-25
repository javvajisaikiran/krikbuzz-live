package com.krikbuzz.live;

import com.krikbuzz.live.simulator.CricketUtils;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CricketUtilsTest {
    @Test
    void formatOversUsesBase6CricketNotation() {
        assertEquals("0.0", CricketUtils.formatOvers(0));
        assertEquals("0.5", CricketUtils.formatOvers(5));
        assertEquals("1.0", CricketUtils.formatOvers(6));
        assertEquals("7.2", CricketUtils.formatOvers(44));
        assertEquals("20.0", CricketUtils.formatOvers(120));
    }

    @Test
    void runRateAndRequiredRunRateAreAccurate() {
        assertEquals(0.0, CricketUtils.currentRunRate(10, 0));
        assertEquals(9.0, CricketUtils.currentRunRate(66, 44));
        assertEquals(10.0, CricketUtils.requiredRunRate(181, 101, 72, 20));
        assertEquals(0.0, CricketUtils.requiredRunRate(100, 105, 60, 20));
        assertNull(CricketUtils.requiredRunRate(null, 50, 30, 20));
    }

    @Test
    void predictionScoringCoversAllNineCombinations() {
        assertEquals(10, CricketUtils.scorePrediction("0-5", 3));
        assertEquals(3, CricketUtils.scorePrediction("0-5", 8));
        assertEquals(0, CricketUtils.scorePrediction("0-5", 14));
        assertEquals(3, CricketUtils.scorePrediction("6-10", 4));
        assertEquals(10, CricketUtils.scorePrediction("6-10", 8));
        assertEquals(3, CricketUtils.scorePrediction("6-10", 13));
        assertEquals(0, CricketUtils.scorePrediction("11+", 2));
        assertEquals(3, CricketUtils.scorePrediction("11+", 7));
        assertEquals(10, CricketUtils.scorePrediction("11+", 14));
    }
}
