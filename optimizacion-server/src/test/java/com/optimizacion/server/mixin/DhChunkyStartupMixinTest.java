package com.optimizacion.server.mixin;

import org.junit.jupiter.api.Test;
import org.popcraft.chunky.ChunkyProvider;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class DhChunkyStartupMixinTest {

    @Test
    void failedClassLookupLeavesLookupAttemptedFalseAndRecoversLater() throws Exception {
        byte[] mixinBytes;
        try (InputStream is = DhChunkyStartupMixin.class.getResourceAsStream("DhChunkyStartupMixin.class")) {
            assertNotNull(is);
            mixinBytes = is.readAllBytes();
        }

        AtomicBoolean allowChunkyProvider = new AtomicBoolean(false);
        ClassLoader isolatedLoader = new ClassLoader(DhChunkyStartupMixin.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if ("org.popcraft.chunky.ChunkyProvider".equals(name) && !allowChunkyProvider.get()) {
                    throw new ClassNotFoundException(name);
                }
                if (DhChunkyStartupMixin.class.getName().equals(name)) {
                    Class<?> existing = findLoadedClass(name);
                    if (existing == null) {
                        existing = defineClass(name, mixinBytes, 0, mixinBytes.length);
                    }
                    if (resolve) {
                        resolveClass(existing);
                    }
                    return existing;
                }
                return super.loadClass(name, resolve);
            }
        };

        Class<?> isolatedMixin = isolatedLoader.loadClass(DhChunkyStartupMixin.class.getName());
        Method isChunkyReady = isolatedMixin.getDeclaredMethod("optimizacion$isChunkyReady");
        isChunkyReady.setAccessible(true);
        Field lookupAttempted = isolatedMixin.getDeclaredField("optimizacion$lookupAttempted");
        lookupAttempted.setAccessible(true);

        // Primera llamada falla al buscar ChunkyProvider -> NO debe dejar lookupAttempted en true.
        assertFalse((Boolean) isChunkyReady.invoke(null));
        assertFalse(lookupAttempted.getBoolean(null));

        // Al aparecer ChunkyProvider (con instancia null primero y luego lista), debe recuperarse.
        ChunkyProvider.setInstance(null);
        allowChunkyProvider.set(true);
        assertFalse((Boolean) isChunkyReady.invoke(null));
        assertTrue(lookupAttempted.getBoolean(null));

        ChunkyProvider.setInstance(new ChunkyProvider.StubChunky());
        assertTrue((Boolean) isChunkyReady.invoke(null));
        ChunkyProvider.reset();
    }
}
