package com.undeadrealm.ballistics;

import com.neoalive.tacz_sewv.block.StockpileBlockEntity;
import com.neoalive.tacz_sewv.entity.ai.support.PmcDownedSupport;
import com.neoalive.tacz_sewv.fob.*;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import java.util.UUID;

/** Only procure finite TaCZ magazines that the installed PMC inventory can actually use. */
final class Logistics {
    private int lastTick=-1;
    @SubscribeEvent public void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof PmcUnitEntity unit) || !(unit.level() instanceof ServerLevel level) ||
            (level.getGameTime()+unit.getId())%200!=0 || !BallisticsConfig.LOGISTICS.get() ||
            !BallisticsConfig.COMPANIES.get() || unit.isPassenger() || Operations.hired(unit) ||
            PmcDownedSupport.isDowned(unit) || unit.getOwnerUUID()==null || level.getServer().getTickCount()==lastTick) return;
        var data=CommandData.get(level.getServer());
        var c=data.member(unit.getOwnerUUID());
        if (c==null || !c.supply || !c.assets.containsKey(unit.getUUID())) return;
        lastTick=level.getServer().getTickCount();
        var gunStack=unit.getMainHandItem();
        if (!(gunStack.getItem() instanceof IGun gun)) return;
        var index=TimelessAPI.getCommonGunIndex(gun.getGunId(gunStack));
        if (index.isEmpty() || index.get().getGunData()==null) return;
        var ammo=index.get().getGunData().getAmmoId();
        if (ammo==null) return;
        var fob=FobManager.get(level).getFobForOwner(unit.getOwnerUUID());
        boolean stock=fob!=null && fob.valid && fob.assignedLiving.contains(unit.getUUID()) && fob.stockpilePos!=null &&
            level.hasChunkAt(fob.stockpilePos) && level.getBlockEntity(fob.stockpilePos) instanceof StockpileBlockEntity;
        if (!(stock && FobResupplySupport.withinStockpile(fob,unit,level)) && !Fleet.signal(level,unit.blockPosition(),c)) return;
        var needs=FobResupplySupport.ammoNeeds(unit,1);
        if (!needs.any()) return;
        if (stock && level.getBlockEntity(fob.stockpilePos) instanceof StockpileBlockEntity pile &&
            FobResupplySupport.refillFromHandler(unit,pile.getItems())) {
            pile.setChanged();
            c.bank.log(UUID.randomUUID(),unit.getUUID(),"FOB stock "+ammo,0);
            data.setDirty();
            return;
        }
        var shared=CommunitySavedData.get(level.getServer().overworld());
        int chapter=BallisticsConfig.ENABLE_SERVER_CHAPTERS.get()?shared.getChapter():3;
        for (var channel:RadioTradesConfig.get().channels) {
            if (channel==null || channel.channel!=0 || channel.offers==null) continue;
            for (var offer:channel.offers) {
                if (offer==null || offer.chapter>chapter || offer.result==null || offer.cost==null ||
                    !ammo.toString().equals(offer.result.tacz_ammo) || offer.cost.count<1 || offer.cost.count>64 ||
                    !"undead_realm_ballistics:cash".equals(offer.cost.item)) continue;
                ItemStack stack=RadioTradesConfig.resolveResult(offer.result);
                if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("tacz:ammo") ||
                    needs.wanted(stack)<stack.getCount()) continue;
                int price=offer.discountable?SupplyRadioMerchant.applyDiscount(offer.cost.count,shared.isRadioDiscountActive(),
                    BallisticsConfig.ENABLE_ORBITAL_RELAY.get() && shared.isRelayUnlocked()):offer.cost.count;
                var inv=unit.getInventory();
                // Slots 0–5 are equipped gear in the installed FobResupplySupport.PmcStorageView.
                for (int slot=6;slot<inv.getSlots();slot++) {
                    if (!inv.insertItem(slot,stack.copy(),true).isEmpty()) continue;
                    UUID id=UUID.randomUUID();
                    if (!c.bank.hold(id,price,true)) return;
                    int count=stack.getCount();
                    int delivered=count-inv.insertItem(slot,stack.copy(),false).getCount();
                    c.bank.finish(id,delivered>0);
                    c.bank.log(id,unit.getUUID(),delivered+"x "+ammo,delivered>0?-price:0);
                    data.setDirty();
                    return;
                }
            }
        }
    }
}
