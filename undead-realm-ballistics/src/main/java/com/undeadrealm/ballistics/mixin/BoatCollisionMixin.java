package com.undeadrealm.ballistics.mixin;

import com.undeadrealm.ballistics.BallisticsConfig;
import com.undeadrealm.ballistics.CrewSafety;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Boat.class)
public abstract class BoatCollisionMixin {
    // Only the vanilla collision scoop. BoardVehicleGoal and explicit mounts are independent.
    @Redirect(method="tick", at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;startRiding(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean urb$skipCollision(Entity rider, Entity boat) {
        return !(BallisticsConfig.RECOVERY.get() && CrewSafety.pmc(rider)) && rider.startRiding(boat);
    }
}
