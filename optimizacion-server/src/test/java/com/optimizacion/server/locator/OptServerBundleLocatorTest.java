package com.optimizacion.server.locator;

import net.neoforged.neoforgespi.locating.IOrderedProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OptServerBundleLocatorTest {

    @Test
    void runsBeforeDefaultPriorityJarInJarLocator() {
        OptServerBundleLocator locator = new OptServerBundleLocator();
        assertTrue(locator.getPriority() > IOrderedProvider.DEFAULT_PRIORITY);
    }
}
