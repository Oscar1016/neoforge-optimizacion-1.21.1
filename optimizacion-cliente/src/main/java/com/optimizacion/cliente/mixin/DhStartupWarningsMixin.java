package com.optimizacion.cliente.mixin;

import com.optimizacion.cliente.DhWarningSilencer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Desactiva avisos no fatales de Distant Horizons justo tras cargar su configuracion
 * y antes de que dispare sus comprobaciones de compatibilidad y GC.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.common.AbstractModInitializer_neoforge", remap = false)
public abstract class DhStartupWarningsMixin {

    @Inject(method = "initConfig", at = @At("TAIL"), remap = false)
    private void optimizacion$silenceNonFatalWarnings(CallbackInfo ci) {
        DhWarningSilencer.applyConfigOverrides();
    }
}
