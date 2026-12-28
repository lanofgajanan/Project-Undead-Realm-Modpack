package com.undeadrealm.ballistics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;

final class Markers {
    static void pad(ServerLevel level,BlockPos p) {
        ring(level,p,4);
        for(int dx:new int[]{-1,1}) for(int i=-2;i<=2;i++)
            level.sendParticles(ParticleTypes.END_ROD,p.getX()+.5+dx,p.getY()+.2,p.getZ()+.5+i,1,0,0,0,.01);
        level.sendParticles(ParticleTypes.END_ROD,p.getX()+.5,p.getY()+.2,p.getZ()+.5,1,0,0,0,.01);
        level.playSound(null,p,SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,.7f,1.4f);
    }
    static void ring(ServerLevel l,BlockPos p,double radius) {
        for(int i=0;i<32;i++) {
            double angle=i*Math.PI/16;
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.getX()+.5+radius*Math.cos(angle),
                p.getY()+.25,p.getZ()+.5+radius*Math.sin(angle),2,.03,.06,.03,.03);
        }
    }
    static void remove(MinecraftServer server,CommunitySavedData.TowerData tower) {
        var pos=new BlockPos(tower.x,tower.y,tower.z);
        for(var l:server.getAllLevels()) if(l.dimension().location().toString().equals(tower.dimension)
            && l.isLoaded(pos) && l.getBlockState(pos).is(ModBlocks.TOWER.get())) l.removeBlock(pos,false);
    }
}
