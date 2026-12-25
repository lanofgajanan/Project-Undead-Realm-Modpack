package com.undeadrealm.ballistics.mixin;

import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fixes vanilla MerchantMenu.playTradeSound() blindly casting non-Entity Merchants
 * (such as SupplyRadioMerchant) to Entity on Shift-Click trading.
 */
@Mixin(MerchantMenu.class)
public abstract class MerchantMenuMixin {
    @Shadow
    @Final
    private Merchant trader;

    @Inject(method = "playTradeSound", at = @At("HEAD"), cancellable = true)
    private void undeadRealm$safePlayTradeSound(CallbackInfo ci) {
        if (!(this.trader instanceof Entity)) {
            if (!this.trader.isClientSide()) {
                Player player = this.trader.getTradingPlayer();
                if (player != null) {
                    player.level().playSound(
                            null,
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            this.trader.getNotifyTradeSound(),
                            SoundSource.NEUTRAL,
                            0.7f,
                            1.0f
                    );
                }
            }
            ci.cancel();
        }
    }
}
