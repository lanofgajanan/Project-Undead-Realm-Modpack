package com.undeadrealm.ballistics;

import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class BeaconProbe {
    static CommandData.Company old;
    static int step;
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server=event.getServer();
        if (!Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.medical") ||
            server.getTickCount()%10!=3 || step>2 || MedicalProbe.t<680) return;
        var p=server.getPlayerList().getPlayerByName("URProbe");
        if(p==null) return;
        var data=CommandData.get(server);
        var id=p.getUUID();
        try {
            if(step==0) {
                old=data.member(id);
                if(old==null || old.bank.balance!=36 || data.busy(old)) throw new AssertionError("reload");
                System.out.println("BEACON passed saved treasury");
                old.members.remove(id);
                data.state.cooldowns.remove(id);
                p.getInventory().clearContent();
                p.getInventory().add(new ItemStack(ModItems.BEACON.get()));
                TripProbe.command(p,"beacon");
                if(data.state.missions.size()!=1 || p.getInventory().isEmpty()) throw new AssertionError("reserve");
                step++;
            } else if (step==1) {
                if(data.state.missions.isEmpty()) throw new AssertionError("dispatch");
                var m=data.state.missions.values().iterator().next();
                if(!m.paid) return;
                if(!p.getInventory().isEmpty() || m.company!=null || m.price!=0) throw new AssertionError("double payment");
                System.out.println("BEACON passed solo takeoff "+m.x+" "+m.z);
                TripProbe.command(p,"cancel");
                step++;
            } else if (data.state.missions.isEmpty()) {
                if(old.bank.balance!=36 || !p.getInventory().isEmpty()) throw new AssertionError("settle");
                System.out.println("BEACON passed solo cancel");
                step++;
            }
        } catch (Throwable ex) {step=3;System.out.println("BEACON failed "+ex);}
        if(step==3 && old!=null) {old.members.put(id,CommandData.Rank.COMMANDER);data.setDirty();}
    }
}
