package com.optimizacion.server;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import com.seibel.distanthorizons.api.interfaces.config.both.IDhApiWorldGenerationConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.popcraft.chunky.ChunkyProvider;

import static org.junit.jupiter.api.Assertions.*;

class ChunkyDhBridgeTest {
    private static final String OVERWORLD = "minecraft:overworld";

    private ChunkyProvider.StubChunky chunky;
    private ChunkyProvider.StubChunkyApi api;
    private TrackingConfigValue dhWorldGenValue;
    private IDhApiConfig dhConfig;
    private ChunkyDhBridge bridge;

    @BeforeEach
    void setUp() {
        chunky = new ChunkyProvider.StubChunky();
        api = chunky.getApi();
        ChunkyProvider.setInstance(chunky);

        dhWorldGenValue = new TrackingConfigValue(true);
        IDhApiWorldGenerationConfig worldGen = () -> dhWorldGenValue;
        dhConfig = () -> worldGen;
        DhApi.Delayed.configs = dhConfig;

        bridge = new ChunkyDhBridge(() -> true, () -> true);
        bridge.onServerStarted();
    }

    @AfterEach
    void tearDown() {
        ChunkyProvider.reset();
        DhApi.Delayed.configs = null;
    }

    @Test
    void msptAutoPausePreservesWorldThroughAsyncPausedCompleteEventAndResumesWhenMsptDrops() throws InterruptedException {
        ChunkyDhBridge.BridgeResult started = bridge.startPregen(OVERWORLD, 0, 0, 512);
        assertTrue(started.success());
        assertFalse(dhWorldGenValue.getValue());
        assertEquals(1, dhWorldGenValue.setCalls);
        assertTrue(dhWorldGenValue.apiOverrideActive);

        // Empuja el EMA por encima del umbral por defecto de 45 mspt.
        driveMsptAboveThreshold();
        assertTrue(api.pauseCalls >= 1);
        assertFalse(api.isRunning(OVERWORLD));

        ChunkyDhBridge.StatusSnapshot pausedStatus = bridge.getStatus(null, OVERWORLD);
        assertTrue(pausedStatus.autoPaused());
        assertFalse(pausedStatus.chunkyRunning());
        assertEquals(0.0f, pausedStatus.progressPercent());
        assertFalse(Boolean.TRUE.equals(pausedStatus.dhWorldGenEnabled()));

        // Estabilizar ticks por debajo de 32 mspt en el siguiente ciclo de 20 ticks.
        driveFastTicks(40);

        assertEquals(1, api.continueCalls);
        assertTrue(api.isRunning(OVERWORLD));
        ChunkyDhBridge.StatusSnapshot resumedStatus = bridge.getStatus(null, OVERWORLD);
        assertFalse(resumedStatus.autoPaused());
        assertTrue(resumedStatus.chunkyRunning());
    }

    @Test
    void chunky1423UnknownCompleteDoesNotCancelMsptPauseUntilProgressCompleteIsTrue() throws InterruptedException {
        api.emitAsyncPausedEventOnPause = false;
        assertTrue(bridge.startPregen(OVERWORLD, 0, 0, 512).success());
        api.emitProgress(OVERWORLD, 35.0f, 120L, false);

        driveMsptAboveThreshold();
        // Simula GenerationCompleteEvent(world) de Chunky 1.4.23 sin reason() tras pauseTask().
        api.emitComplete(new ChunkyProvider.CompleteEvent(OVERWORLD));

        assertTrue(bridge.getStatus(null, OVERWORLD).autoPaused());
        assertEquals(35.0f, bridge.getStatus(null, OVERWORLD).progressPercent());
        assertFalse(dhWorldGenValue.getValue());

        // Si Chunky completa realmente los ultimos chunks en vuelo mientras estaba marcado autoPaused:
        api.emitProgress(OVERWORLD, 100.0f, 400L, true);
        api.emitComplete(new ChunkyProvider.CompleteEvent(OVERWORLD));

        ChunkyDhBridge.StatusSnapshot completed = bridge.getStatus(null, OVERWORLD);
        assertFalse(completed.autoPaused());
        assertEquals(100.0f, completed.progressPercent());
        assertTrue(completed.dhWorldGenEnabled());
        assertFalse(dhWorldGenValue.apiOverrideActive);
        assertEquals(1, dhWorldGenValue.clearCalls);
    }

