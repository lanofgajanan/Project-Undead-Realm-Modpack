package com.undeadrealm.ballistics;

import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import top.theillusivec4.curios.api.CuriosApi;
import team.creative.playerrevive.server.PlayerReviveServer;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class MedicalProbe {
    static int t;
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server=event.getServer();
        if (!Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.medical") || t>960) return;
        var p=server.getPlayerList().getPlayerByName("URProbe");
        if (p==null || p.tickCount<380) return;
        t++;
        try {
            if (t==1) {
                var ground=p.serverLevel().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.blockPosition());
                p.teleportTo(ground.getX()+.5,ground.getY(),ground.getZ()+.5);
                p.fallDistance=0;
                p.getAbilities().flying=false;
                System.out.println("MEDICAL start "+ground);
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.getInventory().clearContent();
                p.getPersistentData().remove("urbCooldown");
                p.getInventory().add(new ItemStack(ModItems.ARK.get()));
                var inv=CuriosApi.getCuriosInventory(p).orElseThrow();
                if(inv.getStacksHandler("charm").orElseThrow().getSlots()!=1) throw new AssertionError("charm size");
                inv.setEquippedCurio("charm",0,ItemStack.EMPTY);
                PlayerReviveServer.startBleeding(p,p.damageSources().generic());
            }
            if (t==208) {
                if(!Medical.bleeding(p) || !p.getInventory().contains(new ItemStack(ModItems.ARK.get()))) throw new AssertionError("spare fired");
                PlayerReviveServer.revive(p);
                System.out.println("MEDICAL passed spare");
            }
            if (t==250 || t==450) {
                if(t==250) CuriosApi.getCuriosInventory(p).orElseThrow().setEquippedCurio("charm",0,new ItemStack(ModItems.ARK.get()));
                PlayerReviveServer.startBleeding(p,p.damageSources().generic());
            }
            if(t==380) {
                if (!Medical.bleeding(p)) throw new AssertionError("too early");
                PlayerReviveServer.revive(p);
            }
            if (t==400) {
                if(CuriosApi.getCuriosInventory(p).orElseThrow().findFirstCurio(ModItems.ARK.get()).isEmpty()) throw new AssertionError("lost equipped");
                System.out.println("MEDICAL passed manual");
            }
            if(t==648 && !Medical.bleeding(p)) throw new AssertionError("countdown");
            if(t==660) {
                if (Medical.bleeding(p) || CuriosApi.getCuriosInventory(p).orElseThrow().findFirstCurio(ModItems.ARK.get()).isPresent() ||
                    p.getInventory().countItem(ModItems.ARK.get())!=1) throw new AssertionError("automatic");
                System.out.println("MEDICAL passed automatic "+p.getHealth());
            }
            if(t==685) {
                p.getPersistentData().putLong("urbCooldown",p.level().getGameTime()+6000);
                CuriosApi.getCuriosInventory(p).orElseThrow().setEquippedCurio("charm",0,new ItemStack(ModItems.ARK.get()));
                PlayerReviveServer.startBleeding(p,p.damageSources().generic());
            }
            if(t==882 && !Medical.bleeding(p))throw new AssertionError("early second kit");
            if(t==895) {
                if(Medical.bleeding(p) || CuriosApi.getCuriosInventory(p).orElseThrow().findFirstCurio(ModItems.ARK.get()).isPresent())
                    throw new AssertionError("repeat kit");
                p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                System.out.println("MEDICAL passed immediate second A.R.K.");
            }
        } catch(Throwable ex) { t=961;System.out.println("MEDICAL failed "+ex);ex.printStackTrace(); }
    }
}
