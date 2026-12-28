package com.undeadrealm.ballistics;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.neoalive.tacz_sewv.crew.VehicleAccessLive;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.*;
import static com.undeadrealm.ballistics.CommandData.*;

public final class Fleet {
    private final Map<UUID,Entity> loaded=new HashMap<>();
    Entity live(UUID id) {
        var e=loaded.get(id);
        return e!=null && e.isAlive()?e:null;
    }

    @SubscribeEvent public void join(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var e=event.getEntity();
        if (e instanceof PmcUnitEntity || e instanceof VehicleEntity) {
            loaded.put(e.getUUID(),e);
            // A join event can precede actual insertion. Do not resolve or load chunks here.
        }
    }
    @SubscribeEvent public void leave(EntityLeaveLevelEvent event) {
        var e=event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel level) || !loaded.remove(e.getUUID(),e)) return;
        var data=CommandData.get(level.getServer());
        var c=data.asset(e.getUUID());
        if (c==null) return;
        if (e.getRemovalReason()!=null && e.getRemovalReason().shouldDestroy()) c.removeAsset(e.getUUID());
        else c.assets.get(e.getUUID()).update(e);
        data.setDirty();
    }

    void enroll(CommandData data, Company c) {
        for (Entity e:loaded.values()) if (e instanceof PmcUnitEntity u && c.members.containsKey(u.getOwnerUUID())) refresh(data,u);
    }

    @SubscribeEvent public void tick(EntityTickEvent.Post event) {
        Entity e=event.getEntity();
        if (!(e instanceof PmcUnitEntity || e instanceof VehicleEntity) || !(e.level() instanceof ServerLevel level) ||
            (level.getGameTime()+e.getId())%100!=0 || !BallisticsConfig.COMPANIES.get()) return;
        refresh(CommandData.get(level.getServer()),e);
    }

    void refresh(CommandData data,Entity e) {
        UUID id=e.getUUID();
        Company c=data.asset(id);
        if (e instanceof PmcUnitEntity unit) {
            UUID owner=unit.getOwnerUUID();
            Company next=data.member(owner);
            if (c!=null && (next!=c || !Objects.equals(owner,c.assets.get(id).owner))) {
                c.removeAsset(id);
                data.setDirty();
            }
            if (next==null || e.getPersistentData().hasUUID("urbHire")) return;
            var a=next.assets.computeIfAbsent(id,k->new Asset());
            a.owner=owner;
            a.health=unit.getHealth();
            a.task=String.valueOf(unit.getOrder());
            a.equipment=unit.getMainHandItem().getHoverName().getString();
            a.medical=com.neoalive.tacz_sewv.entity.ai.support.PmcDownedSupport.isDowned(e)?"DOWN":e.getPersistentData().getBoolean("urbKit")?"A.R.K.":"Ready";
            a.update(e);
        } else if (c!=null && e instanceof VehicleEntity v) {
            var a=c.assets.get(id);
            if (v.isWreck() || !ownedBy(e,a.owner)) c.removeAsset(id);
            else {
                a.update(v);
                a.health=v.getHealth();
                a.seats=v.getMaxPassengers()-v.getPassengers().size();
                a.fuel=v.getEnergy();
                a.ammo=v.getAmmoCount(0);
            }
        } else return;
        data.setDirty();
    }

    static boolean ownedBy(Entity e,UUID owner) {
        VehicleAccessLive.ensureStamp(e);
        var stamp=VehicleAccessLive.readStamp(e);
        return owner!=null && stamp!=null && owner.equals(stamp.owner());
    }

    void register(ServerPlayer p, CommandData data, Company c,Entity e) {
        if (!(e instanceof VehicleEntity v) || v.isWreck() || e.getPersistentData().hasUUID("urbHire") ||
            !ownedBy(e,p.getUUID()) || data.asset(e.getUUID())!=null)
            throw new IllegalArgumentException("Stand beside your own unregistered vehicle.");
        Asset a=new Asset();
        a.hull=true;
        a.owner=p.getUUID();
        c.assets.put(v.getUUID(),a);
        refresh(data,v);
    }

    // Limit the extra grant to one validated, empty-handed boarding call on the server thread.
    private record Boarding(ServerPlayer player,VehicleEntity hull) {}
    private static final ThreadLocal<Boarding> boarding=new ThreadLocal<>();

    public static boolean passenger(Player p,Entity hull) {
        var b=boarding.get();
        return b!=null && b.player==p && b.hull==hull;
    }

    public static boolean authorized(Player p,Entity hull,boolean inventory) {
        if (!(p instanceof ServerPlayer sp) || !(hull instanceof VehicleEntity v) || !BallisticsConfig.COMPANIES.get() ||
            v.isWreck() || v.getLocked() || !p.isAlive() || p.isSpectator()) return false;
        if (Operations.hired(v)) {
            var m=CommandData.get(sp.server).state.missions.get(v.getPersistentData().getUUID("urbHire"));
            return !inventory && m!=null && m.stage==Mission.Stage.BOARD && v.getUUID().equals(m.craft) &&
                m.passengers.contains(p.getUUID()) && v.getFirstPassenger()!=null && v.getFirstPassenger().getUUID().equals(m.pilot);
        }
        Company c=CommandData.get(sp.server).member(p.getUUID());
        if (c==null || !c.permits(p.getUUID(),inventory?Rank.COMMANDER:Rank.MEMBER)) return false;
        Asset a=c.assets.get(v.getUUID());
        if (a==null || !a.hull || !ownedBy(v,a.owner)) return false;
        for (Entity rider:v.getPassengers()) {
            if (rider instanceof Player && c.members.containsKey(rider.getUUID())) continue;
            if (rider instanceof PmcUnitEntity u && c.members.containsKey(u.getOwnerUUID())) continue;
            return false;
        }
        return true;
    }

    public static boolean canBoard(Player p,Entity v) {
        return p.getMainHandItem().isEmpty() && !p.isShiftKeyDown() && !p.isPassenger() &&
            v.getFirstPassenger()!=null && authorized(p,v,false);
    }

    static void boardSelected(ServerPlayer p, Entity e) {
        if (!(e instanceof VehicleEntity v) || v.level()!=p.level() || p.distanceToSqr(v)>64 ||
            !p.hasLineOfSight(v) || !canBoard(p,v) || v.getPassengers().size()>=v.getMaxPassengers())
            throw new IllegalArgumentException("Stand within 8m, empty hand, driver seated and a free seat.");
        // Same ownership and event hooks as a normal right click, including native locks.
        var event=new PlayerInteractEvent.EntityInteract(p,InteractionHand.MAIN_HAND,v);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
        if (p.getVehicle()!=v) throw new IllegalArgumentException("Boarding refused. Check seat availability and vehicle lock.");
    }

    @SubscribeEvent public void board(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getTarget() instanceof VehicleEntity v &&
            event.getHand()==InteractionHand.MAIN_HAND && canBoard(p,v)) {
            boarding.set(new Boarding(p,v));
            try {
                event.setCancellationResult(v.interact(p,event.getHand()));
                event.setCanceled(true);
            } finally { boarding.remove(); }
        }
    }

    static boolean ownsTower(Company company,CommunitySavedData.TowerData tower) {
        return company!=null && company.members.keySet().stream().anyMatch(id->id.toString().equals(tower.ownerUuid));
    }

    @SubscribeEvent public void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        loaded.clear();
    }

    static boolean signal(ServerLevel level,BlockPos pos,Company c) {
        if (c==null || !BallisticsConfig.ENABLE_COMM_TOWERS.get()) return false;
        var towers=CommunitySavedData.get(level.getServer().overworld()).getTowers();
        long now=System.currentTimeMillis();
        double radius=BallisticsConfig.TOWER_RADIUS.get();
        for (var t:towers) if (t.isOnline(now) && level.dimension().location().toString().equals(t.dimension) &&
            ownsTower(c,t)) {
            double dx=(double)pos.getX()-t.x,dz=(double)pos.getZ()-t.z;
            if (dx*dx+dz*dz<=radius*radius) return true;
        }
        return false;
    }
}
