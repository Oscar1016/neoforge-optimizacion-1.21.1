package com.optimizacion.cliente.mixin;

import com.optimizacion.cliente.ClientOptConfig;
import com.optimizacion.cliente.comun.DhWarningSilencer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Filtra avisos informativos/alarmistas en el chat del cliente procedentes de Distant Horizons
 * sin ocultar errores reales de renderizado o desajuste de protocolo.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.api.internal.ClientApi", remap = false)
public abstract class DhClientWarningsMixin {

    @Inject(method = "detectAndSendBootTimeWarnings", at = @At("HEAD"), cancellable = true, remap = false)
    private void optimizacion$suppressBootTimeWarnings(CallbackInfo ci) {
        if (ClientOptConfig.shouldSilenceWarnings()) {
            ci.cancel();
        }
    }

    @Inject(method = "queueSlowChatMessage", at = @At("HEAD"), cancellable = true, remap = false)
    private void optimizacion$filterSlowChatWarnings(String message, CallbackInfo ci) {
        if (DhWarningSilencer.shouldSuppressWarningMessage(message)) {
            ci.cancel();
        }
    }

    @Inject(method = "queueFastChatMessage", at = @At("HEAD"), cancellable = true, remap = false)
    private void optimizacion$filterFastChatWarnings(String message, CallbackInfo ci) {
        if (DhWarningSilencer.shouldSuppressWarningMessage(message)) {
            ci.cancel();
        }
    }
}
