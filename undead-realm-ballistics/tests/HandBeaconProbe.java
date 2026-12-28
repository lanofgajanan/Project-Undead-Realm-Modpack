package com.undeadrealm.ballistics;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static net.minecraft.world.InteractionHand.*;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class HandBeaconProbe {
    static ServerPlayer actor;
    static Map<UUID,ServerPlayer> lookup;
    static Mission request;
    static int ticks;

    static void expect(boolean condition,String message) {
        if (!condition) throw new AssertionError(message);
    }
    // Run the actual server item-use path without keyboard automation or a connected client.
    static void hold(ServerPlayer p,InteractionHand hand,int duration) throws Exception {
        var level=p.serverLevel();
        var stack=p.getItemInHand(hand);
        p.getCooldowns().removeCooldown(stack.getItem());
        p.gameMode.useItem(p,level,stack,hand);
        expect(p.isUsingItem() && p.getUseItemRemainingTicks()==100,"duration");
        var update=LivingEntity.class.getDeclaredMethod("updateUsingItem",ItemStack.class);
        update.setAccessible(true);
        for (int i=0;i<duration;i++) {
            expect(p.isUsingItem(),"early finish at "+i);
            update.invoke(p,p.getUseItem());
        }
        if (duration<100) {
            expect(p.isUsingItem(),"premature dispatch");
            p.releaseUsingItem();
        }
        expect(!p.isUsingItem(),"stuck using");
    }
    static void done() {
        if (lookup!=null && actor!=null) lookup.remove(actor.getUUID(),actor);
        actor=null;
    }
    @SuppressWarnings("unchecked")
    @SubscribeEvent public static void start(ServerStartedEvent event) {
        if (!Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.hand")) return;
        try {
            var server=event.getServer();
            var level=server.overworld();
            var data=CommandData.get(server);
            expect(data.state.missions.isEmpty(),"fresh fixture");
            var p=BoardingProbe.player(level,"RescueTester");
            var slot=ModItems.BEACON.get();
            p.moveTo(8.5,-60,8.5);
            for(int i=-2;i<=2;i++) level.getChunk(i,0);
            expect(Operations.pad(level,8,8)!=null,"flat pickup");
            p.setItemInHand(MAIN_HAND,new ItemStack(slot));
            var difficulty=level.getDifficulty();
            expect(difficulty!=net.minecraft.world.Difficulty.PEACEFUL,"start the fixture on Normal");
            server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL,true);
            try {
                p.gameMode.useItem(p,level,p.getMainHandItem(),MAIN_HAND);
                expect(!p.isUsingItem() && p.getMainHandItem().is(slot),"peaceful hold");
                try {
                    Operations.request(p,data,null,new String[]{"beacon"});
                    throw new AssertionError("peaceful dispatch");
                } catch (IllegalArgumentException expected) {
                    expect(expected.getMessage().contains("Peaceful") && data.state.missions.isEmpty(),"peaceful warning");
                }
                System.out.println("HAND passed Peaceful refusal without spending");
            } finally {
                server.setDifficulty(difficulty,true);
            }
            hold(p,MAIN_HAND,1);
            hold(p,MAIN_HAND,99);
            expect(data.state.missions.isEmpty() && p.getMainHandItem().is(slot),"early release");
            data.state.cooldowns.put(p.getUUID(),level.getGameTime()+600);
            hold(p,MAIN_HAND,100);
            expect(data.state.missions.isEmpty() && p.getMainHandItem().is(slot),"cooldown");
            data.state.cooldowns.remove(p.getUUID());
            hold(p,MAIN_HAND,100);
            expect(data.state.missions.size()==1 && p.getMainHandItem().is(slot),"main hand");
            var ops=new Operations(new Fleet());
            var first=data.state.missions.values().iterator().next();
            expect(first.beaconSlot==p.getInventory().selected && first.price==0 && first.prepaid,"main selection");
            hold(p,MAIN_HAND,100);
            expect(data.state.missions.size()==1 && data.state.missions.containsKey(first.id),"duplicate");
            ops.control(p,data,null,new String[]{"cancel"});
            expect(data.state.missions.isEmpty() && p.getMainHandItem().is(slot),"cancel");
            System.out.println("HAND passed 1/99 tick release, 100 tick dispatch, cooldown, duplicate and cancel");
            p.setItemInHand(OFF_HAND,p.getMainHandItem());
            p.setItemInHand(MAIN_HAND,ItemStack.EMPTY);
            hold(p,OFF_HAND,100);
            request=data.state.missions.values().iterator().next();
            expect(request.beaconSlot==Inventory.SLOT_OFFHAND && request.company==null && !request.paid,"offhand");
            p.setItemInHand(MAIN_HAND,new ItemStack(slot));
            expect(Operations.beacon(p,request.beaconSlot)==p.getOffhandItem(),"spare");
            System.out.println("HAND passed solo offhand dispatch and spare selection");
            // Register a nearby player to keep the native helicopter AI ticking during lift.
            var field=PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            lookup=(Map<UUID,ServerPlayer>)field.get(server.getPlayerList());
            actor=p;
            lookup.put(p.getUUID(),p);
            level.addNewPlayer(p);
        } catch(Throwable error) {
            System.out.println("HAND failed "+error);
            error.printStackTrace();
            done();
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (actor==null) return;
        try {
            var data=CommandData.get(event.getServer());
            expect(data.state.missions.containsKey(request.id),"lost mission "+request.reason);
            expect(actor.getMainHandItem().is(ModItems.BEACON.get()),"spent spare");
            if (!request.paid) {
                if (request.craft!=null && ticks%100==50) {
                    var level=actor.serverLevel();
                    var hull=level.getEntity(request.craft);
                    var pilot=level.getEntity(request.pilot);
                    System.out.println("HAND launch "+request.stage+" hull="+(hull==null?"missing":hull.tickCount+" at "+hull.position())+" pilot="+(pilot==null?"missing":pilot.tickCount));
                }
                expect(actor.getOffhandItem().is(ModItems.BEACON.get()),"spent before lift");
                expect(++ticks<1100,"takeoff timeout "+request.reason);
                return;
            }
            var craft=actor.serverLevel().getEntity(request.craft);
            expect(craft instanceof com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity v && v.getMaxPassengers()==7 &&
                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).toString().equals("ashvehicle:uh_60"),"expected seven seat UH-60");
            expect(actor.getOffhandItem().isEmpty() && request.price==0 && data.state.cooldowns.containsKey(actor.getUUID()),"settlement");
            System.out.println("HAND passed UH-60 launch, offhand spent once, spare retained, no RC");
            done();
        } catch(Throwable error) {
            System.out.println("HAND failed "+error);
            error.printStackTrace();
            done();
        }
    }
}
