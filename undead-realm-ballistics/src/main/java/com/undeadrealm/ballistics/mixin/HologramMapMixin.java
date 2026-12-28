package com.undeadrealm.ballistics.mixin;

import java.util.*;
import java.util.concurrent.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Combat damage callbacks can arrive while Hologram API 2.0.2 snapshots its values. */
@Pseudo
@Mixin(targets="net.ray.HologramAPI.HologramRenderer$HologramManager",remap=false)
abstract class HologramMapMixin {
    @Shadow @Final @Mutable public static Map<Integer,Object> HOLOGRAMS;
    @Shadow @Final @Mutable private static List<Object> TO_ADD;
    @Shadow @Final @Mutable private static List<Integer> TO_REMOVE;

    @Inject(method="<clinit>",at=@At("TAIL"))
    private static void urb$concurrentSnapshots(CallbackInfo ci) {
        HOLOGRAMS=new ConcurrentHashMap<>(HOLOGRAMS);
        TO_ADD=new CopyOnWriteArrayList<>(TO_ADD);
        TO_REMOVE=new CopyOnWriteArrayList<>(TO_REMOVE);
    }
}
