package com.undeadrealm.ballistics.mixin;

import com.undeadrealm.ballistics.BallisticsConfig;
import com.undeadrealm.ballistics.CrewSafety;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.function.Function;

@Pseudo
@Mixin(targets="com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity", remap=false)
public abstract class CrewSeatMixin {
    @Shadow public abstract int getMaxPassengers();
    @Shadow public abstract int getSeatIndex(Entity passenger);
    @Shadow public abstract Function<Entity,Integer> getEntityIndexOverride();

    @Inject(method="openCustomInventoryScreen",at=@At("HEAD"),cancellable=true)
    private void urb$contract(Player player, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (((Entity)(Object)this).getPersistentData().hasUUID("urbHire")) ci.cancel();
    }

    // Downstream of native interact locks, tools, team and wreck checks. Never force-mount.
    @Inject(method="interact", cancellable=true, at=@At(value="INVOKE", ordinal=0,
        target="Lcom/atsuishio/superbwarfare/entity/vehicle/base/VehicleEntity;getFirstPassenger()Lnet/minecraft/world/entity/Entity;"))
    private void urb$board(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        Entity hull = (Entity)(Object)this;
        if (!BallisticsConfig.PROTECT_CREW.get() || hull.getPassengers().stream().noneMatch(CrewSafety::pmc)) return;
        result.setReturnValue(InteractionResult.FAIL);
        if (player instanceof FakePlayer || player.isPassenger()) return;
        if (hull.level().isClientSide) {
            result.setReturnValue(InteractionResult.SUCCESS);
            return;
        }
        // A native override may be present even when it yields -1 (normal allocation).
        var override=getEntityIndexOverride();
        Integer seat=override==null?Integer.valueOf(-1):override.apply(player);
        if (hull.getPassengers().size() >= getMaxPassengers() || seat==null || seat< -1 ||
            seat==0 || seat>=getMaxPassengers() || seat>0 && hull.getPassengers().stream().anyMatch(e->getSeatIndex(e)==seat)) {
            player.displayClientMessage(Component.literal("No free seat. Crew positions are reserved."),true);
            return;
        }
        player.setSprinting(false);
        if (player.startRiding(hull)) {
            if (getSeatIndex(player)>0) result.setReturnValue(InteractionResult.CONSUME);
            else player.stopRiding();
        }
    }
}
