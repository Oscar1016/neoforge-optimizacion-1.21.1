package com.optimizacion.server.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Controla la activacion selectiva de mixins del servidor segun los mods presentes.
 */
public final class OptServerMixinPlugin implements IMixinConfigPlugin {
    private boolean hasDh;
    private boolean hasChunky;
    private boolean hasAllTheLeaks;

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList mods = LoadingModList.get();
        this.hasDh = mods.getModFileById("distanthorizons") != null;
        this.hasChunky = mods.getModFileById("chunky") != null;
        this.hasAllTheLeaks = mods.getModFileById("alltheleaks") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".DhChunkyStartupMixin")) {
            return hasDh && hasChunky;
        }
        if (mixinClassName.endsWith(".DhStartupWarningsMixin") || mixinClassName.endsWith(".DhLoggerWarningsMixin")) {
            return hasDh;
        }
        if (mixinClassName.endsWith(".AllTheLeaksMemoryWarningMixin")) {
            return hasAllTheLeaks;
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
