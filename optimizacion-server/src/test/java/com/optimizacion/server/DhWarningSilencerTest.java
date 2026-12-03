package com.optimizacion.server;

import com.seibel.distanthorizons.core.config.Config;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LoggerContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DhWarningSilencerTest {

    @BeforeEach
    void resetDhWarnings() {
        Config.Common.Logging.Warning.resetAllTrue();
    }

    @Test
    void applyConfigOverridesDisablesAllConfiguredWarningEntriesAndInstallsFilter() {
        DhWarningSilencer.applyConfigOverrides();

        assertFalse(Config.Common.Logging.Warning.showLowMemoryWarningOnStartup.value);
        assertFalse(Config.Common.Logging.Warning.showPoolInsufficientMemoryWarning.value);
        assertFalse(Config.Common.Logging.Warning.showHighVanillaRenderDistanceWarning.value);
        assertFalse(Config.Common.Logging.Warning.showReplayWarningOnStartup.value);
        assertFalse(Config.Common.Logging.Warning.showUpdateQueueOverloadedChatWarning.value);
        assertFalse(Config.Common.Logging.Warning.showSlowWorldGenSettingWarnings.value);
        assertFalse(Config.Common.Logging.Warning.showModCompatibilityWarningsOnStartup.value);
        assertFalse(Config.Common.Logging.Warning.logGarbageCollectorWarning.value);
        assertFalse(Config.Common.Logging.Warning.showGarbageCollectorWarning.value);
        assertFalse(Config.Common.Logging.Warning.logExplicitGcDisabledWarning.value);
        assertFalse(Config.Common.Logging.Warning.showExplicitGcDisabledWarning.value);

        LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        Filter filter = ctx.getConfiguration().getFilter();
        assertNotNull(filter);
        var dhLogger = ctx.getLogger("DistantHorizons-Common");
        var otherLogger = ctx.getLogger("other.mod.Logger");
        assertEquals(Filter.Result.DENY,
                filter.filter(dhLogger, Level.WARN, null, "Distant Horizons: Chunky detected."));
        assertNotEquals(Filter.Result.DENY,
                filter.filter(otherLogger, Level.WARN, null, "Distant Horizons: Chunky detected."));
        assertNotEquals(Filter.Result.DENY,
                filter.filter(dhLogger, Level.ERROR, null, "Chunky detected"));
    }

    @Test
    void shouldSuppressWarningMessageOnlyFiltersNoisyMarkers() {
        assertTrue(DhWarningSilencer.shouldSuppressWarningMessage("Distant Horizons: Chunky detected."));
        assertTrue(DhWarningSilencer.shouldSuppressWarningMessage("G1 Garbage collector detected. This can cause FPS stuttering."));
        assertFalse(DhWarningSilencer.shouldSuppressWarningMessage(null));
        assertFalse(DhWarningSilencer.shouldSuppressWarningMessage(""));
        assertFalse(DhWarningSilencer.shouldSuppressWarningMessage("Fatal chunk IO error in region file"));
    }
}
