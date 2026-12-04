package com.optimizacion.cliente.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Controla la activacion selectiva de mixins segun los mods cargados en cliente/singleplayer.
 */
public final class OptClientMixinPlugin implements IMixinConfigPlugin {
    private boolean hasDh;
    private boolean hasChunky;
    private boolean hasAllTheLeaks;
    private boolean hasOptServer;

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList mods = LoadingModList.get();
        this.hasDh = mods.getModFileById("distanthorizons") != null;
        this.hasChunky = mods.getModFileById("chunky") != null;
        this.hasAllTheLeaks = mods.getModFileById("alltheleaks") != null;
        this.hasOptServer = mods.getModFileById("optimizacion_server") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".DhChunkyStartupMixin")) {
            return hasDh && hasChunky && !hasOptServer;
        }
        if (mixinClassName.endsWith(".DhStartupWarningsMixin")) {
            return hasDh && !hasOptServer;
        }
        if (mixinClassName.endsWith(".DhClientWarningsMixin")) {
            return hasDh;
        }
        if (mixinClassName.endsWith(".AllTheLeaksMemoryWarningMixin")) {
            return hasAllTheLeaks && !hasOptServer;
        }
        if (mixinClassName.endsWith(".ChatSinVerificarToastMixin")) {
            return true;
        }
        return false;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
