package com.undeadrealm.ballistics;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.neoalive.tacz_sewv.bridge.IHelicopterPilot;
import com.neoalive.tacz_sewv.crew.VehicleAccessLive;
import com.neoalive.tacz_sewv.entity.ai.core.HullFacts;
import com.neoalive.tacz_sewv.entity.ai.goal.DriveHelicopterGoal;
import com.neoalive.tacz_sewv.entity.ai.support.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;
import static com.undeadrealm.ballistics.CommandData.*;
import static com.undeadrealm.ballistics.CommandCenter.*;
import static com.undeadrealm.ballistics.Mission.Stage.*;

final class Operations {
    private static final TicketType<UUID> WAKE_TICKET=TicketType.create("urb_wake",UUID::compareTo,80);
    private static final TicketType<UUID> AIR_TICKET=TicketType.create("urb_air",UUID::compareTo,80);
    private final Map<UUID,ChunkPos> airspace=new HashMap<>();
    private final Map<UUID,ChunkPos> wake=new HashMap<>();
    private final Map<UUID,ServerBossEvent> bars=new HashMap<>();
    private final Fleet fleet;
    private int pressure;
    Operations(Fleet fleet) {this.fleet=fleet;}
    int tickets(){return wake.size()+airspace.size();}
    int centers(){
        var chunks=new HashSet<>(wake.values());
        chunks.addAll(airspace.values());
        return chunks.size();
    }
    int active(State state){return (int)state.missions.values().stream().filter(m->m.stage!=QUEUED).count();}

    private static boolean inside(ServerLevel l,int x,int z) {
        return Math.abs((long)x)<29999900 && Math.abs((long)z)<29999900 && l.getWorldBorder().isWithinBounds(new BlockPos(x,64,z));
    }
    private static boolean mine(Mission m,Company c,UUID id) {
        return c!=null && c.id.equals(m.company) || m.payer.equals(id);
    }

    static ResourceLocation contractor(boolean rescue) {
        return ResourceLocation.parse(rescue?"ashvehicle:uh_60":"superbwarfare:ah_6");
    }

