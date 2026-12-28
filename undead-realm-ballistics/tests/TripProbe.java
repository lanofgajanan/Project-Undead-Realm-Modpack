package com.undeadrealm.ballistics;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class TripProbe {
    static int step,age;
    static boolean done;
    static String stage="";
    static long before;
    static void command(ServerPlayer p,String s) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"squad "+s);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server=event.getServer();
        if (done || !Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.trip") || server.getTickCount()%10!=3) return;
        var p=server.getPlayerList().getPlayerByName("URProbe");
        if (p==null || !p.isAlive() || p.tickCount<150) return;
        var data=CommandData.get(server);
        var c=data.member(p.getUUID());
        var l=server.overworld();
        try {
            if (step==0) {
                if(c==null) throw new AssertionError("missing company");
                data.state.cooldowns.remove(p.getUUID());
                p.getInventory().clearContent();
                p.teleportTo(.5,-60,.5);
                c.bank.balance=18;
                command(p,"emergency 112 0");
                if(data.busy(c)) throw new AssertionError("unfunded flight");
                System.out.println("TRIP passed low funds");
                p.getInventory().add(new ItemStack(ModItems.CASH_BUNDLE.get(),10));
                step++;
            } else if (step==1) {
                command(p,"deposit 90");
                if(c.bank.balance!=108 || !p.getInventory().isEmpty()) throw new AssertionError("deposit");
                step++;
            } else if (step==2) {
                before=c.bank.balance;
                // Occupy both wake slots with missing contractor UUIDs, then let both deadlines expire naturally.
                for(int i=0;i<2;i++) {
                    var blocker=new Mission();
                    blocker.contractor=true;
                    blocker.craft=java.util.UUID.randomUUID();
                    blocker.payer=java.util.UUID.randomUUID();
                    blocker.stage=Mission.Stage.WAKE;
                    blocker.created=blocker.progress=l.getGameTime();
                    blocker.deadline=blocker.created+40;
                    blocker.lastX=i*48;
                    data.state.missions.put(blocker.id,blocker);
                }
                command(p,"emergency 112 0");
                step++;
            } else {
                var m=data.state.missions.values().stream().filter(t->t.payer.equals(p.getUUID())).findFirst().orElse(null);
                if (m==null) {
                    if(step!=5 || c.bank.balance!=before-72 || !c.bank.pending.isEmpty() || p.isPassenger() ||
                        Math.hypot(p.getX()-112,p.getZ())>24) throw new AssertionError("end "+step+" "+c.outcome+" "+p.position()+" "+c.bank.balance);
                    System.out.println("TRIP passed "+p.position()+" balance="+c.bank.balance);
                    done=true;return;
                }
                if(l.getGameTime()-m.created<40 && (m.stage!=Mission.Stage.QUEUED || !c.bank.pending.isEmpty()))
                    throw new AssertionError("queue bypass");
                var v=m.craft==null?null:(VehicleEntity)l.getEntity(m.craft);
                if (!stage.equals(m.stage.name()) || ++age%8==0) {
                    stage=m.stage.name();
                    System.out.println("TRIP "+stage+" "+m.reason+" "+(v==null?"missing":v.position()+" ground="+v.onGround())+" price="+c.bank.balance+" holds="+c.bank.pending.size());
                }
                if (m.stage==Mission.Stage.BOARD && step==3 && v!=null) {
                    p.teleportTo(v.getX()+2,v.getY(),v.getZ());
                    var evt=new PlayerInteractEvent.EntityInteract(p,InteractionHand.MAIN_HAND,v);
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(evt);
                    if(!evt.isCanceled()) v.interact(p,InteractionHand.MAIN_HAND);
                    if (p.getVehicle()!=v || v.getSeatIndex(p)<1) throw new AssertionError("boarding "+evt.isCanceled()+" "+v.getPersistentData());
                    step++;
                } else if (step==4 && m.stage==Mission.Stage.BOARD) {
                    command(p,"depart");
                    step++;
                } else if (m.stage==Mission.Stage.UNLOAD && p.isPassenger()) p.stopRiding();
            }
        } catch(Throwable ex) { done=true;System.out.println("TRIP failed "+ex);ex.printStackTrace(); }
    }
}
