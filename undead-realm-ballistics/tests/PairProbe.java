package com.undeadrealm.ballistics;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static com.undeadrealm.ballistics.CommandData.Rank.*;
import static com.undeadrealm.ballistics.AuthorityProbe.expect;

/** Two distinct command sources, one server tick. Disposable flat worlds only. */
@EventBusSubscriber(modid="undead_realm_ballistics")
public final class PairProbe {
    static ServerPlayer lead,second;
    static CommandData data;
    static CommandData.Company c;
    static Mission flight;
    static Fleet fleet=new Fleet();
    static Operations ops=new Operations(fleet);
    static final boolean rescue=Boolean.getBoolean("urb.rescue");
    static final int fare=rescue?72:36, balance=576-fare;
    static int ticks;
    static boolean redirected;
    static Map<UUID,ServerPlayer> lookup;
    static void cmd(ServerPlayer p,String order) {new CommandCenter(fleet,new Recovery(),ops).act(p,order);}
    static String model(ServerPlayer p,int page) {
        List<String[]> rows=new ArrayList<>();
        TabletModel.fill(rows,p,page,c,data,fleet,null);
        return Arrays.deepToString(rows.toArray());
    }
    static void fail(Throwable t){ flight=null; System.out.println("PAIR failed "+t); t.printStackTrace(); }
    @SuppressWarnings("unchecked")
    @SubscribeEvent public static void start(ServerStartedEvent event) {
        if(!Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.pair"))return;
        try {
            var server=event.getServer();
            var level=server.overworld();
            var list=server.getPlayerList();
            data=CommandData.get(server);
            lead=BoardingProbe.player(level,"Falcon");
            second=BoardingProbe.player(level,"Osprey");
            var rival=BoardingProbe.player(level,"Visitor");
            for(int i=-2;i<=3;i++)level.getChunk(i,0);
            lead.moveTo(8.5,-60,8.5);
            second.moveTo(9.5,-60,8.5);
            var f=PlayerList.class.getDeclaredField("playersByUUID");f.setAccessible(true);
            lookup=(Map<UUID,ServerPlayer>)f.get(list);
            lookup.put(lead.getUUID(),lead);lookup.put(second.getUUID(),second);
            cmd(lead,"create PairOps");
            c=data.member(lead.getUUID());
            var peers=PlayerList.class.getDeclaredField("players");peers.setAccessible(true);
            var users=(List<ServerPlayer>)peers.get(list);
            users.add(second);
            try {cmd(lead,"invite Osprey");cmd(lead,"invite Osprey");}
            finally {users.remove(second);}
            expect(c.invites.size()==1,"invite");
            cmd(rival,"join "+c.id);
            cmd(second,"join "+c.id);cmd(second,"join "+c.id);
            expect(c.members.size()==2 && c.members.get(second.getUUID())==MEMBER && c.invites.isEmpty(),"membership");
            expect(model(lead,1).contains("Osprey") && model(second,1).contains("Falcon"),"tablets");
            System.out.println("PAIR 09.01 invite, duplicate, outsider, join and both models");
            lead.getInventory().add(new ItemStack(ModItems.CASH_BUNDLE.get(),64));
            cmd(lead,"deposit 580");expect(c.bank.balance==0 && CommTowerHandler.countCash(lead)==576,"short deposit");
            cmd(lead,"bundles 2");expect(c.bank.balance==18,"bundle deposit");
            cmd(lead,"deposit all");cmd(lead,"reserve 54");cmd(lead,"withdraw 550");
            expect(c.bank.available()==522 && c.bank.balance==576,"reserve and shortage");
            cmd(second,"withdraw 1");
            cmd(lead,"rank "+second.getUUID()+" officer");cmd(second,"withdraw 1");
            expect(c.members.get(second.getUUID())==OFFICER && c.bank.balance==576,"rank controls");
            System.out.println("PAIR 09.02 officer and member spending denied, bank tests passed");
            cmd(lead,"rank "+second.getUUID()+" commander");
            expect(c.manages(second.getUUID()),"promotion");
            cmd(lead,"rank "+second.getUUID()+" member");
            expect(!c.manages(second.getUUID()),"revocation");
            cmd(lead,"rank "+second.getUUID()+" commander");
            System.out.println("PAIR 09.03 role changes");
            level.addNewPlayer(lead);
            c.hasHome=true;c.homeX=88;c.homeZ=8;
            lead.moveTo(46.5,-60,8.5);
            lead.getInventory().add(new ItemStack(ModItems.CASH_BUNDLE.get(),12));
            cmd(lead,"tower Probe");
            var marker=lead.blockPosition().relative(lead.getDirection(),2);
            expect(level.getBlockState(marker).is(ModBlocks.TOWER.get()) && CommTowerHandler.countCash(lead)==0,"tower");
            lead.moveTo(8.5,-60,8.5);
            expect(InfectionSites.nearest(level,lead.blockPosition())==null,"early survey");
            var infected=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("spore:infested_stone"));
            level.setBlockAndUpdate(new net.minecraft.core.BlockPos(5,-61,1),infected.defaultBlockState());
            expect(data.state.missions.isEmpty(),"fresh fixture");
            String order=rescue?"emergency":"hire";
            cmd(lead,order);cmd(second,order);
            expect(data.state.missions.size()==1 && c.bank.pending.isEmpty(),"double queue");
            flight=data.state.missions.values().iterator().next();
            expect(flight.price==fare && flight.payer.equals(lead.getUUID()),"winner");
            cmd(lead,"kick "+second.getUUID());
            expect(c.manages(second.getUUID()),"kick guard");
            expect(model(lead,0).equals(model(second,0)),"shared queue");
        }catch(Throwable t){fail(t);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if(flight==null)return;
        try {
            var level=event.getServer().overworld();
            if(++ticks%100==0)System.out.println("PAIR "+ticks+" "+flight.stage+" "+flight.reason+" balance "+c.bank.balance);
            expect(ticks<2600,"flight timeout");
            if(ticks<390)expect(flight.stage==Mission.Stage.QUEUED && c.bank.pending.isEmpty(),"dispatch delay");
            if(!data.busy(c)){
                if(rescue)expect("Arrived".equals(c.outcome) && !lead.isPassenger() && Math.hypot(lead.getX()-120,lead.getZ()-8)<24,"arrival "+c.outcome+" "+lead.position());
                expect(redirected && c.bank.balance==balance && c.bank.pending.isEmpty() && c.bank.closed.size()==1,"final settlement "+c.outcome);
                if(rescue) {
                    expect(level.getEntity(flight.craft)==null && level.getEntity(flight.pilot)==null,"contractor cleanup");
                    System.out.println("PAIR passed UH-60 arrival "+lead.position()+", released fare, cleared pilot and hull");
                    // The separate survey fixture is at the departure point.
                    lead.teleportTo(8.5,-60,8.5);
                }
                var site=InfectionSites.nearest(level,lead.blockPosition());
                expect(site!=null,"no site after infection");
                var rec=CommunitySavedData.get(level).getOrCreateRecord(lead.getUUID().toString(),lead.getScoreboardName());
                SquadSystemsHandler.contract(lead,0);
                rec.activeContractType="SURVEY";rec.activeContractTarget=1;rec.activeContractAwarded=false;
                rec.contractX=site.getX();rec.contractY=site.getY();rec.contractZ=site.getZ();
                SquadSystemsHandler.contract(lead,4);
                expect(rec.activeContractAwarded && rec.contractsDoneToday==1,"survey payment");
                level.setBlockAndUpdate(site,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                expect(!InfectionSites.valid(level,site),"stale infection");
                expect(CommTowerHandler.removeTower(lead,"Probe")==1,"remove tower");
                expect(!level.getBlockState(new net.minecraft.core.BlockPos(46,-60,8).relative(lead.getDirection(),2)).is(ModBlocks.TOWER.get()),"marker");
                System.out.println("PAIR site verified infection and tower lifecycle");
                cmd(lead,"handover "+second.getUUID());cmd(second,"leave");
                expect(c.members.get(lead.getUUID())==OFFICER && c.manages(second.getUUID()),"last commander");
                cmd(second,"withdraw 1");expect(c.bank.balance==balance-1,"bank after transfer");
                System.out.println("PAIR passed 09.05 handover, sole commander, bank retained");
                flight=null;return;
            }
            if (flight.paid) expect(c.bank.balance==balance && c.bank.pending.isEmpty() && c.bank.history.stream().filter(s->s.contains("Flight")).count()==1,"single payment");
            var hull=flight.craft==null?null:level.getEntity(flight.craft);
            if(hull!=null && ticks%100==0) System.out.println("PAIR hull "+hull.position()+" age "+hull.tickCount+" loaded "+level.isPositionEntityTicking(hull.blockPosition()));
            if(hull!=null)expect(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(hull.getType()).toString()
                .equals(rescue?"ashvehicle:uh_60":"superbwarfare:ah_6"),"contractor hull");
            if(flight.stage==Mission.Stage.BOARD && !lead.isPassenger()) {
                Fleet.boardSelected(lead,hull);
                cmd(lead,"depart");
            }else if(flight.stage==Mission.Stage.TRANSIT && !redirected){
                cmd(second,"redirect 120 8");
                expect(flight.x==120 && flight.z==8 && model(lead,0).contains("→ 120 8") && model(second,0).contains("→ 120 8"),"shared redirect");
                redirected=true;
                System.out.println("PAIR 09.04 raced, paid "+fare+" once on "+hull.getType()+", boarded and redirected");
                if(!rescue)cmd(lead,"cancel");
            }else if(redirected && flight.stage==Mission.Stage.UNLOAD)lead.stopRiding();
        }catch(Throwable t){fail(t);}
    }
}
