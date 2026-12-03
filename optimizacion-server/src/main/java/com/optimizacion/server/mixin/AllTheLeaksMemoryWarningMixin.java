package com.optimizacion.server.mixin;

import com.optimizacion.server.ServerOptConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Evita avisos alarmistas de AllTheLeaks en servidor/singleplayer al rozar el umbral de heap antes del GC.
 */
@Pseudo
@Mixin(targets = "dev.uncandango.alltheleaks.feature.common.mods.minecraft.MemoryMonitor", remap = false)
public abstract class AllTheLeaksMemoryWarningMixin {

    @Inject(method = "tooMuchMemoryUsage", at = @At("HEAD"), cancellable = true, remap = false)
    private static void optimizacion$suppressMemoryThresholdSpam(CallbackInfo ci) {
        if (ServerOptConfig.shouldSilenceWarnings()) {
            ci.cancel();
        }
    }
}
