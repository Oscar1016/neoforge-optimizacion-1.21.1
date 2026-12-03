package com.optimizacion.cliente;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import com.seibel.distanthorizons.api.interfaces.config.both.IDhApiWorldGenerationConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.popcraft.chunky.ChunkyProvider;

import static org.junit.jupiter.api.Assertions.*;

class LocalSingleplayerBridgeTest {
    private static final String OVERWORLD = "minecraft:overworld";

    private ChunkyProvider.StubChunky chunky;
    private ChunkyProvider.StubChunkyApi api;
    private TrackingConfigValue dhWorldGenValue;
    private IDhApiConfig dhConfig;
    private LocalSingleplayerBridge bridge;

    @BeforeEach
    void setUp() {
        chunky = new ChunkyProvider.StubChunky();
        api = chunky.getApi();
        ChunkyProvider.setInstance(chunky);

        dhWorldGenValue = new TrackingConfigValue(true);
        IDhApiWorldGenerationConfig worldGen = () -> dhWorldGenValue;
        dhConfig = () -> worldGen;
        DhApi.Delayed.configs = dhConfig;

        bridge = new LocalSingleplayerBridge(() -> true, () -> true, () -> false);
        bridge.onServerStarted();
    }

    @AfterEach
    void tearDown() {
        ChunkyProvider.reset();
        DhApi.Delayed.configs = null;
    }

    @Test
    void shouldHandleLocallyOnlyWhenOptServerIsAbsent() {
        assertTrue(new LocalSingleplayerBridge(() -> true, () -> true, () -> false).shouldHandleLocally());
        assertFalse(new LocalSingleplayerBridge(() -> true, () -> true, () -> true).shouldHandleLocally());
    }

    @Test
    void msptAutoPauseSurvivesPausedCompleteEventAndResumesOnStabilization() throws InterruptedException {
        api.startTask(OVERWORLD, "square", 0, 0, 512, 512, "concentric");
        api.emitProgress(OVERWORLD, 15.0f, 30L, false);

        assertFalse(dhWorldGenValue.getValue());
        assertEquals(1, dhWorldGenValue.setCalls);
        assertTrue(dhWorldGenValue.apiOverrideActive);

        driveMsptAboveThreshold();
        assertEquals(1, api.pauseCalls);
        assertFalse(api.isRunning(OVERWORLD));
        assertFalse(dhWorldGenValue.getValue());

        driveFastTicks(40);
        assertEquals(1, api.continueCalls);
        assertTrue(api.isRunning(OVERWORLD));
    }

    @Test
    void chunky1423UnknownCompleteDoesNotDropAutoPauseUnlessCompleteIsTrue() throws InterruptedException {
        api.emitAsyncPausedEventOnPause = false;
        api.startTask(OVERWORLD, "square", 0, 0, 512, 512, "concentric");
        api.emitProgress(OVERWORLD, 40.0f, 80L, false);

        driveMsptAboveThreshold();
        // Chunky 1.4.23 envia GenerationCompleteEvent(world) sin reason().
        api.emitComplete(new ChunkyProvider.CompleteEvent(OVERWORLD));

        // DH sigue pausado porque no habia terminado realmente.
        assertFalse(dhWorldGenValue.getValue());
        assertTrue(dhWorldGenValue.apiOverrideActive);

        // Si se completan los ultimos chunks durante pausa -> debe limpiar y liberar DH GUI.
        api.emitProgress(OVERWORLD, 100.0f, 200L, true);
        api.emitComplete(new ChunkyProvider.CompleteEvent(OVERWORLD));

        assertTrue(dhWorldGenValue.getValue());
        assertFalse(dhWorldGenValue.apiOverrideActive);
        assertEquals(1, dhWorldGenValue.clearCalls);
    }

    @Test
    void delayedDhConfigInitializationIsRetriedAndClearedOnStop() {
        DhApi.Delayed.configs = null;
        api.startTask(OVERWORLD, "square", 0, 0, 512, 512, "concentric");
        api.emitProgress(OVERWORLD, 10.0f, 12L, false);
        assertEquals(0, dhWorldGenValue.setCalls);

        DhApi.Delayed.configs = dhConfig;
        driveFastTicks(20);

        assertEquals(1, dhWorldGenValue.setCalls);
        assertFalse(dhWorldGenValue.getValue());

        api.cancelTask(OVERWORLD);
        assertTrue(dhWorldGenValue.getValue());
        assertFalse(dhWorldGenValue.apiOverrideActive);
        assertEquals(1, dhWorldGenValue.clearCalls);
    }

    @Test
    void dhOriginallyDisabledIsNeverLocked() {
        dhWorldGenValue = new TrackingConfigValue(false);
        IDhApiWorldGenerationConfig worldGen = () -> dhWorldGenValue;
        dhConfig = () -> worldGen;
        DhApi.Delayed.configs = dhConfig;

        api.startTask(OVERWORLD, "square", 0, 0, 512, 512, "concentric");
        api.emitProgress(OVERWORLD, 10.0f, 12L, false);
        assertEquals(0, dhWorldGenValue.setCalls);
        assertFalse(dhWorldGenValue.apiOverrideActive);

        bridge.onServerStopping();
        assertEquals(0, dhWorldGenValue.setCalls);
        assertEquals(0, dhWorldGenValue.clearCalls);
    }

    private void driveMsptAboveThreshold() throws InterruptedException {
        for (int i = 0; i < 12; i++) {
            bridge.onServerTickPre();
            bridge.onServerTickPost();
        }
        for (int i = 0; i < 8; i++) {
            bridge.onServerTickPre();
            Thread.sleep(65);
            bridge.onServerTickPost();
        }
    }

    private void driveFastTicks(int count) {
        for (int i = 0; i < count; i++) {
            bridge.onServerTickPre();
            bridge.onServerTickPost();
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
