package com.undeadrealm.ballistics.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="undead_realm_ballistics",value=Dist.CLIENT)
public class RescueReviewProbe {
    static int tick;
    static net.minecraft.world.entity.Mob friend,foe;
    @SubscribeEvent public static void test(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (!Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.review") ||
            !mc.gameDirectory.getAbsolutePath().startsWith("/tmp/ur-ops") || !mc.hasSingleplayerServer() ||
            mc.player==null || !mc.player.getScoreboardName().equals("URProbe")) return;
        tick++;
        if (tick%50==0) System.out.println("REVIEW "+tick+" "+mc.screen);
        if(tick==65)mc.player.connection.sendCommand("squad create Airfield");
        if(tick==100) {
            try {
                Class<?> m=Class.forName("net.ray.HologramAPI.HologramRenderer$HologramManager");
                System.out.println("REVIEW holograms "+m.getField("HOLOGRAMS").get(null).getClass());
                Class<?> h=Class.forName("com.atsuishio.superbwarfare.client.MouseMovementHandler");
                System.out.println("REVIEW mouse "+h.getMethod("getMousePos").invoke(null));
            } catch(Throwable ex){System.out.println("REVIEW error "+ex);}
        }
        if (tick>=110 && tick<=310 && (tick-110)%40==0) {
            int i=(tick-110)/40;
            mc.player.connection.sendCommand("squad view "+new int[]{0,2,3,4,6,9}[i]);
        }
        if(tick>=130 && tick<=330 && (tick-130)%40==0) Screenshot.grab(mc.gameDirectory,"review"+tick+".png",mc.getMainRenderTarget(),msg->{});
        if(tick==350 && mc.screen instanceof FieldTablet)mc.screen.onClose();
        if(tick==360 && !Boolean.getBoolean("urb.medical"))mc.stop();
        if(tick==1340) {
            var server=mc.getSingleplayerServer();
            server.execute(()->{
                var p=server.getPlayerList().getPlayerByName("URProbe");
                if(p==null)return;
                p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                var level=p.serverLevel();
                for(String type:new String[]{"pmcunit","ruunit"}) {
                    var mob=(net.minecraft.world.entity.Mob)net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                        .get(net.minecraft.resources.ResourceLocation.parse("simpleenemymod:"+type)).create(level);
                    int dx=type.startsWith("pmc")?4:-4;
                    mob.moveTo(p.getX()+dx,p.getY()+1,p.getZ()+5);
                    mob.finalizeSpawn(level,level.getCurrentDifficultyAt(mob.blockPosition()),net.minecraft.world.entity.MobSpawnType.COMMAND,null);
                    if(mob instanceof net.nekoyuni.SimpleEnemyMod.entity.unit.PmcUnitEntity u)u.setOwner(p.getUUID());
                    level.addFreshEntity(mob);
                    if(dx>0)friend=mob;else foe=mob;
                }
                friend.setTarget(foe);foe.setTarget(friend);
            });
        }
        if(tick>1350 && tick<1520 && tick%15==0)mc.getSingleplayerServer().execute(()->{
            if(friend!=null && foe!=null && friend.isAlive() && foe.isAlive()){
                foe.hurt(friend.damageSources().mobAttack(friend),1);
                System.out.println("REVIEW combat HP "+friend.getHealth()+" / "+foe.getHealth());
            }
        });
        if(tick==1540)mc.stop();
    }
}
