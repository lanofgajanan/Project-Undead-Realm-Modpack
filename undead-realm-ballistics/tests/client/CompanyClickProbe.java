package com.undeadrealm.ballistics.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="undead_realm_ballistics",value=Dist.CLIENT)
public class CompanyClickProbe {
    static int tick;
    static long start;
    static boolean done,created;
    static void click(FieldTablet tablet,AbstractWidget w) {
        double x=w.getX()+w.getWidth()*.5,y=w.getY()+w.getHeight()*.5;
        long begin=System.nanoTime();
        tablet.mouseClicked(x,y,0);
        tablet.mouseReleased(x,y,0);
        System.out.println("CLICKTEST "+w.getMessage().getString()+" us="+(System.nanoTime()-begin)/1000);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        if(done || !Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.click") ||
            !mc.gameDirectory.getAbsolutePath().startsWith("/tmp/ur-ops") || !mc.hasSingleplayerServer() ||
            mc.player==null || !mc.player.getScoreboardName().equals("URProbe")) return;
        tick++;
        if(tick==1) start=System.nanoTime();
        if(tick%100==0) System.out.println("CLICKTEST heartbeat "+tick+" elapsedMs="+(System.nanoTime()-start)/1000000+" screen="+mc.screen);
        try {
            if(tick>=120 && tick<200 && tick%40==0 && mc.screen==null) mc.player.connection.sendCommand("squad");
            if(mc.screen instanceof FieldTablet tablet && (tick==200 || tick==340 || tick==420)) {
                var input=(EditBox)tablet.children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow();
                var create=tablet.children().stream().filter(w->w instanceof Button b && b.getMessage().getString().startsWith("Create company")).findFirst();
                if(tick==420) {
                    if(create.isPresent()) throw new AssertionError("company not created");
                    created=true;
                    System.out.println("CLICKTEST passed named creation");
                    tablet.onClose();
                } else {
                    if(tick==340) {
                        if(!input.isFocused()) throw new AssertionError("focus lost after refresh");
                        for(char ch:"ProbeUnit".toCharArray()) tablet.charTyped(ch,0);
                        if(!input.getValue().equals("ProbeUnit")) throw new AssertionError("input "+input.getValue());
                    }
                    if (tick==340 && Boolean.getBoolean("urb.enter")) tablet.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER,0,0);
                    else click(tablet,(Button)create.orElseThrow());
                    if (tick==200 && !input.isFocused()) throw new AssertionError("blank click focus");
                    System.out.println("CLICKTEST focused="+input.isFocused()+" length="+input.getValue().length());
                }
            }
            if((tick==200 || tick==340 || tick==420) && !(mc.screen instanceof FieldTablet) && tick!=420)
                throw new AssertionError("tablet missing");
            if(tick>=740) {if(!created) throw new AssertionError("creation not verified");done=true;System.out.println("CLICKTEST end");mc.stop();}
        } catch(Throwable e) {done=true;System.out.println("CLICKTEST failed "+e);mc.stop();}
    }
}
