package com.optimizacion.cliente.mixin;

import com.optimizacion.cliente.DhWarningSilencer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Evita que Distant Horizons registre warnings alarmistas innecesarios en consola
 * cuando el bridge ya coordina Chunky/DH o son avisos de entorno estandar.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.logging.DhLogger", remap = false)
public abstract class DhLoggerWarningsMixin {

    @Inject(method = "warn", at = @At("HEAD"), cancellable = true, remap = false)
    private void optimizacion$suppressScaryWarnLog(String str, Object[] param, CallbackInfo ci) {
        if (DhWarningSilencer.shouldSuppressWarningMessage(str)) {
            ci.cancel();
        }
    }
}
