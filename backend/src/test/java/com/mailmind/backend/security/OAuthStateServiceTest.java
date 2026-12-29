package com.mailmind.backend.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OAuthStateServiceTest {

    private final OAuthStateService stateService = new OAuthStateService();

    @Test
    void createAndConsume_returnsBoundUserIdOnceOnly() {
        String state = stateService.createState(99L);

        assertEquals(99L, stateService.consumeAndValidate(state).orElseThrow());
        // Replay / second use must fail
        assertTrue(stateService.consumeAndValidate(state).isEmpty());
    }

    @Test
    void consume_invalidState_returnsEmpty() {
        assertTrue(stateService.consumeAndValidate("forged-state-token").isEmpty());
    }
}
