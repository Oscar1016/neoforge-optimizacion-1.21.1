package com.optimizacion.cliente.locator;

import net.neoforged.neoforgespi.locating.IOrderedProvider;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class OptClientBundleLocatorTest {

    @Test
    void runsBeforeDefaultPriorityJarInJarLocator() {
        OptClientBundleLocator locator = new OptClientBundleLocator();
        assertTrue(locator.getPriority() > IOrderedProvider.DEFAULT_PRIORITY);
    }

    @Test
    void checksSodiumAndIrisMinimumVersionsAccurately() throws Exception {
        Method isVersionBelow = OptClientBundleLocator.class.getDeclaredMethod("isVersionBelow", ArtifactVersion.class, String.class);
        isVersionBelow.setAccessible(true);

        assertFalse((Boolean) isVersionBelow.invoke(null, null, "0.8.0"));
        assertTrue((Boolean) isVersionBelow.invoke(null, new DefaultArtifactVersion("0.6.13"), "0.8.0"));
        assertFalse((Boolean) isVersionBelow.invoke(null, new DefaultArtifactVersion("0.8.14-beta.3+mc1.21.1"), "0.8.0"));
        assertTrue((Boolean) isVersionBelow.invoke(null, new DefaultArtifactVersion("1.8.12+mc1.21.1"), "1.8.13"));
        assertFalse((Boolean) isVersionBelow.invoke(null, new DefaultArtifactVersion("1.8.14-beta.1+mc1.21.1"), "1.8.13"));
    }
}
