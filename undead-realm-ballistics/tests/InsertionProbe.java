package com.undeadrealm.ballistics;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.neoalive.tacz_sewv.entity.ai.goal.*;
import static com.undeadrealm.ballistics.AuthorityProbe.expect;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class InsertionProbe {
    static Mission m;
    static VehicleEntity hull;
    static PmcUnitEntity pilot;
    static List<PmcUnitEntity> troops=new ArrayList<>();
    static ServerPlayer p;
    static int ticks;
    static boolean mounted,returned,dropped;
    static CommandData.Company c;
    static void fail(Throwable t){p=null;System.out.println("INSERT failed "+t);t.printStackTrace();}
    @SubscribeEvent @SuppressWarnings("unchecked")
    public static void start(ServerStartedEvent e) {
        if(!Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.insert"))return;
        try {
            var level=e.getServer().overworld();
            var data=CommandData.get(e.getServer());
            p=BoardingProbe.player(level,"Dispatcher");p.moveTo(8.5,-60,2.5);
            var f=PlayerList.class.getDeclaredField("playersByUUID");f.setAccessible(true);
            ((Map<UUID,ServerPlayer>)f.get(e.getServer().getPlayerList())).put(p.getUUID(),p);
            for(int i=-1;i<8;i++)level.getChunk(i,0);
            level.addNewPlayer(p);
            c=data.create(p.getUUID(),"InsertOps");
            c.hasHome=true;c.homeX=8;c.homeZ=8;
            CommunitySavedData.get(level).addTower(new CommunitySavedData.TowerData("Flight",p.getUUID().toString(),"Dispatcher",
                "minecraft:overworld",8,-60,8,System.currentTimeMillis()+600000));
            hull=(VehicleEntity)BoardingProbe.create(level,"ashvehicle:mh_60m");
            hull.moveTo(8.5,-59.8,8.5);hull.setEnergy(hull.getMaxEnergy());
            expect(level.addFreshEntity(hull),"airframe");
            for(int i=0;i<4;i++){
                var u=(PmcUnitEntity)BoardingProbe.create(level,"simpleenemymod:pmcunit");
                u.setOwner(p.getUUID());u.setPersistenceRequired();u.moveTo(13.5,-60,8.5+i);
                expect(level.addFreshEntity(u),"soldier");
                if(i==0){
                    pilot=u;expect(pilot.startRiding(hull),"pilot");
                    pilot.setupRoleGoals();
                    ((com.neoalive.tacz_sewv.bridge.IHelicopterPilot)pilot).sewv$setHeliCommand(3);
                    if(pilot.goalSelector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof DriveHelicopterGoal))
                        VehicleAiGoals.addDriveGoals(pilot);
                }else troops.add(u);
            }
            var fleet=new Fleet();
            fleet.register(p,data,c,hull);
            for(var u:troops) {
                fleet.refresh(data,u);
                PairProbe.cmd(p,"squad "+u.getUUID()+" Raven");
            }
            fleet.refresh(data,pilot);
            PairProbe.cmd(p,"crew "+pilot.getUUID()+" "+hull.getUUID()+" pilot");
            PairProbe.cmd(p,"rename "+hull.getUUID()+" Kite");
            expect(c.assets.get(hull.getUUID()).label().startsWith("Kite"),"callsign");
            System.out.println("INSERT tracking PMC "+pilot.getType().clientTrackingRange()+" chunks, hull "+hull.getType().clientTrackingRange());
        }catch(Throwable t){fail(t);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        if(p==null)return;
        try {
            var data=CommandData.get(e.getServer());
            if(++ticks<40)return;
            if(ticks==40){
                m=Operations.request(p,data,c,new String[]{"insert",hull.getUUID().toString(),"Raven","88","8"});
                expect(m.team.size()==troops.size(),"squad");
            }
            if(ticks>=40 && ticks<=65 && ticks%5==0)System.out.println("STAGE "+ticks+" position "+hull.position()+" grounded="+hull.onGround()+" velocity="+hull.getDeltaMovement()+" count="+hull.getPassengers().size()+" troops="+troops.stream().map(u->u.distanceTo(hull)+":"+u.isPassenger()+":"+u.onGround()).toList());
            if(ticks%80==0) System.out.println("INSERT "+ticks+" "+m.stage+" "+m.reason+" "+hull.position()+" seats="+hull.getPassengers().size()+" rope="+m.ropeTick);
            if(hull.getPassengers().size()==4 && hull.getFirstPassenger()==pilot)mounted=true;
            if(m.stage==Mission.Stage.RETURN)returned=true;
            if(mounted && troops.stream().allMatch(u->u.isAlive() && !u.isPassenger() && Math.hypot(u.getX()-88,u.getZ()-8)<32))dropped=true;
            expect(ticks<3000,"timeout "+m.reason);
            if(!data.busy(c)){
                expect(mounted && returned && dropped && "Parked".equals(c.outcome) && hull.getFirstPassenger()==pilot,
                    "result "+c.outcome+" boarded="+mounted+" dropped="+dropped+" returned="+returned);
                System.out.println("INSERT passed native rope="+m.ropeTick+" landing="+m.landingOnly+" seats="+hull.getPassengers().size());
                p=null;
            }
        }catch(Throwable t){fail(t);}
    }
}
