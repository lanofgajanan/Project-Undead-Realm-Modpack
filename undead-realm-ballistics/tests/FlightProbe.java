package com.undeadrealm.ballistics;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.neoalive.tacz_sewv.entity.ai.support.FlightOrders;
import com.neoalive.tacz_sewv.bridge.IHelicopterPilot;
import com.neoalive.tacz_sewv.bridge.IPmcDowned;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import java.util.UUID;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class FlightProbe {
    static VehicleEntity aircraft;
    static PmcUnitEntity pilot,patient;
    static int ticks;
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.diagnostic") || ticks>1200) return;
        var level=event.getServer().overworld();
        ticks++;
        if (ticks==1) {
            for(Entity e:level.getAllEntities()) if(e.getTags().contains("urbtest")) e.discard();
            var home=level.getSharedSpawnPos();
            var pos=Operations.pad(level,home.getX(),home.getZ());
            if (pos==null) {System.out.println("FLIGHT no test pad");ticks=1201;return;}
            aircraft=(VehicleEntity)BoardingProbe.create(level,"superbwarfare:ah_6");
            pilot=(PmcUnitEntity)BoardingProbe.create(level,"simpleenemymod:pmcunit");
            patient=(PmcUnitEntity)BoardingProbe.create(level,"simpleenemymod:pmcunit");
            pilot.setOwner(UUID.randomUUID());patient.setOwner(UUID.randomUUID());
            aircraft.setEnergy(aircraft.getMaxEnergy());
            for(Entity e:new Entity[]{aircraft,pilot,patient}) {
                e.addTag("urbtest");
                e.moveTo(pos.getX()+.5,pos.getY()+.2,pos.getZ()+.5);
                level.addFreshEntity(e);
            }
            pilot.startRiding(aircraft);
            pilot.setupRoleGoals();
            if(pilot.goalSelector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof com.neoalive.tacz_sewv.entity.ai.goal.DriveHelicopterGoal)) com.neoalive.tacz_sewv.entity.ai.goal.VehicleAiGoals.addDriveGoals(pilot);
            patient.getPersistentData().putBoolean("urbKit",true);
            ((IPmcDowned)patient).sewv$setDowned(true,level.getGameTime()+1800);
        }
        if (ticks==20 || ticks==80 || ticks==220 || ticks==450) {
            System.out.println("CHECK tick="+ticks+" pilot="+pilot.tickCount+" patient="+patient.tickCount+" air="+aircraft.tickCount+" tag="+patient.getPersistentData());
            System.out.println("GOALS "+pilot.goalSelector.getAvailableGoals().stream().map(g->g.getGoal().getClass().getSimpleName()+(g.isRunning()?"*":"")).toList());
        }
        if (ticks==30) FlightOrders.takeoff(pilot,aircraft,40);
        if (ticks==180) FlightOrders.landNear(pilot,aircraft,level.getSharedSpawnPos().offset(48,0,0),null);
        if (ticks%40==0) System.out.println("FLIGHT "+ticks+" "+aircraft.position()+" ground="+aircraft.onGround()+" cmd="+((IHelicopterPilot)pilot).sewv$getHeliCommand()+" pilot="+aircraft.getSeatIndex(pilot)+" fuel="+aircraft.getEnergy());
        if (ticks==200 || ticks==202) System.out.println("ARK "+ticks+" down="+((IPmcDowned)patient).sewv$isDowned()+" equipped="+patient.getPersistentData().getBoolean("urbKit"));
        if (ticks==1200) {pilot.discard();aircraft.discard();patient.discard();}
    }
}
