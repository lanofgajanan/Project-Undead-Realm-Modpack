package com.undeadrealm.ballistics;

import com.neoalive.tacz_sewv.bridge.IMedicTreat;
import com.neoalive.tacz_sewv.bridge.IVehicleBoarder;
import com.neoalive.tacz_sewv.fob.FobManager;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import java.util.*;

final class Recovery {
    private final Map<Entity,RecoveryTrack> tracks = new WeakHashMap<>();
    private int lastTick, samples, searches;
    long actions;
    int count() { return tracks.size(); }

    @SubscribeEvent public void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) tracks.remove(event.getEntity());
    }

    @SubscribeEvent public void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof PmcUnitEntity unit) || !(unit.level() instanceof ServerLevel level)) return;
        int tick = level.getServer().getTickCount();
        if ((tick+unit.getId())%120!=0) return;
        if (tick!=lastTick) { samples=searches=0; lastTick=tick; }
        if (++samples>6) return;
        var owner = unit.getOwnerUUID()==null ? null : level.getPlayerByUUID(unit.getOwnerUUID());
        Vec3 objective = unit.getOrder()==null ? null : switch (unit.getOrder()) {
            case MOVE_TO_POSITION -> unit.getMoveToTarget();
            case FOLLOW_COMMANDER -> owner==null ? null : owner.position();
            default -> null;
        };
        if (!BallisticsConfig.RECOVERY.get() || objective==null || unit.distanceToSqr(objective)<36 ||
            com.neoalive.tacz_sewv.entity.ai.support.PmcDownedSupport.isDowned(unit) || unit.isNoAi() || unit.isPassenger() || unit.isLeashed() ||
            unit instanceof IMedicTreat m && m.sewv$isTreating() ||
            unit instanceof IVehicleBoarder b && b.tacz_sewv$isBoarding()) {
            tracks.remove(unit);
            return;
        }
        if (searches>0) return;
        boolean combat = unit.getTarget()!=null || unit.getLastHurtByMob()!=null ||
            unit.tickCount-unit.getLastHurtByMobTimestamp()<300 || unit.isOnFire();
        var track = tracks.computeIfAbsent(unit,k->new RecoveryTrack());
        var step = track.sample(level.getGameTime(),unit.getX(),unit.getY(),unit.getZ(),unit.isInWater(),combat);
        if (step==RecoveryTrack.Step.WAIT) return;
        actions++;
        BlockPos pos = unit.blockPosition();
        BlockPos goal = switch (step) {
            case RETRY -> BlockPos.containing(unit.position().add(objective.subtract(unit.position()).normalize().scale(5)));
            case DETOUR, SHORE -> safeSpot(level,pos,unit,6,3);
            case REGROUP -> owner==null ? null : safeSpot(level,owner.blockPosition(),unit,3,1);
            case FOB -> {
                var fob = unit.getOwnerUUID()==null ? null : FobManager.get(level).getFobForOwner(unit.getOwnerUUID());
                yield fob!=null && fob.valid && fob.assignedLiving.contains(unit.getUUID()) &&
                    level.hasChunkAt(fob.commandPos) && level.getBlockEntity(fob.commandPos)!=null ?
                    safeSpot(level,fob.commandPos,unit,4,1) : null;
            }
            default -> null;
        };
        if (step==RecoveryTrack.Step.FOB || step==RecoveryTrack.Step.ALERT) {
            var nbt=unit.getPersistentData();
            if (goal!=null && !combat && level.getGameTime()>=nbt.getLong("urbNextRecovery")) {
                unit.getNavigation().stop();
                unit.teleportTo(goal.getX()+.5,goal.getY(),goal.getZ()+.5);
                unit.fallDistance=0;
                nbt.putLong("urbNextRecovery",level.getGameTime()+6000);
            } else if (owner!=null) owner.sendSystemMessage(Component.literal("PMC needs help at "+pos.toShortString()));
        } else if (goal!=null && goal.distSqr(pos)<1024 && level.hasChunksAt(pos.offset(-10,-1,-10),pos.offset(10,1,10))) {
            searches++;
            unit.getNavigation().moveTo(goal.getX()+.5,goal.getY(),goal.getZ()+.5,1.0);
        }
    }

    static BlockPos safeSpot(ServerLevel level, BlockPos center, Entity unit, int radius, int min) {
        for (int r=min;r<=radius;r++) for (int i=0;i<8;i++) for (int y=1;y>=-1;y--) {
            BlockPos p=center.offset(((i<4?i:i+1)%3-1)*r,y,((i<4?i:i+1)/3-1)*r);
            if (p.equals(center) || !level.getWorldBorder().isWithinBounds(p) || !level.hasChunksAt(p.offset(-1,0,-1),p.offset(1,0,1))) continue;
            var floor=level.getBlockState(p.below());
            if (!floor.isFaceSturdy(level,p.below(),Direction.UP) || floor.isBurning(level,p.below()) ||
                !level.isEmptyBlock(p) || !level.isEmptyBlock(p.above())) continue;
            var box=unit.getBoundingBox().move(Vec3.atBottomCenterOf(p).subtract(unit.position()));
            if (level.noCollision(unit,box) && level.getEntities(unit,box).isEmpty()) return p;
        }
        return null;
    }
}
