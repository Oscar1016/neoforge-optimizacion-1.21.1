package com.optimizacion.cliente.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Version cliente/Singleplayer del parche contra el crash de arranque Distant Horizons 3.3.3 + Chunky 1.4.23.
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
