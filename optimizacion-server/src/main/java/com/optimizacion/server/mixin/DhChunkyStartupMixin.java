package com.optimizacion.server.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * Corrige el crash de arranque entre Distant Horizons 3.3.3 y Chunky 1.4.23 en NeoForge 1.21.1.
 * DH intenta enlazar ChunkyProvider.get() durante createLevels() antes de que Chunky se registre en ServerStartingEvent.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.wrapperInterfaces.modAccessor.AbstractChunkyAccessor", remap = false)
public abstract class DhChunkyStartupMixin {

    @Unique
    private static volatile boolean optimizacion$chunkyReady = false;
    @Unique
    private static volatile Method optimizacion$chunkyGetMethod = null;
    @Unique
    private static volatile boolean optimizacion$lookupAttempted = false;

    @Inject(method = "tryRunFirstTimeSetup", at = @At("HEAD"), cancellable = true, remap = false)
    private void optimizacion$deferUntilChunkyReady(CallbackInfo ci) {
        if (!optimizacion$isChunkyReady()) {
            ci.cancel();
        }
    }

    @Unique
    private static boolean optimizacion$isChunkyReady() {
        if (optimizacion$chunkyReady) {
            return true;
        }
        try {
            if (!optimizacion$lookupAttempted) {
                optimizacion$lookupAttempted = true;
                Class<?> provider = Class.forName("org.popcraft.chunky.ChunkyProvider");
                optimizacion$chunkyGetMethod = provider.getMethod("get");
            }
            if (optimizacion$chunkyGetMethod != null && optimizacion$chunkyGetMethod.invoke(null) != null) {
                optimizacion$chunkyReady = true;
                return true;
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
