package com.optimizacion.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Optimiza el uso de CPU en servidor saltando ticks redundantes solo en mobs genericos lejanos.
 * Respeta listas de exclusion para granjas, aldeanos, abejas, bosses y mods externos.
 */
public final class DistantEntityOptimizer {
    private static Boolean conflictingModChecked = null;

    private DistantEntityOptimizer() {
    }

    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        if (!ServerOptConfig.ENABLE_DISTANT_MOB_THROTTLE.get() || hasConflictingTickMod()) {
            return;
        }

        Entity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        if (!(entity instanceof Mob mob)) {
            return;
        }
        if (isProtectedEntity(mob)) {
            return;
        }

        int range = ServerOptConfig.DISTANT_MOB_RANGE_BLOCKS.get();
        double maxDistSq = (double) range * (double) range;
        Player nearest = entity.level().getNearestPlayer(entity, range + 16.0);
        if (nearest != null && nearest.distanceToSqr(entity) < maxDistSq) {
            return;
        }

        int interval = ServerOptConfig.DISTANT_MOB_TICK_INTERVAL.get();
        if (((entity.tickCount + entity.getId()) % interval) != 0) {
            event.setCanceled(true);
        }
    }

    private static boolean hasConflictingTickMod() {
        if (conflictingModChecked != null) {
            return conflictingModChecked;
        }
        for (String modId : ServerOptConfig.CONFLICTING_THROTTLE_MODS.get()) {
            if (ModList.get().isLoaded(modId)) {
                conflictingModChecked = true;
                return true;
            }
        }
        conflictingModChecked = false;
        return false;
    }

    private static boolean isProtectedEntity(Mob mob) {
        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        String namespace = entityId.getNamespace();

        if (ServerOptConfig.ONLY_THROTTLE_VANILLA_MOBS.get() && !"minecraft".equals(namespace)) {
            return true;
        }
        if (ServerOptConfig.EXCLUDED_ENTITY_NAMESPACES.get().contains(namespace)) {
            return true;
        }
        if (ServerOptConfig.EXCLUDED_ENTITY_IDS.get().contains(entityId.toString())) {
            return true;
        }
        if (mob.hasCustomName() || mob.isPersistenceRequired() || mob.isVehicle() || mob.isPassenger()) {
            return true;
        }
        if (mob instanceof AbstractVillager || mob instanceof EnderDragon || mob instanceof WitherBoss) {
            return true;
        }
        return mob instanceof TamableAnimal tamable && tamable.isTame();
    }
}
