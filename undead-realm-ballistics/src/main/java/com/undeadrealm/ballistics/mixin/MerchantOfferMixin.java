package com.undeadrealm.ballistics.mixin;

import com.undeadrealm.ballistics.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks Zombie-Villager curing and Hero of the Village discounts on Survivor Cash /
 * Cash Stack villager trades (including pre-existing villagers) to prevent
 * Weaponsmith -> Supply Radio Ch.5 infinite-cash arbitrage loops.
 */
@Mixin(MerchantOffer.class)
public abstract class MerchantOfferMixin {
    @Shadow
    public abstract ItemStack getBaseCostA();

    @Shadow
    public abstract ItemStack getResult();

    @Inject(method = "addToSpecialPriceDiff", at = @At("HEAD"), cancellable = true)
    private void undeadRealm$blockCashDiscounts(int add, CallbackInfo ci) {
        if (add < 0) {
            Item cash = ModItems.CASH.get();
            Item bundle = ModItems.CASH_BUNDLE.get();
            ItemStack costA = this.getBaseCostA();
            ItemStack result = this.getResult();
            boolean involvesCash = (!costA.isEmpty() && (costA.is(cash) || costA.is(bundle)))
                    || (!result.isEmpty() && (result.is(cash) || result.is(bundle)));
            if (involvesCash) {
                ci.cancel();
            }
        }
    }
}
