package com.optimizacion.cliente.mixin;

import com.optimizacion.cliente.ClientOptConfig;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Oculta unicamente el aviso "Chat messages can't be verified" al entrar en un servidor.
 * No toca la firma ni el funcionamiento del chat.
 */
@Mixin(ToastComponent.class)
public abstract class ChatSinVerificarToastMixin {

    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void optimizacion$ocultarAvisoChatNoVerificado(Toast toast, CallbackInfo ci) {
        if (toast instanceof SystemToast systemToast
                && systemToast.getToken() == SystemToast.SystemToastId.UNSECURE_SERVER_WARNING
                && ClientOptConfig.shouldHideUnverifiedChatWarning()) {
            ci.cancel();
        }
    }
}
