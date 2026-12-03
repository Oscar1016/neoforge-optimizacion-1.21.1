package com.optimizacion.server.mixin;

import com.optimizacion.server.ServerOptConfig;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Evita avisos alarmistas de AllTheLeaks al rozar el umbral de heap sin tocar MemoryMonitor (evita cargas de clases de cliente en servidor).
 */
@Pseudo
@Mixin(targets = "dev.uncandango.alltheleaks.report.ReportManager$ReportTask", remap = false)
public abstract class AllTheLeaksMemoryWarningMixin {

    @Shadow
    @Final
    private String name;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false)
    private void optimizacion$suppressMemoryThresholdSpam(CallbackInfo ci) {
        if ("too_much_memory_usage".equals(this.name) && ServerOptConfig.shouldSilenceWarnings()) {
            ci.cancel();
        }
    }
}
