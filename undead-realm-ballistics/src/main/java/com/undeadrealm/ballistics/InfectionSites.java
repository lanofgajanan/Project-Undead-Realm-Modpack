package com.undeadrealm.ballistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Sample one loaded section per tick near a player. Never load terrain for a job. */
@EventBusSubscriber(modid="undead_realm_ballistics")
final class InfectionSites {
    private static final Set<BlockPos> sites=new LinkedHashSet<>();
    private static int cursor;
    private static boolean infected(BlockState state) {
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("spore") && id.getPath().startsWith("infested_");
    }
    static boolean valid(ServerLevel level,BlockPos pos) {
        return level.isInWorldBounds(pos) && level.isLoaded(pos) && infected(level.getBlockState(pos));
    }
    static BlockPos nearest(ServerLevel level,BlockPos origin) {
        return sites.stream().filter(p->p.distSqr(origin)<=512*512 && valid(level,p))
            .min(Comparator.comparingDouble(p->p.distSqr(origin))).orElse(null);
    }
    @SubscribeEvent static void reset(ServerStoppedEvent event) {sites.clear();cursor=0;}
    @SubscribeEvent static void sample(ServerTickEvent.Post event) {
        var l=event.getServer().overworld();
        if(l.players().isEmpty())return;
        int i=cursor++ & Integer.MAX_VALUE;
        var p=l.players().get(i%l.players().size());
        i/=l.players().size();
        int k=(i/5*17)%81;
        int cx=(p.getBlockX()>>4)+k%9-4,cz=(p.getBlockZ()>>4)+k/9-4;
        var c=l.getChunkSource().getChunkNow(cx,cz);
        int section=l.getSectionIndex(p.getBlockY())+i%5-2;
        if(c==null || section<0 || section>=l.getSectionsCount())return;
        var s=c.getSection(section);
        if(s.hasOnlyAir() || !s.maybeHas(InfectionSites::infected))return;
        for(int j=0;j<4096;j++) {
            int x=j&15,z=(j>>4)&15,y=j>>8;
            if(infected(s.getBlockState(x,y,z))) {
                var pos=new BlockPos(cx*16+x,l.getSectionYFromSectionIndex(section)*16+y,cz*16+z);
                if(sites.add(pos) && sites.size()>128) sites.remove(sites.iterator().next());
                return;
            }
        }
    }
}
