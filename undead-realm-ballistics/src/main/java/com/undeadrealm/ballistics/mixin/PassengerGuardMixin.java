package com.undeadrealm.ballistics.mixin;

import com.neoalive.tacz_sewv.crew.VehicleAccess.Verdict;
import com.neoalive.tacz_sewv.crew.VehicleAccessLive;
import com.undeadrealm.ballistics.Fleet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Combined Arms rejects foreign riders on both interact events, before VehicleEntity.interact.
// Permit the click through this guard only. Native vehicle and mount checks still run.
@Pseudo
@Mixin(targets="com.neoalive.tacz_sewv.entity.ai.support.EnemyCrewInteractGuard",remap=false)
public abstract class PassengerGuardMixin {
    @Redirect(method="handle",at=@At(value="INVOKE",target="Lcom/neoalive/tacz_sewv/crew/VehicleAccessLive;verdict(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)Lcom/neoalive/tacz_sewv/crew/VehicleAccess$Verdict;"))
    private static Verdict urb$allowPassengerClick(Player p,Entity hull) {
        Verdict result=VehicleAccessLive.verdict(p,hull);
        // The client has no company registry. Let it forward passenger clicks for server review.
        boolean predict=p.level().isClientSide && !p.isShiftKeyDown() && p.getMainHandItem().isEmpty()
            && hull.getFirstPassenger()!=null && !p.isPassenger();
        if (result==Verdict.FOREIGN && (predict || Fleet.canBoard(p,hull))) return Verdict.ALLOW;
        return result;
    }
}
