package com.undeadrealm.ballistics;

import java.util.UUID;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import net.minecraft.world.entity.Entity;
import com.neoalive.tacz_sewv.crew.VehicleAccessLive;
import net.minecraft.world.InteractionHand;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class RemoteProbe {
    static int step,age;
    static UUID hull,unit;
    static String stage="";
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server=event.getServer();
        if (!Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.remote") ||
            server.getTickCount()%10!=3 || step>5) return;
        var p=server.getPlayerList().getPlayerByName("URProbe");
        if(p==null || p.tickCount<130) return;
        var data=CommandData.get(server);
        var c=data.member(p.getUUID());
        var level=server.overworld();
        var shared=CommunitySavedData.get(level);
        var id=p.getUUID();
        try {
            if(step==0) {
                p.getInventory().clearContent();
                p.teleportTo(8.5,-60,8.5);
                var v=(VehicleEntity)BoardingProbe.create(level,"superbwarfare:ah_6");
                var pilot=(PmcUnitEntity)BoardingProbe.create(level,"simpleenemymod:pmcunit");
                data.state.cooldowns.remove(id);
                int x=Integer.getInteger("urb.origin",600),z=8;
                c.homeX=x;c.homeZ=z;c.hasHome=true;
                shared.addTower(new CommunitySavedData.TowerData("TestFlight",id.toString(),"URProbe","minecraft:overworld",8,-60,8,System.currentTimeMillis()+3600000));
                level.getChunk(x>>4,z>>4);
                pilot.setOwner(id);pilot.setPersistenceRequired();
                v.setEnergy(v.getMaxEnergy());
                hull=v.getUUID();unit=pilot.getUUID();
                for (Entity e:new Entity[]{v,pilot}) {
                    e.moveTo(x+.5,-60,z+.5);
                    if (!level.addFreshEntity(e)) throw new AssertionError("spawn");
                }
                VehicleAccessLive.stampOnMount(v,pilot);
                pilot.setupRoleGoals();
                var a=new CommandData.Asset();a.hull=true;a.owner=id;a.update(v);
                var b=new CommandData.Asset();b.owner=id;b.update(pilot);b.role="pilot";b.vehicle=hull;
                c.assets.put(hull,a);c.assets.put(unit,b);
                data.setDirty();
                System.out.println("REMOTE created "+hull+" pilot="+unit+" at "+v.position());
                step++;
            } else if(step==1) {
                if (++age<14) return;
                if(level.getEntity(hull)!=null && age<100) return;
                System.out.println("REMOTE wake unloaded="+(level.getEntity(hull)==null)+" assigned="+c.assets.containsKey(hull)+" signal="+Fleet.signal(level,p.blockPosition(),c));
                TripProbe.command(p,"extract "+hull);
                step++;
            } else {
                var m=data.state.missions.values().stream().filter(t->t.payer.equals(id)).findFirst().orElse(null);
                if(m==null) {
                    if(step!=5 || Math.hypot(p.getX()-c.homeX,p.getZ()-8)>20 || c.bank.balance!=36) throw new AssertionError(c.outcome+" "+p.position()+" step="+step);
                    System.out.println("REMOTE passed "+p.position()+" "+c.outcome);
                    shared.removeTower("TestFlight");step=6;return;
                }
                var v=(VehicleEntity)level.getEntity(hull);
                if (!stage.equals(m.stage.name()) || ++age%10==0) {
                    stage=m.stage.name();
                    System.out.println("REMOTE "+stage+" "+m.reason+" "+(v==null?"missing":v.position()+" ground="+v.onGround()+" rider="+v.getFirstPassenger()));
                }
                if (m.stage==Mission.Stage.BOARD && step==2 && v!=null) {
                    p.teleportTo(v.getX()+2,v.getY(),v.getZ());
                    v.interact(p,InteractionHand.MAIN_HAND);
                    if (p.getVehicle()!=v || v.getSeatIndex(p)<1) throw new AssertionError("boarding");
                    step++;
                } else if (step==3 && m.stage==Mission.Stage.BOARD) {
                    TripProbe.command(p,"depart");step++;
                } else if (m.stage==Mission.Stage.UNLOAD && p.isPassenger()) {p.stopRiding();step=5;}
            }
        } catch(Throwable ex) {step=6;System.out.println("REMOTE failed "+ex);ex.printStackTrace();}
    }
}
