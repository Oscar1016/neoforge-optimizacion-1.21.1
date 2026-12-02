package com.optimizacion.server;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Optimiza el uso de CPU en servidor saltando ticks redundantes solo en mobs genericos lejanos de Vanilla.
 * Nunca toca entidades de otros mods (Pixelmon, Cobblemon, bosses de dimensiones, etc.),
 * ni jugadores, aldeanos, mascotas, jefes o entidades con nombre personalizado.
 */
public final class DistantEntityOptimizer {

    private DistantEntityOptimizer() {
    }

    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        if (!ServerOptConfig.ENABLE_DISTANT_MOB_THROTTLE.get()) {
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

    private static boolean isProtectedEntity(Mob mob) {
        // Proteger cualquier entidad de mods externos (Pixelmon, Cobblemon, dimensiones, NPCs, etc.)
        String namespace = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace();
        if (!"minecraft".equals(namespace)) {
            return true;
        }
        if (mob.hasCustomName() || mob.isPersistenceRequired() || mob.isVehicle()) {
            return true;
        }
        if (mob instanceof AbstractVillager || mob instanceof EnderDragon || mob instanceof WitherBoss) {
            return true;
        }
        return mob instanceof TamableAnimal tamable && tamable.isTame();
    }
}
