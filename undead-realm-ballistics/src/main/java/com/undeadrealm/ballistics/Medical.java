package com.undeadrealm.ballistics;

import com.neoalive.tacz_sewv.entity.ai.support.PmcDownedSupport;
import com.neoalive.tacz_sewv.bridge.IPmcDowned;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.tick.*;
import team.creative.playerrevive.server.PlayerReviveServer;
import top.theillusivec4.curios.api.CuriosApi;
import java.util.*;
import static com.undeadrealm.ballistics.CommandCenter.check;

final class Medical {
    static boolean bleeding(ServerPlayer p) {return PlayerReviveServer.isBleeding(p);}
    static String status(ServerPlayer p) {
        if (!BallisticsConfig.MEDICAL.get()) return "Medical support disabled";
        var tag=p.getPersistentData();
        long now=p.level().getGameTime();
        if (tag.hasUUID("urbCharge")) return "A.R.K. • revive in "+Math.max(0,(tag.getLong("urbAuto")-now+19)/20)+"s";
        return CuriosApi.getCuriosInventory(p).flatMap(i->i.findFirstCurio(ModItems.ARK.get())).isPresent()?
            "§aA.R.K. armed • automatic revive in 10s":"A.R.K. • equip in Curios charm slot";
    }

    static void treat(ServerPlayer player,CommandData.Company c,Entity entity,boolean kit) {
        check(BallisticsConfig.MEDICAL.get() && entity instanceof PmcUnitEntity && player.distanceToSqr(entity)<=16 && player.hasLineOfSight(entity) &&
            c.assets.containsKey(entity.getUUID()),"Move within 4m of a visible company PMC.");
        var unit=(PmcUnitEntity)entity;
        var tag=unit.getPersistentData();
        if (kit) {
            check(!PmcDownedSupport.isDowned(unit) && !tag.getBoolean("urbKit") && player.getMainHandItem().is(ModItems.ARK.get()),"Hold one kit and target a standing PMC without a kit.");
            player.getMainHandItem().shrink(1);
            tag.putBoolean("urbKit",true);
        } else {
            check(PmcDownedSupport.isDowned(unit),"PMC is standing.");
            PmcDownedSupport.revive(unit);
            tag.remove("urbAuto");
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void pmc(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof PmcUnitEntity u) || u.level().isClientSide || !BallisticsConfig.MEDICAL.get()) return;
        var tag=u.getPersistentData();
        if (!tag.getBoolean("urbKit")) return;
        if (!PmcDownedSupport.isDowned(u)) { tag.remove("urbAuto"); return; }
        long tick=u.level().getGameTime();
        if (!tag.contains("urbAuto")) tag.putLong("urbAuto",tick+200);
        if (tick<tag.getLong("urbAuto") || ((IPmcDowned)u).sewv$downedDeadline()<=tick || !u.isAlive()) return;
        PmcDownedSupport.revive(u);
        if (!PmcDownedSupport.isDowned(u)) {
            tag.remove("urbKit");
            recover(u);
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void player(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !BallisticsConfig.MEDICAL.get()) return;
        var tag=p.getPersistentData();
        if (!PlayerReviveServer.isBleeding(p)) {
            if (tag.contains("urbAuto")) { tag.remove("urbAuto"); tag.remove("urbCharge"); }
            return;
        }
        long tick=p.level().getGameTime();
        if (!tag.contains("urbAuto")) {
            tag.putLong("urbAuto",tick+200);
            CuriosApi.getCuriosInventory(p).flatMap(i->i.findFirstCurio(ModItems.ARK.get())).ifPresent(slot->{
                UUID id=UUID.randomUUID();
                tag.putUUID("urbCharge",id);
                CustomData.update(DataComponents.CUSTOM_DATA,slot.stack(),t->t.putUUID("urbCharge",id));
            });
        }
        if (!tag.hasUUID("urbCharge")) return;
        long left=tag.getLong("urbAuto")-tick;
        if (left>0) {
            if (left%20==0) p.displayClientMessage(Component.literal("A.R.K. armed • "+left/20+"s"),true);
            return;
        }
        var kit=CuriosApi.getCuriosInventory(p).flatMap(i->i.findFirstCurio(stack->{
            if (!stack.is(ModItems.ARK.get())) return false;
            var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            return data.hasUUID("urbCharge") && tag.getUUID("urbCharge").equals(data.getUUID("urbCharge"));
        }));
        tag.remove("urbCharge");
        if (kit.isEmpty() || !p.isAlive() || PlayerReviveServer.timeLeft(p)<=0) return;
        PlayerReviveServer.revive(p);
        if (!PlayerReviveServer.isBleeding(p)) {
            kit.get().stack().shrink(1);
            recover(p);
        }
    }

    private static void recover(LivingEntity unit) {
        var tag=unit.getPersistentData();
        tag.remove("urbAuto");
        unit.setHealth(Math.min(unit.getMaxHealth(),Math.max(1,unit.getMaxHealth()*.35f)));
        unit.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,100));
        unit.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,300));
    }
}
