package com.undeadrealm.ballistics;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class CrewSafety {
    public static boolean pmc(Entity e) {
        return switch (BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString()) {
            case "simpleenemymod:pmcunit", "tacz_sewv:pmc_commander" -> true;
            default -> false;
        };
    }
    static boolean us(Entity e) {
        return switch (BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString()) {
            case "simpleenemymod:usunit", "tacz_sewv:us_medic", "tacz_sewv:us_engineer",
                 "tacz_sewv:us_combat_engineer" -> true;
            default -> false;
        };
    }

    private static boolean safe(Entity e) {
        Entity root = e.getRootVehicle();
        if (root == e || root.onGround()) return true;
        for (Entity p : root.getIndirectPassengers()) if (p instanceof Player) return false;
        return true;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !BallisticsConfig.REMOVE_US.get()) return;
        Entity unit = event.getEntity();
        if (us(unit) && safe(unit)) {
            unit.discard();
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void start(ServerStartedEvent event) {
        if (BallisticsConfig.REMOVE_US.get()) for (var level : event.getServer().getAllLevels())
            for (Entity e : level.getAllEntities()) if (us(e) && safe(e)) e.discard();
    }

    @SubscribeEvent
    public void deferred(EntityTickEvent.Pre event) {
        Entity e = event.getEntity();
        if (e.tickCount % 40 == 0 && !e.level().isClientSide && BallisticsConfig.REMOVE_US.get() && us(e) && safe(e))
            e.discard();
    }
}
