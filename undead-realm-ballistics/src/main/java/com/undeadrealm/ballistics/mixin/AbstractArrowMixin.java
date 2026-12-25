package com.undeadrealm.ballistics.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents ReportedException: Saving entity NBT (IllegalStateException: Cannot encode empty ItemStack)
 * when an arrow/projectile entity has an empty pickupItemStack or firedFromWeapon during chunk save.
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
    @Shadow
    private ItemStack pickupItemStack;

    @Shadow
    private ItemStack firedFromWeapon;

    @Inject(method = "addAdditionalSaveData", at = @At("HEAD"))
    private void undeadRealm$guardEmptyArrowStacks(CompoundTag compound, CallbackInfo ci) {
        if (this.pickupItemStack == null || this.pickupItemStack.isEmpty()) {
            this.pickupItemStack = new ItemStack(Items.ARROW);
        }
        if (this.firedFromWeapon != null && this.firedFromWeapon.isEmpty()) {
            this.firedFromWeapon = null;
        }
    }
}
