package com.undeadrealm.ballistics.mixin;

import com.neoalive.tacz_sewv.crew.VehicleAccess.Verdict;
import com.undeadrealm.ballistics.Fleet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.neoalive.tacz_sewv.crew.VehicleAccessLive",remap=false)
public abstract class FleetAccessMixin {
    @Inject(method="verdict",at=@At("RETURN"),cancellable=true)
    private static void urb$company(Player player, Entity vehicle, CallbackInfoReturnable<Verdict> result) {
        if (result.getReturnValue()==Verdict.FOREIGN &&
            (Fleet.passenger(player,vehicle) || Fleet.authorized(player,vehicle,true))) result.setReturnValue(Verdict.ALLOW);
    }
}
