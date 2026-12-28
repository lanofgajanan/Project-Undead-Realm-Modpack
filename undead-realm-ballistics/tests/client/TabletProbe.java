package com.undeadrealm.ballistics.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="undead_realm_ballistics",value=Dist.CLIENT)
public class TabletProbe {
    private static int tick;
    @SubscribeEvent public static void test(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (!Boolean.getBoolean("urb.disposable") || mc.player==null || mc.getCurrentServer()==null ||
            !mc.getCurrentServer().ip.equals("127.0.0.1:25569")) return;
        tick++;
        if (tick==160 && mc.screen==null) KeyMapping.click(InputConstants.getKey("key.keyboard.f9"));
        if (tick>180 && tick<420 && tick%40==20) mc.player.connection.sendCommand("squad view "+((tick-180)/40));
        if (tick>160 && tick<=440 && tick%40==0) {
            System.out.println("TABLET "+tick+" "+mc.screen);
            Screenshot.grab(mc.gameDirectory,"probe"+tick+".png",mc.getMainRenderTarget(),msg->System.out.println(msg.getString()));
        }
        if (tick==460 && mc.screen instanceof FieldTablet) mc.screen.onClose();
    }
}
