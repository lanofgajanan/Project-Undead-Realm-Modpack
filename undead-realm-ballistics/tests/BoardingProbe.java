package com.undeadrealm.ballistics;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.neoalive.tacz_sewv.bridge.IHelicopterPilot;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class BoardingProbe {
    @SubscribeEvent
    public static void test(ServerStartedEvent event) {
        if (!Boolean.getBoolean("urb.disposable")) return;
        ServerLevel level = event.getServer().overworld();
        for (String id : new String[]{"ah_6","mi_28","m_1a_2","a_10a","ashvehicle:uh_60","ashvehicle:mh_60m"}) {
            try {
                if(id.startsWith("ashvehicle:") && !net.neoforged.fml.ModList.get().isLoaded("ashvehicle"))continue;
                VehicleEntity v = (VehicleEntity) create(level,id.contains(":")?id:"superbwarfare:"+id);
                PmcUnitEntity pilot = (PmcUnitEntity) create(level,"simpleenemymod:pmcunit");
                ServerPlayer a = player(level,"ProbeA"), b = player(level,"ProbeB");
                pilot.setOwner(a.getUUID());
                var data=CommandData.get(level.getServer());
                var company=data.create(a.getUUID(),"Flight"+UUID.randomUUID().toString().substring(0,8));
                company.members.put(b.getUUID(), CommandData.Rank.MEMBER);
                var asset=new CommandData.Asset(); asset.owner=a.getUUID(); asset.hull=true; company.assets.put(v.getUUID(),asset);
                var diplomacy = com.neoalive.tacz_sewv.diplomacy.DiplomacyData.get(level);
                diplomacy.setMutual(com.neoalive.tacz_sewv.diplomacy.DiplomacyData.Subject.player("ProbeA"),com.neoalive.tacz_sewv.diplomacy.DiplomacyData.Subject.player("ProbeB"),com.neoalive.tacz_sewv.diplomacy.DiplomacyData.Relation.ALLY);
                if (!pilot.startRiding(v,true)) throw new AssertionError("mount");
                IHelicopterPilot flight = (IHelicopterPilot)pilot;
                flight.sewv$setHeliCommand(IHelicopterPilot.HELI_CMD_TAKEOFF);
                System.out.println("PROBE start "+id+" "+v.getUUID()+" seats="+v.getMaxPassengers()+" pilot="+pilot.getUUID());
                var rival = player(level,"Rival");
                var other=player(level,"Commander");
                company.members.put(other.getUUID(),CommandData.Rank.COMMANDER);
                if (com.neoalive.tacz_sewv.crew.VehicleAccessLive.denies(other,v) || !com.neoalive.tacz_sewv.crew.VehicleAccessLive.denies(b,v)) throw new AssertionError("inventory");
                v.interact(rival,InteractionHand.MAIN_HAND);
                if (rival.isPassenger()) throw new AssertionError("rival");
                for (ServerPlayer p : new ServerPlayer[]{a,b,b}) {
                    System.out.println("ACCESS "+p.getScoreboardName()+" auth="+Fleet.authorized(p,v,false)+" inv="+Fleet.authorized(p,v,true)+" locked="+v.getLocked()+" uuid="+v.getPersistentData().get("sewv:hull_owner")+" expected="+a.getUUID()+" verdict="+com.neoalive.tacz_sewv.crew.VehicleAccessLive.verdict(p,v));
                    var event2=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(p,InteractionHand.MAIN_HAND,v);
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event2);
                    var result=event2.isCanceled()?event2.getCancellationResult():v.interact(p,InteractionHand.MAIN_HAND);
                    System.out.println("BOARD EVENT "+event2.isCanceled());
                    System.out.println("PROBE "+id+" "+result+" pilot="+v.getSeatIndex(pilot)+" a="+v.getSeatIndex(a)+" b="+v.getSeatIndex(b)+" order="+flight.sewv$getHeliCommand());
                }
                if (!Fleet.ownedBy(v,a.getUUID())) throw new AssertionError("owner after repeated boarding");
                if (v.getFirstPassenger()!=pilot || flight.sewv$getHeliCommand()!=IHelicopterPilot.HELI_CMD_TAKEOFF ||
                    (v.getMaxPassengers()>1 && a.getVehicle()!=v) || (v.getMaxPassengers()>2 && b.getVehicle()!=v)) throw new AssertionError(id);
                a.stopRiding();
                if (v.getFirstPassenger()!=pilot) throw new AssertionError("dismount");
                if (!Fleet.ownedBy(v,a.getUUID())) throw new AssertionError("owner after dismount");
                var mount=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(other,InteractionHand.MAIN_HAND,v);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(mount);
                if (!mount.isCanceled()) v.interact(other,InteractionHand.MAIN_HAND);
                if ((other.getVehicle()==v)!=(v.getMaxPassengers()>1) || v.getFirstPassenger()!=pilot ||
                    flight.sewv$getHeliCommand()!=IHelicopterPilot.HELI_CMD_TAKEOFF || !Fleet.ownedBy(v,a.getUUID()))
                    throw new AssertionError("commander boarding");
                if (com.neoalive.tacz_sewv.crew.VehicleAccessLive.denies(other,v) ||
                    !com.neoalive.tacz_sewv.crew.VehicleAccessLive.denies(b,v)) throw new AssertionError("mounted inventory");
                company.members.put(other.getUUID(),CommandData.Rank.OFFICER);
                if (!com.neoalive.tacz_sewv.crew.VehicleAccessLive.denies(other,v)) throw new AssertionError("demotion");
                other.stopRiding();
                if(id.equals("mi_28")) {
                    if (!v.hasMenu())throw new AssertionError("no inventory");
                    for(var rank:new CommandData.Rank[]{CommandData.Rank.MEMBER,CommandData.Rank.OFFICER,CommandData.Rank.COMMANDER,CommandData.Rank.MEMBER}){
                        company.members.put(other.getUUID(),rank);
                        v.setEntityIndexOverride(e->-1);
                        Fleet.boardSelected(other,v);
                        v.setEntityIndexOverride(null);
                        if(v.getSeatIndex(other)!=1 || v.getSeatIndex(pilot)!=0)throw new AssertionError("pilot replaced");
                        v.openCustomInventoryScreen(other);
                        boolean opened=other.containerMenu!=other.inventoryMenu;
                        System.out.println("MENU "+rank+" seat 1 inventory="+opened);
                        if(opened!=(rank==CommandData.Rank.COMMANDER))throw new AssertionError("inventory "+rank);
                        if(opened)other.closeContainer();
                        other.stopRiding();
                    }
                    company.members.put(other.getUUID(),CommandData.Rank.COMMANDER);
                    company.assets.remove(v.getUUID());
                    v.openCustomInventoryScreen(other);
                    if(other.containerMenu!=other.inventoryMenu)throw new AssertionError("private inventory");
                }
                data.state.companies.remove(company.id);
                data.setDirty();
                System.out.println("PROBE passed "+id);
            } catch (Throwable e) { System.out.println("PROBE failed "+id); e.printStackTrace(); }
        }
    }
    static Entity create(ServerLevel level, String name) {
        return BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(name)).create(level);
    }
    static ServerPlayer player(ServerLevel level, String name) {
        var p = new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),name),ClientInformation.createDefault());
        level.getServer().getProfileCache().add(p.getGameProfile());
        new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),p,net.minecraft.server.network.CommonListenerCookie.createInitial(p.getGameProfile(),false)) {
            // Synthetic actors lack a negotiated play channel. The full loopback client tests real sends.
            @Override public boolean hasChannel(ResourceLocation channel){return false;}
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet,net.minecraft.network.PacketSendListener listener) {}
        };
        return p;
    }
}