    static Mission request(ServerPlayer p,CommandData data,Company c,String[] args) {
        check(BallisticsConfig.FLIGHTS.get(),"Flights disabled.");
        check(p.level()==p.server.overworld() && !p.isPassenger(),"Stand in the Overworld.");
        var l=p.serverLevel();
        var m=new Mission();
        m.payer=p.getUUID(); m.company=c==null?null:c.id;
        m.created=l.getGameTime(); m.pickupX=p.getBlockX(); m.pickupZ=p.getBlockZ();
        m.passengers.add(m.payer);
        m.prepaid=args[0].equals("beacon");
        m.emergency=m.prepaid || args[0].equals("emergency");
        m.contractor=m.emergency || args[0].startsWith("hire");
        check(!m.contractor || l.getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL,
            "Contractor pilots cannot fly on Peaceful.");
        if(m.contractor) check(BuiltInRegistries.ENTITY_TYPE.containsKey(contractor(m.emergency)),
            m.emergency?"UH-60 unavailable. Check AshVehicle before dispatch.":"AH-6 unavailable.");
        boolean insert=args[0].equals("insert");
        boolean deploy=insert || args[0].endsWith("deploy");
        m.pickup=!deploy && !args[0].equals("insert");
        if(m.pickup)m.reason=m.emergency?"UH-60 Black Hawk • 20s prep":"Preparing pickup • 20s";
        m.price=m.prepaid || !m.contractor?0:m.emergency?72:deploy?45:36;
        if (!m.emergency) {
            check(c!=null && c.hasHome && Fleet.signal(l,p.blockPosition(),c),"Set a home pad and get tower signal.");
            if (deploy) check(Math.hypot(c.homeX-m.pickupX,c.homeZ-m.pickupZ)<32,"Deploy from your home pad.");
        }
        var state=data.state;
        check(state.missions.size()<32 && state.missions.values().stream().noneMatch(other->mine(other,c,m.payer)),"Operation already reserved or queue full.");
        long remaining=state.cooldowns.getOrDefault(m.payer,0L)-m.created;
        check(remaining<=0,"Dispatch available in "+((remaining+19)/20)+"s.");
        if (c!=null && c.hasHome) {m.homeX=c.homeX; m.homeZ=c.homeZ;}
        else {
            BlockPos spawn=p.getRespawnDimension()==Level.OVERWORLD?p.getRespawnPosition():null;
            if (spawn==null) spawn=l.getSharedSpawnPos();
            m.homeX=spawn.getX(); m.homeZ=spawn.getZ();
        }
        m.x=m.homeX; m.z=m.homeZ;
        if (deploy || m.emergency && args.length>1) {
            int i=insert?3:m.contractor?1:2;
            m.x=number(args[i]); m.z=number(args[i+1]);
        }
        check(inside(l,m.x,m.z),"Outside world border.");
        if (!m.contractor) {
            m.craft=find(c.assets.keySet(),args[1]);
            Asset a=c.assets.get(m.craft);
            check(a.hull && a.dimension.equals("minecraft:overworld"),"Select a registered Overworld aircraft.");
            for (var entry:c.assets.entrySet()) if (m.craft.equals(entry.getValue().vehicle) && entry.getValue().role.equals("pilot")) m.pilot=entry.getKey();
            check(m.pilot!=null,"Assign a pilot in Crew.");
            m.lastX=a.x; m.lastZ=a.z;
            if(insert) {
                check(Math.hypot(m.x-m.homeX,m.z-m.homeZ)>40,"Choose a drop zone over 40m from home.");
                m.squad=args[2];
                for(var entry:c.assets.entrySet()){
                    Asset unit=entry.getValue();
                    if(!unit.hull && unit.vehicle==null && !m.squad.isBlank() && m.squad.equals(unit.squad))m.team.add(entry.getKey());
                }
                check(!m.team.isEmpty(),"No unassigned soldiers in this squad.");
                check(m.team.size()<=a.seats,"Need "+m.team.size()+" passenger seats. Check Fleet.");
                m.reason="Staging "+m.squad+" • "+m.team.size()+" soldiers";
            }
        }
        if (c!=null && !m.prepaid) for (UUID who:c.members.keySet()) {
            ServerPlayer friend=p.server.getPlayerList().getPlayer(who);
            if (friend!=null && friend.level()==l && p.distanceToSqr(friend)<32*32 && c.permits(who,Rank.MEMBER)) m.passengers.add(who);
        }
        if (m.prepaid) check(beacon(p,-1)!=null,"Carry a distress beacon.");
        if (m.contractor) check(pad(l,m.pickupX,m.pickupZ)!=null,"Move to a clear pickup area first.");
        if (m.price>0) check(c!=null && c.bank.available()>=m.price,"Insufficient available company RC.");
        state.missions.put(m.id,m);
        p.sendSystemMessage(Component.literal("Requested "+m.x+" "+m.z+" • "+(m.prepaid?"prepaid":m.price+" RC")+" • /squad"));
        return m;
    }

    static ItemStack beacon(ServerPlayer p,int slot) {
        var inventory=p.getInventory();
        if (slot>=0 && slot<inventory.getContainerSize() && inventory.getItem(slot).is(ModItems.BEACON.get()))
            return inventory.getItem(slot);
        if (p.getMainHandItem().is(ModItems.BEACON.get())) return p.getMainHandItem();
        if (p.getOffhandItem().is(ModItems.BEACON.get())) return p.getOffhandItem();
        for (var stack:inventory.items) if (stack.is(ModItems.BEACON.get())) return stack;
        return null;
    }

    void control(ServerPlayer p,CommandData data,Company c,String[] args) {
        var m=data.state.missions.values().stream().filter(x->mine(x,c,p.getUUID())).findFirst()
            .orElseThrow(()->new IllegalArgumentException("No mission."));
        var l=p.server.overworld();
        switch(args[0]) {
            case "cancel" -> {
                if (m.stage==QUEUED || m.stage==WAKE) finish(l,data,m,"Cancelled",false);
                else m.cancelled=true;
            }
            case "extend" -> {check(m.stage==BOARD && !m.extended,"Not available.");m.extended=true;m.deadline+=1200;}
            case "depart" -> {check(m.stage==BOARD,"Not boarding.");m.deadline=l.getGameTime();}
            case "redirect","return" -> {
                check(m.stage==TRANSIT && m.ropeTick==0 && p.level()==l && (m.emergency || Fleet.signal(l,p.blockPosition(),c)),"Need active transit and signal.");
                int x=m.homeX,z=m.homeZ;
                if (args[0].equals("redirect")) {x=number(args[1]);z=number(args[2]);}
                check(inside(l,x,z),"Outside world border.");
                if(args[0].equals("return") && !m.team.isEmpty())m.stage=RETURN;
                m.x=x; m.z=z; m.issued=false; m.deadline=l.getGameTime()+12000;
            }
        }
    }

