package com.undeadrealm.ballistics;

import com.google.gson.Gson;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import static com.undeadrealm.ballistics.CommandData.*;
import static com.undeadrealm.ballistics.CommandData.Rank.*;

final class CommandCenter {
    private static final Gson JSON=new Gson();
    private final Fleet fleet;
    private final Recovery recovery;
    private final Operations ops;
    private final Map<UUID,View> open=new HashMap<>();
    private final Map<UUID,UUID> selections=new HashMap<>();
    private final Map<UUID,Integer> next=new HashMap<>();
    private static final class View {
        int page,sent;
        String last="",message="";
        UUID selected;
    }

    CommandCenter(Fleet fleet, Recovery recovery, Operations ops) {
        this.fleet=fleet; this.recovery=recovery; this.ops=ops;
    }

    @SubscribeEvent public void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("squad")
            .executes(ctx->act(ctx.getSource().getPlayerOrException(),"view 0"))
            .then(Commands.argument("order",StringArgumentType.greedyString())
                .suggests((ctx,b)->SquadOrders.suggest(ctx.getSource().getPlayerOrException(),b))
                .executes(ctx->act(ctx.getSource().getPlayerOrException(),StringArgumentType.getString(ctx,"order")))));
        event.getDispatcher().register(Commands.literal("urbstatus").requires(s->s.hasPermission(2)).executes(ctx->{
            var state=CommandData.get(ctx.getSource().getServer()).state;
            String report="Companies "+state.companies.size()+" | operations "+ops.active(state)+" / "+state.missions.size()+
                " | tickets "+ops.tickets()+" / centers "+ops.centers()+" | tracking "+recovery.count()+" / actions "+recovery.actions+
                " | holds "+state.companies.values().stream().mapToInt(c->c.bank.pending.size()).sum()+
                " | failures "+state.failures+" | tablets "+open.size();
            ctx.getSource().sendSuccess(()->Component.literal(report),false);
            return 1;
        }));
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) { open.remove(p.getUUID()); next.remove(p.getUUID()); selections.remove(p.getUUID()); }
    }
    @SubscribeEvent public void tick(ServerTickEvent.Post event) {
        var server=event.getServer();
        if (server.getTickCount()%20!=0 || open.isEmpty()) return;
        for (var p:server.getPlayerList().getPlayers()) {
            View v=open.get(p.getUUID());
            if (v!=null && (server.getAverageTickTimeNanos()<45000000 || server.getTickCount()%60==0)) send(p,v,false);
        }
    }

    static void check(boolean condition,String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
    static int number(String text) {
        try { return Integer.parseInt(text); } catch(NumberFormatException ex) { throw new IllegalArgumentException("Enter a whole number."); }
    }
    static UUID find(Collection<UUID> ids,String prefix) {
        var found=ids.stream().filter(id->id.toString().startsWith(prefix)).toList();
        check(prefix.length()>=4 && found.size()==1,"Enter a unique ID from the roster.");
        return found.getFirst();
    }
    static String shortId(UUID id) { return id==null?"—":id.toString().substring(0,6); }
    static Entity target(ServerPlayer p) {
        Vec3 start=p.getEyePosition(),end=start.add(p.getLookAngle().scale(7));
        return p.level().getEntities(p,new AABB(start,end).inflate(1),e->e.isAlive() && p.hasLineOfSight(e) &&
            (e.getBoundingBox().inflate(.25).clip(start,end).isPresent() || e.getBoundingBox().contains(start)))
            .stream().min(Comparator.comparingDouble(e->e.distanceToSqr(p))).orElse(null);
    }

    int act(ServerPlayer p,String raw) {
        UUID id=p.getUUID();
        if (raw.trim().equals("close")) { var last=open.remove(id); if(last!=null && last.selected!=null) selections.put(id,last.selected); return 1; }
        int tick=p.server.getTickCount();
        if (next.getOrDefault(id,0)>tick) {
            View pending=open.get(id);
            if(pending!=null && pending.sent!=tick) {
                pending.message="§6Too fast. Please try again.";
                send(p,pending,true);
            }
            return 0;
        }
        next.put(id,tick+3);
        var view=open.computeIfAbsent(id,k->{var v=new View();v.selected=selections.get(k);return v;});
        var data=CommandData.get(p.server);
        String[] a=raw.trim().split("\\s+");
        view.message="";
        try {
            check(BallisticsConfig.COMPANIES.get(),"Companies disabled");
            check(p.isAlive() && !p.isSpectator(),"Unavailable while spectating");
            if (a[0].equals("orders")) view.page=10;
            else if (a[0].equals("view")) view.page=Math.clamp(number(a[1]),0,10);
            else {
                var order=SquadOrders.ALL.get(a[0]);
                check(order!=null,"Unknown order. Try /squad orders");
                int count=order.syntax().split(" ").length;
                check(a.length==count || order.syntax().contains("[") && a.length==1 ||
                    a.length==3 && a[0].equals("crew") && a[2].equals("clear"),"Use /squad "+order.syntax());
                execute(p,data,view,a);
                data.setDirty();
                if (view.message.isEmpty() && !Set.of("roster","select").contains(a[0])) view.message="§aOrder accepted";
            }
        } catch (IllegalArgumentException | IndexOutOfBoundsException ex) {
            view.message="§6"+(ex instanceof IndexOutOfBoundsException?"Missing order arguments":ex.getMessage());
        }
        send(p,view,true);
        return 1;
    }

    private void execute(ServerPlayer p,CommandData data,View view,String[] a) {
        UUID id=p.getUUID();
        State state=data.state;
        Company c=data.member(id);
        String cmd=a[0];
        if (cmd.equals("roster")) {
            view.selected=null;
            selections.remove(id);
            view.page=Math.clamp(number(a[1]),2,3);
            return;
        }
        if (cmd.equals("tower")) {
            check(a.length==2,"Enter a one-word tower name.");
            check(CommTowerHandler.setupTower(p,a[1])>0,"Tower rejected • check name, funds, spacing and ground.");
            view.message="§a"+a[1]+" online • "+BallisticsConfig.TOWER_STARTER_FUEL_HOURS.get()+"h starter fuel";
            return;
        }
        if (cmd.equals("job")) {
            int choice=number(a[1]);
            check(choice>=1 && choice<=4,"Choose a listed job.");
            int result=SquadSystemsHandler.contract(p,choice);
            view.message=result==0?"§6Contract unavailable • check requirements":choice==4?"Updated • check progress below":"§aActive contract";
            view.page=9;
            return;
        }
        if (cmd.equals("donate")) {
            int donated=switch(a[1]) {
                case "relay" -> BioSatelliteHandler.donateRelay(p);
                case "satellite" -> BioSatelliteHandler.donateSatellite(p);
                case "goal" -> CommunityGoalHandler.donateHeldItem(p);
                default -> throw new IllegalArgumentException("Choose a project.");
            };
            view.message=donated>0?"§aContribution received":"§6Nothing donated • hold a requested item";
            return;
        }
        if (cmd.equals("create")) {
            c=data.create(id,a[1]);
            state.names.put(id,p.getScoreboardName());
            fleet.enroll(data,c);
            view.message="§aCompany created • "+c.name;
            return;
        }
        if (cmd.equals("join")) {
            Company invite=state.companies.get(find(state.companies.keySet(),a[1]));
            check(c==null && invite.invites.contains(id),"No valid invitation.");
            invite.members.put(id,MEMBER);
            state.names.put(id,p.getScoreboardName());
            for (Company other:state.companies.values()) other.invites.remove(id);
            fleet.enroll(data,invite);
            return;
        }
        if (cmd.equals("beacon")) { var request=Operations.request(p,data,c,a); view.page=0; view.message=request.reason; return; }
        if (cmd.equals("recon")) {
            view.message=BioSatelliteHandler.recon(p,a);
            return;
        }
        if (Set.of("cancel","depart","extend","redirect","return").contains(cmd) &&
            state.missions.values().stream().anyMatch(m->m.prepaid && id.equals(m.payer))) {
            ops.control(p,data,c,a); return;
        }
        check(c!=null,"Create or join a company first.");
        if (cmd.equals("leave")) {
            check(!data.busy(c),"Finish operations before leaving.");
            c.removeMember(id);
            return;
        }
        if (cmd.equals("help")) {
            for (var member:p.server.getPlayerList().getPlayers()) if (c.permits(member.getUUID(),OFFICER))
                member.sendSystemMessage(Component.literal(p.getScoreboardName()+" requests help at "+p.blockPosition().toShortString()));
            return;
        }
        check(c.permits(id,MEMBER),"Member rank required.");
        if (cmd.equals("deposit") || cmd.equals("bundles")) {
            int wallet=CommTowerHandler.countCash(p);
            boolean bundle=cmd.equals("bundles");
            int amount=a[1].equalsIgnoreCase("all") && !bundle?wallet:number(a[1]);
            check(wallet>0,"No credits carried. 1 bundle = 9 RC.");
            check(amount>0 && amount<=(bundle?11111:100000),"Enter a positive "+(bundle?"bundle":"credit")+" amount.");
            int rc=bundle?9*amount:amount;
            check(wallet>=rc,"Need "+rc+" RC • carrying "+wallet+" • short "+(rc-wallet)+" RC");
            check(CommTowerHandler.tryDeductCash(p,rc),"Wallet changed. Try again.");
            c.bank.balance+=rc;
            c.bank.log(UUID.randomUUID(),id,"Deposit",rc);
            view.message="§aDeposited "+rc+" RC • balance "+c.bank.balance;
            return;
        }
        if (cmd.equals("register")) { fleet.register(p,data,c,target(p)); return; }
        if (cmd.equals("board")) {
            Fleet.boardSelected(p,fleet.live(find(c.assets.keySet(),a[1])));
            view.message="§aPassenger seat secured";
            return;
        }
        if (cmd.equals("select")) {
            view.selected=find(c.assets.keySet(),a[1]);
            view.page=c.assets.get(view.selected).hull?3:2;
            return;
        }
        if (cmd.equals("revive") || cmd.equals("kit")) { Entity patient=a.length>1?fleet.live(find(c.assets.keySet(),a[1])):target(p);
            Medical.treat(p,c,patient,cmd.equals("kit"));
            fleet.refresh(data,patient);
            view.message="§a"+(cmd.equals("kit")?"A.R.K. equipped":"Revived")+" • "+patient.getName().getString();
            return; }
        check(c.permits(id,OFFICER),"Officer rank required.");
        switch (cmd) {
            case "insert","extract","deploy","hire","hiredeploy","emergency" -> { var request=Operations.request(p,data,c,a); view.page=0; view.message=request.reason; return; }
            case "cancel","depart","extend","redirect","return" -> { ops.control(p,data,c,a); return; }
            case "move","hold","follow" -> {
                var asset=c.assets.get(a.length>1?find(c.assets.keySet(),a[1]):view.selected);
                check(asset!=null && !asset.hull && !asset.squad.isEmpty(),"Select a named squad member.");
                view.message=orders(p,c,asset.squad,cmd);
                return;
            }
        }
        check(c.manages(id),"Commander rank required.");
        switch(cmd) {
            case "invite" -> {
                var other=p.server.getPlayerList().getPlayerByName(a[1]);
                check(other!=null && data.member(other.getUUID())==null,"Target unavailable.");
                check(c.invites.add(other.getUUID()),"Already invited.");
                other.sendSystemMessage(TacticalUi.runBtn("Join "+c.name,net.minecraft.ChatFormatting.GREEN,"/squad join "+c.id,"Accept invitation"));
            }
            case "rank","kick","handover" -> {
                UUID who=find(c.members.keySet(),a[1]);
                check(!who.equals(id) && !data.busy(c),"Select another member outside operations.");
                if (cmd.equals("kick")) c.removeMember(who);
                else if (cmd.equals("handover")) { c.members.put(who,COMMANDER); c.members.put(id,OFFICER); }
                else {
                    check(Set.of("recruit","member","officer","commander").contains(a[2].toLowerCase(Locale.ROOT)),"Choose recruit, member, officer or commander.");
                    c.members.put(who,Rank.valueOf(a[2].toUpperCase(Locale.ROOT)));
                }
            }
            case "disband" -> {
                check(c.name.equals(a[1]) && !data.busy(c) && c.bank.balance==0 && c.bank.pending.isEmpty(),
                    "Enter company name. Treasury and operations must be empty.");
                state.companies.remove(c.id);
            }
            case "rename" -> {
                UUID idToName=find(c.assets.keySet(),a[1]);
                check(a[2].matches("[A-Za-z0-9_-]{1,20}"),"Use 1–20 letters, numbers, _ or -.");
                c.assets.get(idToName).callsign=a[2];
                view.message="§aCallsign set • "+a[2];
            }
            case "home" -> {
                check(p.level()==p.server.overworld() && p.onGround() && !data.busy(c) &&
                    Operations.pad(p.serverLevel(),p.getBlockX(),p.getBlockZ())!=null,"Stand on a clear Overworld pad outside operations.");
                c.homeX=p.getBlockX(); c.homeZ=p.getBlockZ(); c.hasHome=true;
                view.message="§aHome pad marked • "+c.homeX+" "+c.homeZ;
                Markers.pad(p.serverLevel(),p.blockPosition());
                p.sendSystemMessage(Component.literal(view.message));
            }
            case "squad","crew","release" -> {
                check(!data.busy(c),"Assets reserved.");
                UUID unit=find(c.assets.keySet(),a[1]);
                Asset asset=c.assets.get(unit);
                if (cmd.equals("release")) { check(asset.hull,"Select a vehicle."); c.removeAsset(unit); return; }
                check(!asset.hull,"Select a PMC.");
                if (cmd.equals("squad")) {
                    check(a[2].matches("[A-Za-z0-9_-]{1,20}"),"Invalid squad name.");
                    asset.squad=a[2]; view.message="§aAssigned to "+asset.squad;
                } else if (a[2].equals("clear")) { asset.vehicle=null; asset.role=""; }
                else {
                    UUID hull=find(c.assets.keySet(),a[2]);
                    String role=a[3];
                    check(c.assets.get(hull).hull && Set.of("pilot","gunner","driver").contains(role),"Use pilot, driver or gunner.");
                    for (Asset other:c.assets.values()) check(other==asset || !hull.equals(other.vehicle) ||
                        (role.equals("gunner")!=other.role.equals("gunner")),"Seat assigned.");
                    asset.vehicle=hull; asset.role=role; view.message="§a"+asset.label()+" • "+role+" on "+c.assets.get(hull).label();
                }
            }
            case "reserve","cap" -> {
                int n=number(a[1]);
                check(n>=0 && c.bank.pending.isEmpty(),"Invalid amount or payments pending.");
                if (cmd.equals("reserve")) { check(n<=c.bank.balance,"Only "+c.bank.balance+" RC in bank • cannot protect "+n); c.bank.reserve=n; }
                else c.bank.cap=n;
            }
            case "withdraw" -> {
                int n=number(a[1]);
                check(n>0 && n<=576,"Enter 1–576 RC per withdrawal.");
                long free=c.bank.available();
                check(n<=free,"Only "+free+" RC available • short "+(n-free)+" • protected "+c.bank.reserve+" • held "+(c.bank.balance-free-c.bank.reserve));
                c.bank.balance-=n;
                view.message="§aWithdrew "+n+" RC • available "+c.bank.available();
                SupplyRadioMerchant.payoutCash(p,n);
                c.bank.log(UUID.randomUUID(),id,"Withdrawal",-n);
            }
            case "supply" -> c.supply=!c.supply;
            default -> throw new IllegalArgumentException("Unknown squad order.");
        }
    }

    private String orders(ServerPlayer p,Company c,String squad,String command) {
        int count=0;
        for (var entry:c.assets.entrySet()) {
            var a=entry.getValue();
            if (!a.squad.equals(squad) || a.vehicle!=null ||
                !(fleet.live(entry.getKey()) instanceof net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity u) ||
                u.level()!=p.level() || com.neoalive.tacz_sewv.entity.ai.support.PmcDownedSupport.isDowned(u) || u.isPassenger() || u.isNoAi() || !Objects.equals(a.owner,u.getOwnerUUID())) continue;
            if (u.distanceToSqr(p)>64*64 && (!Fleet.signal(p.serverLevel(),p.blockPosition(),c) || !Fleet.signal(p.serverLevel(),u.blockPosition(),c))) continue;
            var order=command.equals("hold")?net.nekoyuni.SimpleEnemyMod.entity.ai.orders.OrderType.HOLD_POSITION:
                net.nekoyuni.SimpleEnemyMod.entity.ai.orders.OrderType.MOVE_TO_POSITION;
            u.setMoveToTarget(p.position());
            u.setOrder(order); count++;
        }
        return count+" units reached • "+squad;
    }

    private void send(ServerPlayer p,View v,boolean opening) {
        var data=CommandData.get(p.server);
        var c=data.member(p.getUUID());
        var rows=new ArrayList<String[]>();
        boolean signal=Fleet.signal(p.serverLevel(),p.blockPosition(),c);
        String status=c==null?"Independent":c.name+" • "+c.bank.available()+" RC • "+(signal?"§aSignal":"§6No signal");
        var selected=c==null?null:c.assets.get(v.selected);
        String focus=selected!=null && v.page==(selected.hull?3:2)?selected.label():"";
        rows.add(new String[]{opening?"open":"update",String.valueOf(v.page),status,focus});
        if (!v.message.isBlank()) rows.add(new String[]{v.message,"","feedback"});
        if (v.page==10) SquadOrders.ALL.forEach((word,o)->rows.add(new String[]{o.syntax(),"@chat "+word,"order",o.role()+" • "+o.description()}));
        else if (!BallisticsConfig.COMPANIES.get()) rows.add(new String[]{"§6Command disabled",""});
        else TabletModel.fill(rows,p,v.page,c,data,fleet,v.selected);
        for(int i=1;i<rows.size();i++) {
            String[] row=rows.get(i);
            if(row.length!=2 || !(row[1].startsWith("squad ") || row[1].startsWith("!squad ")))continue;
            var order=SquadOrders.ALL.get(row[1].split(" ")[1]);
            if(order!=null && !Set.of("view","roster","select").contains(order.word()))
                rows.set(i,new String[]{row[0],row[1],"",order.description()});
        }
        String json=JSON.toJson(rows);
        int tick=p.server.getTickCount();
        if (!opening && json.equals(v.last) && tick-v.sent<100) return;
        if (json.length()>32000) json=JSON.toJson(List.of(rows.getFirst(),new String[]{"Roster too large • narrow selection",""}));
        PacketDistributor.sendToPlayer(p,new TabletPacket(json));
        v.last=json; v.sent=tick;
    }
}
