package com.optimizacion.cliente.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * Version cliente/Singleplayer del parche contra el crash de arranque Distant Horizons 3.3.3 + Chunky 1.4.23.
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
                Class<?> provider = Class.forName("org.popcraft.chunky.ChunkyProvider");
                optimizacion$chunkyGetMethod = provider.getMethod("get");
                optimizacion$lookupAttempted = true;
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
