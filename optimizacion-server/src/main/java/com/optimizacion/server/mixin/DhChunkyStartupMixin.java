package com.optimizacion.server.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Corrige el crash de arranque entre Distant Horizons 3.3.3 y Chunky 1.4.23 en NeoForge 1.21.1.
 * DH intenta enlazar ChunkyProvider.get() durante createLevels() antes de que Chunky se registre en ServerStartingEvent.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.wrapperInterfaces.modAccessor.AbstractChunkyAccessor", remap = false)
public abstract class DhChunkyStartupMixin {

    @Inject(method = "tryRunFirstTimeSetup", at = @At("HEAD"), cancellable = true, remap = false)
    private void optimizacion$deferUntilChunkyReady(CallbackInfo ci) {
        if (!optimizacion$isChunkyReady()) {
            ci.cancel();
        }
    }

    @Unique
    private static boolean optimizacion$isChunkyReady() {
        try {
            Class<?> provider = Class.forName("org.popcraft.chunky.ChunkyProvider");
            return provider.getMethod("get").invoke(null) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
