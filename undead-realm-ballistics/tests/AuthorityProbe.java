package com.undeadrealm.ballistics;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import static com.undeadrealm.ballistics.CommandData.Rank.*;

@EventBusSubscriber(modid="undead_realm_ballistics")
public class AuthorityProbe {
    static void expect(boolean pass,String name) {if(!pass)throw new AssertionError(name);}
    @SubscribeEvent public static void test(ServerStartedEvent event) {
        if(!Boolean.getBoolean("urb.disposable"))return;
        var server=event.getServer();
        var l=server.overworld();
        var data=CommandData.get(server);
        var a=BoardingProbe.player(l,"Lead");
        var b=BoardingProbe.player(l,"Officer");
        var c=data.create(a.getUUID(),"Policy"+UUID.randomUUID().toString().substring(0,7));
        var shared=CommunitySavedData.get(l);
        var m=new Mission();
        var fleet=new Fleet();
        var ops=new Operations(fleet);
        try {
            for (String id:new String[]{"ark","distress_beacon"}) expect(server.getRecipeManager().byKey(
                ResourceLocation.parse("undead_realm_ballistics:"+id)).isPresent(),id+" recipe");
            System.out.println("POLICY passed recipes");
            try {c.removeMember(a.getUUID());throw new AssertionError("last commander left");}catch(IllegalArgumentException expected){}
            c.members.put(b.getUUID(),OFFICER);
            var dispatcher=server.getCommands().getDispatcher();
            java.util.function.Function<String,java.util.Set<String>> complete=raw->dispatcher.getCompletionSuggestions(
                dispatcher.parse(raw,a.createCommandSourceStack())).join().getList().stream()
                .map(com.mojang.brigadier.suggestion.Suggestion::getText).collect(java.util.stream.Collectors.toSet());
            expect(complete.apply("squad ").equals(SquadOrders.ALL.keySet()),"order completions");
            expect(complete.apply("squad eme").equals(java.util.Set.of("emergency")),"order prefix");
            expect(complete.apply("squad rank ").equals(java.util.Set.of(b.getUUID().toString())),"company member");
            expect(complete.apply("squad rank "+b.getUUID()+" o").equals(java.util.Set.of("officer")),"rank choice");
            expect(complete.apply("squad deposit a").contains("all"),"deposit all");
            expect(complete.apply("squad crew 1234 ").contains("clear"),"unassign");
            expect(complete.apply("squad crew 1234 5678 ").size()==3,"crew role");
            expect(complete.apply("squad insert 1234 Raven ").contains(""+a.getBlockX()),"X coordinate");
            System.out.println("POLICY passed "+SquadOrders.ALL.size()+" orders, prefix, member, rank, deposit, crew and coordinate completion");
            var bank=c.bank;
            bank.balance=9;
            // A fresh command view for each action isolates policy checks from the three-tick input throttle.
            java.util.function.BiConsumer<net.minecraft.server.level.ServerPlayer,String> cmd=(p,s)->
                new CommandCenter(fleet,new Recovery(),ops).act(p,s);
            cmd.accept(b,"withdraw 9");
            expect(bank.balance==9,"officer withdrawal");
            cmd.accept(a,"disband "+c.name);
            expect(data.member(a.getUUID())==c,"funded disband");
            cmd.accept(a,"handover "+b.getUUID());
            expect(c.manages(b.getUUID()) && !c.manages(a.getUUID()),"handover");
            m.company=c.id;m.payer=a.getUUID();m.stage=Mission.Stage.TRANSIT;m.emergency=true;
            data.state.missions.put(m.id,m);
            cmd.accept(b,"redirect 177 9");
            expect(m.x==177 && m.z==9,"second commander redirect");
            cmd.accept(b,"kick "+a.getUUID());
            expect(c.members.containsKey(a.getUUID()),"in-flight kick");
            bank.balance=0;
            cmd.accept(b,"disband "+c.name);
            expect(data.member(b.getUUID())==c,"active disband");
            data.state.missions.remove(m.id);
            bank.pending.put(m.id,new Treasury.Hold(1,false));
            cmd.accept(b,"disband "+c.name);
            expect(data.member(b.getUUID())==c,"pending payment disband");
            bank.pending.remove(m.id);
            cmd.accept(b,"disband "+c.name);
            expect(data.member(b.getUUID())==null,"empty disband");
            System.out.println("POLICY passed officer, handover, redirect and disband");
            var record=shared.getOrCreateRecord(a.getUUID().toString(),a.getScoreboardName());
            SquadSystemsHandler.contract(a,0);
            record.activeContractType="DELIVER";record.activeContractTarget=1;record.activeContractAwarded=false;
            a.getInventory().add(new ItemStack(Items.COPPER_INGOT,16));
            SquadSystemsHandler.contract(a,4);
            expect(!record.activeContractAwarded,"radio delivery loop");
            a.getInventory().add(new ItemStack(Items.RAW_COPPER,16));
            SquadSystemsHandler.contract(a,4);
            expect(record.activeContractAwarded && record.contractsDoneToday==1 && a.getInventory().countItem(Items.RAW_COPPER)==0,"raw copper");
            int rc=CommTowerHandler.countCash(a);
            SquadSystemsHandler.contract(a,4);
            expect(CommTowerHandler.countCash(a)==rc && rc>=6 && record.contractsDoneToday==1,"duplicate submit");
            System.out.println("POLICY passed delivery reward "+rc+" and duplicate submit");
            a.getInventory().clearContent();
            BioSatelliteHandler.giveMatchingAmmoMag(a,ItemStack.EMPTY);
            var ammo=a.getInventory().items.stream().filter(stack->!stack.isEmpty()).toList();
            System.out.println("POLICY ammo slots="+ammo.size()+" count="+ammo.getFirst().getCount()+" max="+ammo.getFirst().getMaxStackSize());
            expect(ammo.size()==1 && ammo.getFirst().getCount()==16,"stacked ammo");
            a.getInventory().clearContent();
            var cash=ModItems.CASH.get();var bundle=ModItems.CASH_BUNDLE.get();
            var ctor=SupplyRadioMerchant.class.getDeclaredConstructors()[0];ctor.setAccessible(true);
            var merchant=(SupplyRadioMerchant)ctor.newInstance(a,5,3,true,true);
            var offers=merchant.getOffers();
            int single=0;
            for(var o:offers) {
                var id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(o.getBaseCostA().getItem());
                if(id.getNamespace().equals("spore")){
                    expect(o.getCostA().getCount()==1 && !id.getPath().equals("tumor"),"single sales "+id);
                    single++;
                }
            }
            expect(single==24,"24 sales "+single);
            var menu=new net.minecraft.world.inventory.MerchantMenu(7,a.getInventory(),merchant);
            a.getInventory().add(new ItemStack(cash,54));
            menu.tryMoveItems(single);
            var pay=menu.getSlot(0).getItem();
            expect(pay.is(bundle) && pay.getCount()*9+CommTowerHandler.countCash(a)==54,"auto bundle");
            a.getInventory().clearContent();menu.getSlot(0).set(ItemStack.EMPTY);
            a.getInventory().add(new ItemStack(bundle,2));
            offers.add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(cash,10),new ItemStack(Items.DIRT),5,0,0));
            menu.tryMoveItems(offers.size()-1);
            pay=menu.getSlot(0).getItem();
            expect(pay.is(cash) && pay.getCount()+CommTowerHandler.countCash(a)==18,"auto singles");
            System.out.println("POLICY passed stacked ammo, 24 single sales and both radio conversions");
        }catch(Throwable failure){System.out.println("POLICY failed "+failure);failure.printStackTrace();}
        finally{data.state.companies.remove(c.id);data.state.missions.remove(m.id);data.setDirty();}
    }
}
