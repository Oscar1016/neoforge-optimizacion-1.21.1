package com.optimizacion.cliente;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalSingleplayerBridgeTest {
    @Test
    void soloSiNoHayOptServer() {
        assertTrue(new LocalSingleplayerBridge(() -> false).shouldHandleLocally());
        assertFalse(new LocalSingleplayerBridge(() -> true).shouldHandleLocally());
    }
}
