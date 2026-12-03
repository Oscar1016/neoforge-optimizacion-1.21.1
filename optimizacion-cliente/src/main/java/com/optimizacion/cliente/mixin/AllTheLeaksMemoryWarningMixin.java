package com.optimizacion.cliente.mixin;

import com.optimizacion.cliente.ClientOptConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Evita avisos alarmistas en rojo de AllTheLeaks al alcanzar el umbral normal de uso de heap previo al GC.
 */
@Pseudo
@Mixin(targets = "dev.uncandango.alltheleaks.feature.common.mods.minecraft.MemoryMonitor", remap = false)
public abstract class AllTheLeaksMemoryWarningMixin {

    @Inject(method = "tooMuchMemoryUsage", at = @At("HEAD"), cancellable = true, remap = false)
    private static void optimizacion$suppressMemoryThresholdChatSpam(CallbackInfo ci) {
        if (ClientOptConfig.shouldSilenceWarnings()) {
            ci.cancel();
        }
    }
}