    @Test
    void delayedDhConfigInitializationIsRetriedDuringServerTicks() {
        DhApi.Delayed.configs = null;
        assertTrue(bridge.startPregen(OVERWORLD, 0, 0, 512).success());
        // Al arrancar DH aun no estaba listo -> sin cambios todavia.
        assertEquals(0, dhWorldGenValue.setCalls);

        DhApi.Delayed.configs = dhConfig;
        driveFastTicks(20);

        assertEquals(1, dhWorldGenValue.setCalls);
        assertFalse(dhWorldGenValue.getValue());
        assertTrue(dhWorldGenValue.apiOverrideActive);

        assertTrue(bridge.stopPregen(OVERWORLD).success());
        assertTrue(dhWorldGenValue.getValue());
        assertFalse(dhWorldGenValue.apiOverrideActive);
        assertEquals(1, dhWorldGenValue.clearCalls);
    }

    @Test
    void dhDisabledOriginallyIsNotOverriddenOrLockedByBridge() {
        dhWorldGenValue = new TrackingConfigValue(false);
        IDhApiWorldGenerationConfig worldGen = () -> dhWorldGenValue;
        dhConfig = () -> worldGen;
        DhApi.Delayed.configs = dhConfig;

        assertTrue(bridge.startPregen(OVERWORLD, 0, 0, 512).success());
        assertEquals(0, dhWorldGenValue.setCalls);
        assertFalse(dhWorldGenValue.apiOverrideActive);

        assertTrue(bridge.stopPregen(OVERWORLD).success());
        assertEquals(0, dhWorldGenValue.setCalls);
        assertEquals(0, dhWorldGenValue.clearCalls);
        assertFalse(dhWorldGenValue.apiOverrideActive);
    }

    @Test
    void resumeFailureRestoresDhAndClearsActiveWorldTracking() {
        assertTrue(bridge.startPregen(OVERWORLD, 0, 0, 512).success());
        assertTrue(bridge.pausePregen(OVERWORLD).success());
        assertFalse(dhWorldGenValue.apiOverrideActive);

        api.rejectContinueWithException = true;
        ChunkyDhBridge.BridgeResult failedResume = bridge.resumePregen(OVERWORLD);
        assertFalse(failedResume.success());
        assertFalse(dhWorldGenValue.apiOverrideActive);
        assertTrue(dhWorldGenValue.getValue());
    }

    private void driveMsptAboveThreshold() throws InterruptedException {
        for (int i = 0; i < 12; i++) {
            bridge.onServerTickPre();
            bridge.onServerTick(null);
        }
        for (int i = 0; i < 8; i++) {
            bridge.onServerTickPre();
            Thread.sleep(65);
            bridge.onServerTick(null);
        }
    }

    private void driveFastTicks(int count) {
        for (int i = 0; i < count; i++) {
            bridge.onServerTickPre();
            bridge.onServerTick(null);
        }
    }

    private static final class TrackingConfigValue implements IDhApiConfigValue<Boolean> {
        private final Boolean baseValue;
        private Boolean apiOverride;
        boolean apiOverrideActive;
        int setCalls;
        int clearCalls;

        TrackingConfigValue(boolean baseValue) {
            this.baseValue = baseValue;
        }

        @Override
        public Boolean getValue() {
            return apiOverride != null ? apiOverride : baseValue;
        }

        @Override
        public boolean setValue(Boolean value, String caller) {
            setCalls++;
            apiOverride = value;
            apiOverrideActive = true;
            return true;
        }

        @Override
        public boolean clearValue() {
            clearCalls++;
            apiOverride = null;
            apiOverrideActive = false;
            return true;
        }
    }
}