    @SubscribeEvent public void tick(ServerTickEvent.Post event) {
        MinecraftServer server=event.getServer();
        if (server.getTickCount()%10!=0) return;
        ServerLevel level=server.overworld();
        var data=CommandData.get(server);
        if (data.state.missions.isEmpty()) return;
        pressure=Math.clamp(pressure+(server.getAverageTickTimeNanos()>48000000?1:-1),0,10);
        long now=level.getGameTime();
        var jobs=new ArrayList<>(data.state.missions.values());
        jobs.sort(Comparator.comparingLong(m->m.created-(m.emergency?2400:0)));
        int slot=0;
        for (Mission m:jobs) {
            Company c=data.state.companies.get(m.company);
            ServerPlayer payer=server.getPlayerList().getPlayer(m.payer);
            if (m.stage==QUEUED) {
                m.reason="Queue "+(++slot)+(pressure>=4?" • server busy":"");
                if (now-m.created>12000 || !BallisticsConfig.FLIGHTS.get()) {finish(level,data,m,"Queue expired",false);continue;}
                if(m.pickup && now<m.created+400) {m.reason=(m.emergency?"UH-60 Black Hawk • ":"Preparing pickup • ")+((m.created+419-now)/20)+"s";continue;}
                if (active(data.state)>=2 || pressure>=4) continue;
                if (payer==null || payer.level()!=level || !payer.isAlive() || payer.isSpectator() ||
                    (!m.prepaid && (c==null || !c.permits(m.payer,Rank.OFFICER))) ||
                    (!m.emergency && !Fleet.signal(level,payer.blockPosition(),c)) ||
                    (m.price>0 && !c.bank.hold(m.id,m.price,false))) {
                    finish(level,data,m,"Dispatch no longer authorized or affordable",true); continue;
                }
                stage(m,WAKE,now,600,"Checking crew");
                data.setDirty();
                continue;
            }
            try { advance(level,data,c,m,payer,now); }
            catch (RuntimeException ex) {
                UndeadRealmBallistics.LOGGER.error("Operation {} failed",m.id,ex);
                finish(level,data,m,"Flight integration failed",true);
            }
            data.setDirty();
        }
    }

    private static void stage(Mission m,Mission.Stage stage,long now,int duration,String reason) {
        m.stage=stage;m.deadline=now+duration;m.progress=now;m.reason=reason;m.issued=false;m.launched=false;
    }

