package com.krikbuzz.live;

import com.krikbuzz.live.security.JwtService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {
    @Test
    void rejectsJwtSecretsShorterThan32Characters() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("short-secret", 86_400_000L));
    }
}
