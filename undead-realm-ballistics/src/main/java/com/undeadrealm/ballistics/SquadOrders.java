package com.undeadrealm.ballistics;

import com.mojang.brigadier.suggestion.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** One source for the tablet directory, chat completions and usage errors. */
final class SquadOrders {
    record Order(String syntax, String role, String description) {
        String word() { return syntax.split(" ")[0]; }
    }
    static final Map<String,Order> ALL=new LinkedHashMap<>();
    private static void add(String syntax,String role,String description) {
        var o=new Order(syntax,role,description);
        ALL.put(o.word(),o);
    }
    static {
        add("orders","Anyone","Browse every order. Tab in chat suggests orders and arguments.");
        add("view <0-10>","Anyone","Flights, company, crew, fleet, bank, support, relay, satellite, goal, jobs, orders. Starts at 0.");
        add("roster <2|3>","Anyone","Clear selection and list soldiers (2) or vehicles (3).");
        add("close","Anyone","Stop tablet updates. Esc closes the screen.");
        add("create <name>","Anyone","Start a company. Use 2–24 letters, digits, underscores or hyphens.");
        add("join <company>","Invited","Accept a company invitation.");
        add("help","Company","Send your position to online officers and commanders.");
        add("leave","Company","Leave after operations end. The last commander must hand over first.");
        add("home","Commander","Stand on a clear, level 9 by 9 pad in the Overworld to mark home.");
        add("invite <player>","Commander","Invite an online player who has no company.");
        add("rank <member> <rank>","Commander","Choose recruit, member, officer or commander.");
        add("handover <member>","Commander","Promote this member to commander and step down to officer.");
        add("kick <member>","Commander","Remove this member and their registered assets.");
        add("disband <name>","Commander","Type the exact company name. No balance, holds or live operations.");
        add("select <id>","Member","Inspect a soldier or vehicle. Tab shows callsigns.");
        add("rename <id> <name>","Commander","Set a callsign of 1–20 letters, digits, underscores or hyphens.");
        add("squad <pmc> <name>","Commander","Give soldiers the same squad name to group them. Up to 20 characters.");
        add("crew <pmc> <hull> <role>","Commander","Assign pilot, driver or gunner. Use crew <pmc> clear to unassign.");
        add("move [pmc]","Officer","Regroup the selected soldier’s squad at your current position. Beyond 64m both ends need signal.");
        add("follow [pmc]","Officer","Alias for move. Regroup once at your position.");
        add("hold [pmc]","Officer","Order the selected squad to hold position.");
        add("kit [pmc]","Member","Hold an A.R.K. within 4m. Without an ID, aim at the soldier.");
        add("revive [pmc]","Member","Revive a downed soldier within 4m and in sight. Aim or supply an ID.");
        add("register","Member","Look directly at an owned vehicle within 7m.");
        add("release <hull>","Commander","Remove this vehicle from the fleet and clear its assignments.");
        add("board <hull>","Member","Empty hand, seated driver and a free seat within 8m. Shift and Use for commander storage.");
        add("emergency [x z]","Officer","UH-60 Black Hawk. 72 RC at lift. No signal needed. Defaults to home, bed or spawn.");
        add("beacon [x z]","Anyone","UH-60 Black Hawk. One beacon at lift. No company or signal required. Defaults to home, bed or spawn.");
        add("hire","Officer","AH-6 pickup here to home. 36 RC at lift. Requires home and signal.");
        add("hiredeploy <x> <z>","Officer","AH-6 from home. Stand within 32m of home with signal. 45 RC at lift.");
        add("extract <hull>","Officer","Your own pilot flies here and takes you home. Needs fuel and signal.");
        add("deploy <hull> <x> <z>","Officer","Board your aircraft near home. Requires a pilot, fuel, signal and a clear destination.");
        add("insert <hull> <squad> <x> <z>","Officer","Stage free soldiers within 12m of a piloted craft at home. Drop over 40m away by rope or landing, then return.");
        add("depart","Flight control","Leave the boarding area now.");
        add("extend","Flight control","Add 60 seconds to boarding once.");
        add("redirect <x> <z>","Flight control","Change destination in transit before ropes deploy.");
        add("return","Flight control","Turn back toward home during transit.");
        add("cancel","Flight control","Abort or land safely. Fares already spent at takeoff stay spent.");
        add("deposit <RC|all>","Member","Deposit mixed credits and bundles. Excess is returned as change.");
        add("bundles <count>","Member","Deposit 9 RC per bundle from your mixed wallet.");
        add("withdraw <RC>","Commander","Take 1–576 available RC. Holds and reserves stay protected.");
        add("reserve <RC>","Commander","Protect company funds from spending. Enter 0 to clear.");
        add("cap <RC>","Commander","Set the daily automatic resupply budget. Zero prevents purchases.");
        add("supply","Commander","Toggle automatic PMC ammo resupply. Uses FOB stock before the daily budget.");
        add("tower <name>","Anyone","Stand two clear blocks away from the tower site. Setup uses your wallet.");
        add("recon [x z]","Anyone","Read satellite contacts for your sector or another location.");
        add("job <1-4>","Anyone","Accept contract 1, 2 or 3. Use 4 to submit or update it.");
        add("donate <project>","Anyone","Contribute held materials to relay, satellite or goal.");
    }
    static CompletableFuture<Suggestions> suggest(ServerPlayer p,SuggestionsBuilder root) {
        String raw=root.getRemaining();
        int start=raw.lastIndexOf(' ')+1;
        var b=root.createOffset(root.getStart()+start);
        String prefix=b.getRemainingLowerCase();
        if(start==0) {
            ALL.forEach((word,o)->{
                if(word.startsWith(prefix)) b.suggest(word,Component.literal(o.syntax()+" • "+o.role()+" • "+o.description()));
            });
            return b.buildFuture();
        }
        String[] a=raw.trim().split(" +");
        Order o=ALL.get(a[0]);
        if(o==null)return b.buildFuture();
        int index=raw.substring(0,start).trim().split(" +").length;
        String[] parts=o.syntax().split(" ");
        if(index>=parts.length)return b.buildFuture();
        String slot=parts[index].replaceAll("[<>\\[\\]]","");
        var data=CommandData.get(p.server);
        var c=data.member(p.getUUID());
        java.util.function.BiConsumer<String,String> offer=(value,tip)->{
            if(value.toLowerCase(Locale.ROOT).startsWith(prefix)) b.suggest(value,Component.literal(tip));
        };
        var options=switch(slot) {
            case "rank" -> List.of("recruit","member","officer","commander");
            case "role" -> List.of("pilot","driver","gunner");
            case "project" -> List.of("relay","satellite","goal");
            case "2|3" -> List.of("2","3");
            case "1-4" -> List.of("1","2","3","4");
            case "0-10" -> List.of("0","1","2","3","4","5","6","7","8","9","10");
            case "RC|all" -> List.of("all");
            case "x" -> List.of(""+p.getBlockX());
            case "z" -> List.of(""+p.getBlockZ());
            default -> List.<String>of();
        };
        options.forEach(v->offer.accept(v,o.description()));
        if(slot.equals("company")) for(var t:data.state.companies.values())
            if(t.invites.contains(p.getUUID()))offer.accept(t.id.toString(),t.name);
        if(c!=null) {
            if(slot.equals("player") && c.manages(p.getUUID()))
                for(var player:p.server.getPlayerList().getPlayers())
                    if(data.member(player.getUUID())==null)offer.accept(player.getScoreboardName(),"Invite");
            if(slot.equals("member")) c.members.forEach((id,rank)->{
                if(!id.equals(p.getUUID()))offer.accept(id.toString(),data.state.names.get(id)+" • "+rank);
            });
            if(slot.equals("hull") && a[0].equals("crew")) offer.accept("clear","Remove assignment");
            if(Set.of("id","hull","pmc","squad").contains(slot)) c.assets.forEach((id,u)->{
                if(slot.equals("squad")) {
                    if(!u.hull && u.vehicle==null && !u.squad.isBlank()) offer.accept(u.squad,"Insertion team");
                } else if(slot.equals("id") || slot.equals("hull")==u.hull)
                    offer.accept(id.toString(),u.label()+" • "+u.x+" "+u.z);
            });
        }
        return b.buildFuture();
    }
}