    private void advance(ServerLevel l,CommandData data,Company c,Mission m,ServerPlayer payer,long now) {
        if (m.stage==WAKE && m.contractor && m.craft==null) {
            if (l.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL) {
                finish(l,data,m,"Contractor pilots cannot fly on Peaceful",true); return;
            }
            if (payer==null || (m.prepaid && beacon(payer,m.beaconSlot)==null) || !hire(l,m)) {
                finish(l,data,m,"No safe contractor approach or beacon missing",true); return;
            }
        }
        Entity found=fleet.live(m.craft);
        if (!(found instanceof VehicleEntity v)) {
            if (now>=m.deadline || now-m.progress>600 || !m.contractor && (c==null || !c.assets.containsKey(m.craft))) {
                finish(l,data,m,"Aircraft destroyed or unverified",true); return;
            }
            ticket(l,m,m.lastX,m.lastZ);
            return;
        }
        if (v.level()!=l || v.isWreck() || v.getHealth()<=0) {
            finish(l,data,m,"Aircraft lost",true);return;
        }
        if (v.getBlockX()!=m.lastX || v.getBlockZ()!=m.lastZ) {m.progress=now;m.lastX=v.getBlockX();m.lastZ=v.getBlockZ();}
        boolean grounded=v.onGround() && v.getDeltaMovement().lengthSqr()<.015;
        boolean occupied=v.getPassengers().stream().anyMatch(e->e instanceof Player);
        Entity crew=fleet.live(m.pilot);
        if (!(crew instanceof PmcUnitEntity pilot) || PmcDownedSupport.isDowned(crew)) {
            if (now<m.deadline && now-m.progress<600 && crew==null) {ticket(l,m,m.lastX,m.lastZ);return;}
            finish(l,data,m,"Pilot unavailable",true);return;
        }
        if (m.stage==WAKE) {
            if (!m.contractor && now>=m.deadline) {finish(l,data,m,"Crew readiness expired",true);return;}
            ticket(l,m,v.getBlockX(),v.getBlockZ());
            if (!m.contractor && !grounded && v.getFirstPassenger()!=pilot && v.getFirstPassenger()==null) return;
            if (!HullFacts.isHelicopterHull(v) || v.getLocked() || (v.hasEnergyStorage() && v.getEnergy()<=0) ||
                (!m.contractor && (c==null || !c.assets.containsKey(m.craft) || !c.assets.containsKey(m.pilot) ||
                !c.members.containsKey(pilot.getOwnerUUID()) || !Fleet.ownedBy(v,c.assets.get(m.craft).owner))) ||
                (v.getFirstPassenger()!=pilot && (!grounded || v.getFirstPassenger()!=null || pilot.isPassenger() ||
                pilot.distanceToSqr(v)>64 || !pilot.startRiding(v))) || v.getFirstPassenger()!=pilot ||
                v.getPassengers().size()>=v.getMaxPassengers() || occupied) {
                finish(l,data,m,"Check pilot seat, fuel, health, ownership and capacity",true);return;
            }
            if (m.contractor) {
                if (payer==null || payer.level()!=l || !payer.isAlive() || payer.isSpectator() ||
                    (m.prepaid && beacon(payer,m.beaconSlot)==null) || now>=m.deadline || !BallisticsConfig.FLIGHTS.get()) {
                    finish(l,data,m,"Dispatch aborted before takeoff",true);
                    return;
                }
                if (!m.launched) {
                    FlightOrders.takeoff(pilot,v,40);
                    m.launched=true;
                    m.departTick=now;
                    return;
                }
                if (grounded || v.getY()<m.launchY+3) return;
            }
            if (m.prepaid) {
                ItemStack stack=payer==null?null:beacon(payer,m.beaconSlot);
                if (stack==null) {finish(l,data,m,"Beacon missing",true);return;}
                stack.shrink(1);
                payer.getInventory().setChanged();
                payer.displayClientMessage(Component.translatable("urb.beacon.inbound",m.pickupX,m.pickupZ)
                    .withStyle(net.minecraft.ChatFormatting.AQUA),true);
            }
            if (m.price>0) {
                if (!c.bank.finish(m.id,true)) {finish(l,data,m,"Reservation unavailable",true);return;}
                c.bank.log(m.id,m.payer,"Flight",-m.price);
            }
            if(!m.team.isEmpty()){
                if(!grounded || payer==null || !c.permits(m.payer,Rank.OFFICER) ||
                    Math.hypot(v.getX()-m.homeX,v.getZ()-m.homeZ)>32 || !boardTeam(m,c,v)) {
                    finish(l,data,m,"Stage the whole squad within 12m of an empty, piloted aircraft at home",true);
                    return;
                }
                if(pilot.goalSelector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof DriveHelicopterGoal))
                    com.neoalive.tacz_sewv.entity.ai.goal.VehicleAiGoals.addDriveGoals(pilot);
                m.originX=v.getBlockX();m.originZ=v.getBlockZ();
            }
            m.paid=true;
            data.state.cooldowns.put(m.payer,now+6000);
            long departed=m.departTick;
            if(!m.team.isEmpty())stage(m,TRANSIT,now,12000,"Inserting "+m.squad);
            else stage(m,APPROACH,now,12000,"Inbound");
            if (m.contractor) { m.launched=true; m.departTick=departed; }
            release(l,m);
        }
        if (v.getFirstPassenger()!=pilot) {finish(l,data,m,"Pilot left aircraft",true);return;}
        if ((v.hasEnergyStorage() && v.getEnergy()<=0) || !BallisticsConfig.FLIGHTS.get() || !occupied && payer==null && (c==null || c.members.keySet().stream()
            .noneMatch(id->c.permits(id,Rank.OFFICER) && l.getServer().getPlayerList().getPlayer(id)!=null))) m.cancelled=true;
        // Retain the exact remote hull while its destination ticket moves. Passengers may still be waiting for their own chunk stream.
        if (occupied || l.getNearestPlayer(v,64)==null) {
            ChunkPos pos=v.chunkPosition();
            if (!pos.equals(airspace.get(m.id))) releaseAir(l,m);
            l.getChunkSource().addRegionTicket(AIR_TICKET,pos,2,m.id,true);
            airspace.put(m.id,pos);
        } else releaseAir(l,m);
        // Finish an active native descent before permitting a cancellation to move the aircraft.
        if(m.ropeTick>0 && m.stage==TRANSIT && !m.landingOnly && now-m.ropeTick<800 &&
            DriveHelicopterGoal.isRappelRequested(v)) {
            ticket(l,m,m.x,m.z);
            m.reason="Rappel • "+m.squad+" • "+(v.getPassengers().size()-1)+" aboard";
            var activeBar=bars.get(m.id);
            if(activeBar!=null)activeBar.setName(Component.literal(m.reason));
            return;
        }
        if (m.cancelled || m.stage==SUSPENDED || now>=m.deadline && m.stage!=BOARD && m.stage!=UNLOAD) {
            if (!grounded) {
                if (m.stage!=SUSPENDED) {
                    FlightOrders.emergencyLand(pilot,v);
                    stage(m,SUSPENDED,now,1200,"Emergency landing");
                    releaseWake(l,m);
                } else if (now>=m.deadline) finish(l,data,m,"Landing handed to native pilot",true);
                return;
            }
            if(!m.team.isEmpty())unloadTeam(m,l,v);
            if (!occupied) {finish(l,data,m,"Stood down",false);return;}
            m.cancelled=false;stage(m,UNLOAD,now,600,"Disembark");
        }
        if (m.stage==BOARD) {
            ticket(l,m,v.getBlockX(),v.getBlockZ());
            long seconds=Math.max(0,(m.deadline-now)/20);
            if (!m.warned && seconds<=10) {
                m.warned=true;
                for (UUID passenger:m.passengers) {
                    ServerPlayer expected=l.getServer().getPlayerList().getPlayer(passenger);
                    if (expected!=null && expected.getVehicle()!=v)
                        expected.sendSystemMessage(Component.literal("Boarding closes in "+seconds+"s • "+v.blockPosition().toShortString()));
                }
            }
            m.reason="Board now • "+seconds+"s";
            if (now>=m.deadline) {
                if (!occupied) {
                    if (m.contractor) {finish(l,data,m,"No passenger boarded",false);return;}
                    stage(m,RETURN,now,12000,"No passengers • returning");
                    return;
                }
                m.originX=v.getBlockX();
                m.originZ=v.getBlockZ();
                stage(m,TRANSIT,now,12000,"Departing");
            }
        } else if (m.stage==UNLOAD) {
            ticket(l,m,v.getBlockX(),v.getBlockZ());
            m.reason="Disembark • "+Math.max(0,(m.deadline-now)/20)+"s";
            if (!occupied && grounded) {
                if (!m.contractor && Math.hypot(v.getX()-m.homeX,v.getZ()-m.homeZ)>24) stage(m,RETURN,now,12000,"Returning");
                else {finish(l,data,m,"Arrived",false);return;}
            } else if (now>=m.deadline+1200) {
                finish(l,data,m,"Exit delayed • remain seated until safe",true);return;
            } else if (now>=m.deadline && grounded) {
                for (Entity rider:List.copyOf(v.getPassengers())) if (rider instanceof ServerPlayer p && !Medical.bleeding(p)) {
                    BlockPos safe=Recovery.safeSpot(l,v.blockPosition(),p,9,4);
                    if (safe!=null) {p.stopRiding();p.teleportTo(safe.getX()+.5,safe.getY(),safe.getZ()+.5);}
                    else m.reason="Exit obstructed • waiting";
                }
            }
        } else if (m.stage!=SUSPENDED) {
            int x=m.stage==APPROACH?m.pickupX:m.stage==RETURN?m.homeX:m.x;
            int z=m.stage==APPROACH?m.pickupZ:m.stage==RETURN?m.homeZ:m.z;
            double distance=Math.hypot(v.getX()-x,v.getZ()-z);
            m.reason=(int)distance+"m • "+x+" "+z;
            if (m.issued && now-m.progress>600 && distance>=18) {
                m.cancelled=true;
                m.reason="No route progress • landing";
                return;
            }
            if (m.stage==TRANSIT && !m.landingOnly && !m.team.isEmpty() && (m.ropeTick>0 || distance<15 && m.issued && !grounded)) {
                if (insertion(m,l,v,pilot,now)) return;
            }
            if (distance<18 && grounded) {
                if(!m.team.isEmpty() && !unloadTeam(m,l,v)) {m.reason="Waiting for safe dismount";return;}
                release(l,m);
                if (m.stage==APPROACH) stage(m,BOARD,now,1200,"Board now");
                else if (m.stage==TRANSIT) stage(m,UNLOAD,now,600,"Disembark");
                else {finish(l,data,m,"Parked",false);return;}
            } else if (!m.issued) {
                if (pressure>=4 && (grounded || !l.hasChunk(x>>4,z>>4))) {m.reason="Holding • server busy";return;}
                ticket(l,m,x,z);
                if (!l.hasChunksAt(new BlockPos(x-4,0,z-4),new BlockPos(x+4,0,z+4))) {
                    m.reason="Waiting for terrain";return;
                }
                BlockPos pad=pad(l,x,z);
                if (pad==null) {m.cancelled=true;m.reason="No clear landing zone";return;}
                if (!m.launched && grounded) {
                    FlightOrders.takeoff(pilot,v,40);m.launched=true;m.departTick=now;return;
                }
                if (m.launched && now-m.departTick<80) return;
                var air=(IHelicopterPilot)pilot;
                air.sewv$setHeliCommand(IHelicopterPilot.HELI_CMD_LANDING);
                air.sewv$setHeliLandPos(pad);
                DriveHelicopterGoal.setForcedLand(v,pad);
                m.issued=true;
            } else if (distance>32) {
                ticket(l,m,(int)(v.getX()+16*(x-v.getX())/distance),(int)(v.getZ()+16*(z-v.getZ())/distance));
            } else ticket(l,m,x,z);
        }
        var bar=bars.computeIfAbsent(m.id,k->new ServerBossEvent(Component.empty(),BossEvent.BossBarColor.GREEN,BossEvent.BossBarOverlay.PROGRESS));
        if (m.stage==TRANSIT) {
            double total=Math.hypot(m.originX-m.x,m.originZ-m.z);
            if (total>1) bar.setProgress((float)Math.clamp(1-Math.hypot(v.getX()-m.x,v.getZ()-m.z)/total,0,1));
        }
        bar.setName(Component.literal(m.stage+" • "+m.reason));
        for (var viewer:List.copyOf(bar.getPlayers()))
            if (viewer!=payer && viewer.getVehicle()!=v) bar.removePlayer(viewer);
        if (payer!=null) bar.addPlayer(payer);
        for (var e:v.getPassengers()) if (e instanceof ServerPlayer player) bar.addPlayer(player);
    }

    private boolean boardTeam(Mission m,Company c,VehicleEntity hull) {
        if(hull.getPassengers().size()!=1 || hull.getMaxPassengers()<=m.team.size()) return false;
        List<PmcUnitEntity> members=new ArrayList<>();
        for(UUID id:m.team) {
            Asset a=c.assets.get(id);
            if(a==null || a.vehicle!=null || !m.squad.equals(a.squad) || !(fleet.live(id) instanceof PmcUnitEntity unit)
                || unit.level()!=hull.level() || unit.isPassenger() || unit.isLeashed() || PmcDownedSupport.isDowned(unit)
                || !c.members.containsKey(unit.getOwnerUUID()) || unit.distanceToSqr(hull)>144) return false;
            members.add(unit);
        }
        for(var unit:members) {
            if(!unit.startRiding(hull) || hull.getSeatIndex(unit)<=0) {
                for(var u:members) if(u.getVehicle()==hull)u.stopRiding();
                return false;
            }
        }
        return true;
    }

    // Native AI owns rope physics, descent and hover. Never dismount an airborne unit here.
    private boolean insertion(Mission m,ServerLevel level,VehicleEntity hull,PmcUnitEntity pilot,long now) {
        if(m.ropeTick==0) {
            if(hull.getPassengers().stream().anyMatch(e-> e!=pilot && !m.team.contains(e.getUUID())) ||
                !RappelSupport.hasEligiblePassenger(hull)) return false;
            DriveHelicopterGoal.clearForcedLand(hull);
            var air=(IHelicopterPilot)pilot;
            air.sewv$setHeliLandPos(null);
            air.sewv$setHeliCommand(IHelicopterPilot.HELI_CMD_TAKEOFF);
            DriveHelicopterGoal.setForcedRappel(hull);
            m.ropeTick=now;
        }
        ticket(level,m,m.x,m.z);
        long aboard=hull.getPassengers().stream().filter(e->m.team.contains(e.getUUID())).count();
        m.reason="Rappel • "+m.squad+" • "+aboard+" aboard";
        if(DriveHelicopterGoal.isRappelRequested(hull) && now-m.ropeTick<800)return true;
        DriveHelicopterGoal.clearForcedRappel(hull);
        DriveHelicopterGoal.setRappelRequested(hull,false);
        if(aboard==0) {
            stage(m,RETURN,now,12000,"Returning to home pad");
            return true;
        }
        // Weapon seats and interrupted rope passes need a normal landing.
        m.landingOnly=true; m.issued=false;
        return false;
    }

    private boolean unloadTeam(Mission m,ServerLevel l,VehicleEntity hull) {
        for(var passenger:List.copyOf(hull.getPassengers())) if(m.team.contains(passenger.getUUID())) {
            BlockPos spot=Recovery.safeSpot(l,hull.blockPosition(),passenger,9,4);
            if(spot==null)return false;
            passenger.stopRiding();
            passenger.teleportTo(spot.getX()+.5,spot.getY(),spot.getZ()+.5);
        }
        return true;
    }

    private void ticket(ServerLevel l,Mission m,int x,int z) {
        ChunkPos pos=new ChunkPos(x>>4,z>>4);
        if (!pos.equals(wake.get(m.id))) releaseWake(l,m);
        l.getChunkSource().addRegionTicket(WAKE_TICKET,pos,2,m.id,true);
        wake.put(m.id,pos);
    }
    private void releaseAir(ServerLevel l,Mission m) {
        ChunkPos old=airspace.remove(m.id);
        if (old!=null) l.getChunkSource().removeRegionTicket(AIR_TICKET,old,2,m.id,true);
    }
    private void release(ServerLevel l,Mission m) {
        releaseAir(l,m);
        releaseWake(l,m);
    }
    private void releaseWake(ServerLevel l,Mission m) {
        ChunkPos old=wake.remove(m.id);
        if (old!=null) l.getChunkSource().removeRegionTicket(WAKE_TICKET,old,2,m.id,true);
    }

    static BlockPos pad(ServerLevel l,int x,int z) {
        for (int dx:new int[]{0,-8,8}) for (int dz:new int[]{0,-8,8}) {
            int a=x+dx,b=z+dz;
            if (!inside(l,a,b) || !l.hasChunksAt(new BlockPos(a-4,0,b-4),new BlockPos(a+4,0,b+4))) continue;
            int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,a,b);
            if (y<=l.getMinBuildHeight() || y+8>=l.getMaxBuildHeight()) continue;
            boolean free=true;
            for (int i=-4;i<=4 && free;i++) for(int j=-4;j<=4;j++) {
                BlockPos p=new BlockPos(a+i,y,b+j);
                if (!l.getWorldBorder().isWithinBounds(p) || !l.getBlockState(p.below()).isFaceSturdy(l,p.below(),Direction.UP)
                    || l.getHeight(Heightmap.Types.MOTION_BLOCKING,a+i,b+j)!=y || !l.getFluidState(p).isEmpty()) {free=false;break;}
            }
            if (free && l.getEntities((Entity)null,new net.minecraft.world.phys.AABB(a-5,y,b-5,a+5,y+6,b+5),
                entity->entity instanceof VehicleEntity || entity instanceof net.minecraft.world.entity.monster.Enemy ||
                    BallisticsHandler.isSporeMob(entity) || BallisticsHandler.isHostileRuSoldier(entity)).isEmpty())
                return new BlockPos(a,y,b);
        }
        return null;
    }

    private boolean hire(ServerLevel l,Mission m) {
        var pos=pad(l,m.pickupX+24,m.pickupZ);
        if (pos==null) pos=pad(l,m.pickupX-24,m.pickupZ);
        if (pos==null) return false;
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(contractor(m.emergency));
        if (type.isEmpty() || !(type.get().create(l) instanceof VehicleEntity v)) return false;
        var pilot=(PmcUnitEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("simpleenemymod:pmcunit")).create(l);
        if (pilot==null) return false;
        m.craft=v.getUUID();m.pilot=pilot.getUUID();
        pilot.setOwner(m.payer);
        pilot.setPersistenceRequired();
        m.launchY=pos.getY();
        m.lastX=pos.getX();
        m.lastZ=pos.getZ();
        for (Entity e:List.of(v,pilot)) {
            e.moveTo(pos.getX()+.5,pos.getY()+.2,pos.getZ()+.5);
            e.getPersistentData().putUUID("urbHire",m.id);
        }
        v.setEnergy(v.getMaxEnergy());
        if (!l.addFreshEntity(v) || !l.addFreshEntity(pilot) || !pilot.startRiding(v)) {
            pilot.discard();v.discard();return false;
        }
        pilot.setupRoleGoals();
        if (pilot.goalSelector.getAvailableGoals().stream().noneMatch(g->g.getGoal() instanceof DriveHelicopterGoal))
            com.neoalive.tacz_sewv.entity.ai.goal.VehicleAiGoals.addDriveGoals(pilot);
        return true;
    }

    private void finish(ServerLevel l,CommandData data,Mission m,String reason,boolean failed) {
        release(l,m);
        var bar=bars.remove(m.id);
        if (bar!=null) bar.removeAllPlayers();
        var c=data.state.companies.get(m.company);
        if (c!=null) {
            if (c.bank.finish(m.id,false)) c.bank.log(m.id,m.payer,"Released",0);
            c.outcome=reason;
        }
        if (failed) data.state.failures++;
        var payer=l.getServer().getPlayerList().getPlayer(m.payer);
        if (payer!=null) payer.sendSystemMessage(Component.literal("Flight • "+reason+(m.prepaid && !m.paid?" • No beacon spent":"")));
        data.state.missions.remove(m.id);
        if (m.contractor) {
            Entity v=fleet.live(m.craft);
            if (v==null || v.getPassengers().stream().noneMatch(Player.class::isInstance)) {
                for (Entity e:new Entity[]{fleet.live(m.pilot),v}) if (e!=null && hired(e)) e.discard();
            }
        }
        data.setDirty();
    }

    @SubscribeEvent public void stop(ServerStoppingEvent event) {
        for (var m:CommandData.get(event.getServer()).state.missions.values()) release(event.getServer().overworld(),m);
        bars.values().forEach(ServerBossEvent::removeAllPlayers); bars.clear();
    }

    static boolean hired(Entity e) {return e.getPersistentData().hasUUID("urbHire");}
    @SubscribeEvent public void cleanup(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        Entity e=event.getEntity();
        if (e.tickCount%40!=0 || !(e instanceof PmcUnitEntity || e instanceof VehicleEntity) ||
            !(e.level() instanceof ServerLevel l) || !hired(e)) return;
        var m=CommandData.get(l.getServer()).state.missions.get(e.getPersistentData().getUUID("urbHire"));
        if ((m==null || !(e.getUUID().equals(m.pilot)||e.getUUID().equals(m.craft))) &&
            e.getRootVehicle().getPassengers().stream().noneMatch(Player.class::isInstance)) e.discard();
    }

    @SubscribeEvent public void drops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (hired(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public void xp(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if (hired(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void interaction(PlayerInteractEvent.EntityInteract event) {
        Entity e=event.getTarget();
        if (!(e.level() instanceof ServerLevel l) || !hired(e)) return;
        var m=CommandData.get(l.getServer()).state.missions.get(e.getPersistentData().getUUID("urbHire"));
        if (m==null || m.stage!=BOARD || !m.passengers.contains(event.getEntity().getUUID()) ||
            !(e instanceof VehicleEntity) || !event.getEntity().getMainHandItem().isEmpty() || event.getEntity().isShiftKeyDown())
            event.setCanceled(true);
    }
}
