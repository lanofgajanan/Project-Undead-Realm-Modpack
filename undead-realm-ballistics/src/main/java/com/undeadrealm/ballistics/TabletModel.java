package com.undeadrealm.ballistics;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import static com.undeadrealm.ballistics.CommandData.*;
import static com.undeadrealm.ballistics.CommandCenter.shortId;

final class TabletModel {
    private static void line(List<String[]> rows,String label,String action) { rows.add(new String[]{label,action}); }
    private static void card(List<String[]> r,String title,String command,String summary,String detail) {
        r.add(new String[]{title,command,summary,detail});
    }
    static void fill(List<String[]> r,ServerPlayer p,int page,Company c,CommandData data,Fleet fleet,UUID selected) {
        UUID viewer=p.getUUID();
        var shared=CommunitySavedData.get(p.server.overworld());
        boolean admin=c!=null && c.manages(viewer);
        boolean officer=c!=null && c.permits(viewer,Rank.OFFICER);
        if (page>=6 && page<=8) { SupportPanels.fill(r,p,page); return; }
        if (page==9) { SquadSystemsHandler.contractRows(r,p); line(r,"Back to support","squad view 5"); return; }
        if (page==5) {
            line(r,Medical.status(p),"");
            line(r,"Tactical HQ  /  wallet & daily bonus","hq");
            line(r,"Supply drops  /  review all seven crates","supplydrop gui");
            line(r,"Daily contracts  /  choose job","squad view 9");
            line(r,"Place tower • name required • "+BallisticsConfig.TOWER_SETUP_CASH_COST.get()+" RC","!squad tower $");
            line(r,"Tower network  /  fuel & coverage","tower list");
            long now=System.currentTimeMillis();
            for (var t:shared.getTowers()) if (Fleet.ownsTower(c,t)) {
                boolean here=t.dimension.equals(p.level().dimension().location().toString());
                String range=here?(int)Math.hypot(p.getX()-t.x,p.getZ()-t.z)+"m":t.dimension;
                line(r,t.name+" • "+range+" • "+(t.isOnline(now)?t.remainingMs(now)/60000+" min fuel":"§6offline"),
                    t.isOnline(now)?"tower scan "+t.name:"");
            }
            line(r,"Bio-satellite  /  orbital sweep","squad view 7");
            line(r,"Relay  /  supply link","squad view 6");
            line(r,"Sector report • observed contacts","squad recon");
            line(r,"Sector report • X Z","squad recon $");
            line(r,"Resupply • daily allowance","resupply");
            line(r,"Weekly goal","squad view 8");
            if(c!=null)line(r,"Request squad help","squad help");
            line(r,"Ping this location","ping");
            return;
        }
        if (page==0) {
            for (var m:data.state.missions.values()) if (viewer.equals(m.payer) || c!=null && c.id.equals(m.company)) {
                card(r,m.reason,"",m.stage+" → "+m.x+" "+m.z,
                    (m.emergency?"UH-60 Black Hawk":m.contractor?"AH-6":"Company aircraft")+" • "+
                    (m.prepaid?"Beacon":m.price+" RC")+(m.paid?" spent":" pending"));
                if (officer || viewer.equals(m.payer)) {
                    if (m.stage==Mission.Stage.BOARD) {
                        line(r,"Depart now","!squad depart");
                        if (!m.extended) line(r,"Extend boarding 60s","squad extend");
                    }
                    if (m.stage==Mission.Stage.TRANSIT && m.ropeTick==0) {
                        line(r,"Redirect flight","!squad redirect $");
                        line(r,"Return to base","!squad return");
                    }
                    line(r,"Cancel flight","!squad cancel");
                }
                return;
            }
            long remaining=data.state.cooldowns.getOrDefault(viewer,0L)-p.server.overworld().getGameTime();
            if (p.level()!=p.server.overworld()) line(r,"Flights require the Overworld","");
            else if (!BallisticsConfig.FLIGHTS.get()) line(r,"Flights disabled","");
            else if (remaining>0) line(r,"Dispatch cooldown • "+((remaining+19)/20)+"s","");
            else {
                boolean beacon=Operations.beacon(p,-1)!=null;
                boolean peaceful=p.level().getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL;
                String stop=peaceful?"Change difficulty from Peaceful to fly.":"";
                String base=c!=null && c.hasHome?"Home "+c.homeX+" "+c.homeZ:"Bed or spawn";
                if (officer) {
                    String issue=peaceful?stop:c.bank.available()<72?"Short "+(72-c.bank.available())+" RC. Deposit in Bank.":"";
                    card(r,"Emergency pickup",issue.isEmpty()?"!squad emergency":"","UH-60  /  72 RC",
                        issue.isEmpty()?base+". No tower needed. 20s prep, then approach. Board within 60s.":issue);
                }
                if (beacon || c!=null) card(r,"Distress beacon",beacon && !peaceful?"!squad beacon":"","UH-60  /  prepaid",
                    peaceful?stop:beacon?base+". No tower needed. One beacon spent at lift. Board within 60s.":"Carry a distress beacon to unlock prepaid rescue.");
                if (officer) {
                    boolean signal=Fleet.signal(p.serverLevel(),p.blockPosition(),c);
                    if (!c.hasHome) line(r,"Mark a home pad","squad view 1");
                    if (!signal) line(r,"Get tower signal","squad view 5");
                    line(r,"Use fleet aircraft","squad roster 3");
                    for (int price:new int[]{36,45}) {
                        boolean pick=price==36;
                        String issue=peaceful?stop:!c.hasHome?"Mark a home pad in Company.":!signal?"Place or refuel a tower in Support.":
                            c.bank.available()<price?"Short "+(price-c.bank.available())+" RC. Deposit in Bank.":"";
                        card(r,pick?"Hire pickup":"Hire deployment",issue.isEmpty()?(pick?"!squad hire":"!squad hiredeploy $"):"",
                            "AH-6  /  "+price+" RC",issue.isEmpty()?(pick?"Pickup here after 20s prep. Board within 60s for "+base+".":"Board within 32m of home. Choose a clear destination."):issue);
                    }
                } else if(c!=null) line(r,"Request officer help","!squad help");
                if (c==null && !beacon) card(r,"Distress beacon","","UH-60  /  prepaid","Carry a beacon to request rescue without a company.");
            }
            if(c!=null && !c.outcome.equals("Standing by"))line(r,c.outcome,"");
        }
        if (c==null) {
            card(r,"Create company","squad create $","Become commander","Choose a unique name. Use 2–24 letters, digits, underscores or hyphens.");
            for (Company team:data.state.companies.values()) if (team.invites.contains(viewer))
                line(r,"Join "+team.name,"squad join "+team.id);
            line(r,"Open Tactical HQ","hq");
            return;
        }
        if (page==1) {
            if (admin) {
                card(r,"Mark home here","!squad home",c.hasHome?"Current pad "+c.homeX+" "+c.homeZ:"No home pad","Stand on a clear 9 by 9 pad. This sets the company flight base.");
                line(r,"Invite player","squad invite $");
            }
            for (var member:c.members.entrySet()) {
                var id=member.getKey();
                String name=data.state.names.getOrDefault(id,shortId(id));
                card(r,name,admin && !viewer.equals(id)?"@member "+id:"",member.getValue().toString(),viewer.equals(id)?"Your company rank.":admin?"Select a new rank or transfer command.":"Company member");
            }
            line(r,"Leave company","!squad leave");
            if (admin) line(r,"Disband • enter company name","!squad disband $");
        }
        if (page==2 || page==3) {
            boolean hull=page==3;
            Asset a=c.assets.get(selected);
            if (a!=null && a.hull==hull) {
                String id=selected.toString();
                line(r,"Back to "+(hull?"vehicles":"soldiers"),"squad roster "+page);
                card(r,a.label(),"",(int)a.health+" HP • "+a.x+" "+a.y+" "+a.z,
                    (fleet.live(selected)==null?"Last seen ":"Seen ")+Math.max(0,(System.currentTimeMillis()-a.seen)/1000)+"s ago • "+a.dimension+
                    (hull?" • Fuel "+a.fuel+" • Ammo "+a.ammo+" • "+a.seats+" free seats":" • "+a.medical+" • "+a.equipment+" • "+a.task));
                if(admin) line(r,"Change callsign","squad rename "+id+" $");
                if (!hull) {
                    var linked=c.assets.get(a.vehicle);
                    line(r,"Squad "+(a.squad.isEmpty()?"unassigned":a.squad)+(linked==null?"":" • "+a.role+" on "+linked.label()),"");
                    if (c.permits(viewer,Rank.MEMBER)) {
                        if ("DOWN".equals(a.medical)) line(r,"Revive this soldier • within 4m","squad revive "+id);
                        else if (!"A.R.K.".equals(a.medical)) line(r,"Equip held A.R.K. • within 4m","!squad kit "+id);
                    }
                    if(admin) {
                        line(r,"Name squad","squad squad "+id+" $");
                        var teams=new TreeSet<String>();
                        for(Asset u:c.assets.values()) if(!u.hull && !u.squad.isBlank() && !a.squad.equals(u.squad)) teams.add(u.squad);
                        for(String team:teams) line(r,"Join "+team,"squad squad "+id+" "+team);
                    }
                    if (officer && !a.squad.isEmpty()) {
                        line(r,"Regroup "+a.squad+" here","squad move "+id);
                        line(r,"Hold "+a.squad,"squad hold "+id);
                    }
                    if(admin) {
                        if (a.vehicle!=null) line(r,"Remove crew assignment","!squad crew "+id+" clear");
                        for (var entry:c.assets.entrySet()) if(entry.getValue().hull)
                            card(r,"Assign crew","@crew "+id+" "+entry.getKey(),entry.getValue().label()+" • "+shortId(entry.getKey()),
                                "Pilot and driver share seat zero. Assign one gunner per hull.");
                    }
                } else {
                    if (c.permits(viewer,Rank.MEMBER) && a.seats>0) line(r,"Board passenger seat • empty hand within 8m","squad board "+id);
                    if (officer && !data.busy(c)) {
                        line(r,"Extract me → home","!squad extract "+id);
                        line(r,"Deploy passengers → X Z","!squad deploy "+id+" $");
                        var squads=new TreeSet<String>();
                        for(Asset u:c.assets.values()) if(!u.hull && u.vehicle==null && !u.squad.isEmpty()) squads.add(u.squad);
                        for(String team:squads) line(r,"Insert "+team+" → X Z • rappel & return","!squad insert "+id+" "+team+" $");
                    }
                    if(admin) line(r,"Release vehicle registration","!squad release "+id);
                }

                return;
            }
            if(hull) {
                if(c.permits(viewer,Rank.MEMBER))line(r,"Register vehicle","squad register");
                line(r,c.hasHome?"Parking • "+c.homeX+" "+c.homeZ:"§6No home pad • set in Company","");
            } else line(r,"Choose a soldier","");
            int n=0;
            for(var entry:c.assets.entrySet()) {
                var u=entry.getValue();
                if(u.hull!=hull) continue;
                UUID id=entry.getKey();
                line(r,(fleet.live(id)==null?"§6? ":"§a")+u.label()+" • "+(int)u.health+" HP • "+
                    (hull?u.seats+" seats free":u.medical+" "+u.squad)+" · "+shortId(id),"squad select "+id);
                n++;
            }
            if(n==0) card(r,hull?"No vehicles":"No soldiers","","",hull?"Aim at an owned vehicle and register it.":"Recruit a PMC with credit bundles. Company soldiers appear here.");
        }
        if (page==4) {
            var bank=c.bank;
            line(r,bank.balance+" RC • reserve "+bank.reserve+" • daily auto "+bank.spent+" / "+bank.cap,"");
            line(r,"Wallet • "+CommTowerHandler.countCash(p)+" RC including bundles","");
            if(!c.permits(viewer,Rank.MEMBER))return;
            line(r,"Deposit all • "+CommTowerHandler.countCash(p)+" RC","!squad deposit all");
            line(r,"Deposit credits","!squad deposit $");
            line(r,"Deposit bundles • each worth 9 RC","!squad bundles $");
            if (admin) {
                line(r,"Withdraw RC","!squad withdraw $");
                line(r,"Protect reserve • RC","!squad reserve $");
                line(r,"Set daily auto cap • RC","!squad cap $");
                line(r,"Automatic supplies • "+(c.supply?"ON":"OFF"),"!squad supply");
                for (String item:bank.history.reversed()) {
                    String[] log=item.split(" ",3);
                    if (log.length==3 && log[0].length()>=16 && log[1].length()>=6)
                        line(r,log[0].substring(5,16).replace('T',' ')+" UTC • "+log[1].substring(0,6)+" • "+log[2].replaceFirst(" [a-f0-9-]{36}$",""),"");
                }
            }
        }
    }
}
