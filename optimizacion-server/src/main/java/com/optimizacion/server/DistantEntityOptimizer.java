package com.optimizacion.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Optimiza el uso de CPU en servidor saltando ticks redundantes solo en mobs genericos lejanos.
 * Respeta listas de exclusion para granjas, aldeanos, abejas, bosses y mods externos.
 */
public final class DistantEntityOptimizer {
    private static volatile List<? extends String> lastConflictingList = null;
    private static volatile boolean conflictingModPresent = false;

    private static volatile List<? extends String> lastExcludedNamespacesList = null;
    private static volatile Set<String> cachedExcludedNamespaces = Set.of();

    private static volatile List<? extends String> lastExcludedIdsList = null;
    private static volatile Set<String> cachedExcludedIds = Set.of();

    private DistantEntityOptimizer() {
    }

    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        if (!ServerOptConfig.SPEC.isLoaded()
                || !ServerOptConfig.ENABLE_DISTANT_MOB_THROTTLE.get()
                || hasConflictingTickMod()) {
            return;
        }

        Entity entity = event.getEntity();
        if (entity.level().isClientSide() || !(entity instanceof Mob mob)) {
            return;
        }

        // Comprobaciones baratas primero para evitar asignaciones de String/busquedas en entidades protegidas o dentro de granjas.
        if (mob.tickCount < 60 || mob.isDeadOrDying() || mob.hasCustomName() || mob.isPersistenceRequired()
                || mob.isVehicle() || mob.isPassenger() || mob.hasControllingPassenger()
                || mob.isLeashed() || mob.isOnFire() || mob.hurtTime > 0 || mob.getTarget() != null
                || !mob.onGround() || mob.isInWaterOrBubble() || mob.isInLava() || mob.isOnPortalCooldown()) {
            return;
        }
        if (mob instanceof AbstractVillager || mob instanceof EnderDragon || mob instanceof WitherBoss || mob instanceof Raider) {
            return;
        }
        if (mob instanceof AgeableMob ageable && ageable.getAge() != 0) {
            return;
        }
        if (mob instanceof Animal animal && animal.isInLove()) {
            return;
        }
        if (mob instanceof TamableAnimal tamable && tamable.isTame()) {
            return;
        }

        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        String namespace = entityId.getNamespace();
        if (ServerOptConfig.ONLY_THROTTLE_VANILLA_MOBS.get() && !"minecraft".equals(namespace)) {
            return;
        }
        if (getExcludedNamespaces().contains(namespace)) {
            return;
        }
        if (getExcludedIds().contains(entityId.toString())) {
            return;
        }

        int range = ServerOptConfig.DISTANT_MOB_RANGE_BLOCKS.get();
        double maxDistSq = (double) range * (double) range;
        for (Player player : entity.level().players()) {
            if (player.distanceToSqr(entity) < maxDistSq) {
                return;
            }
        }

        // Usar gameTime del mundo en lugar de entity.tickCount porque cancelar EntityTickEvent.Pre detiene tickCount.
        int interval = ServerOptConfig.DISTANT_MOB_TICK_INTERVAL.get();
        if (((entity.level().getGameTime() + entity.getId()) % interval) != 0) {
            event.setCanceled(true);
        }
    }

    private static boolean hasConflictingTickMod() {
        List<? extends String> current = ServerOptConfig.CONFLICTING_THROTTLE_MODS.get();
        if (current != lastConflictingList) {
            boolean found = false;
            for (String modId : current) {
                if (ModList.get().isLoaded(modId)) {
                    found = true;
                    break;
                }
            }
            conflictingModPresent = found;
            lastConflictingList = current;
        }
        return conflictingModPresent;
    }

    private static Set<String> getExcludedNamespaces() {
        List<? extends String> current = ServerOptConfig.EXCLUDED_ENTITY_NAMESPACES.get();
        if (current != lastExcludedNamespacesList) {
            cachedExcludedNamespaces = new HashSet<>(current);
            lastExcludedNamespacesList = current;
        }
        return cachedExcludedNamespaces;
    }

    private static Set<String> getExcludedIds() {
        List<? extends String> current = ServerOptConfig.EXCLUDED_ENTITY_IDS.get();
        if (current != lastExcludedIdsList) {
            cachedExcludedIds = new HashSet<>(current);
            lastExcludedIdsList = current;
        }
        return cachedExcludedIds;
    }
}
