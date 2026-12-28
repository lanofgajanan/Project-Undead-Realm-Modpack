package com.undeadrealm.ballistics.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="undead_realm_ballistics",value=Dist.CLIENT)
public class TabletFlowProbe {
    static int ticks;
    static boolean stopped;
    private static void click(FieldTablet t,String text) {
        var w=(Button)t.children().stream().filter(b->b instanceof Button btn && btn.getMessage().getString().equals(text)).findFirst()
            .orElseThrow(()->new AssertionError("Missing button "+text));
        double x=w.getX()+5,y=w.getY()+7;
        t.mouseClicked(x,y,0);t.mouseReleased(x,y,0);
        System.out.println("FLOW clicked "+text);
    }
    private static void type(FieldTablet t,String value) {
        if(!(t.getFocused() instanceof EditBox box) || !box.isFocused())throw new AssertionError("Lost focus");
        for(char c:value.toCharArray())t.charTyped(c,0);
        if(!box.getValue().equals(value))throw new AssertionError("Wrong input "+box.getValue());
    }
    @SubscribeEvent public static void test(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(stopped || !Boolean.getBoolean("urb.disposable") || !Boolean.getBoolean("urb.tablet") ||
            !mc.gameDirectory.getAbsolutePath().startsWith("/tmp/ur-ops") || !mc.hasSingleplayerServer() ||
            mc.player==null || !mc.player.getScoreboardName().equals("URProbe")) return;
        try {
            ticks++;
            if(ticks%50==0)System.out.println("FLOW "+ticks+" "+mc.screen);
            if(ticks==80 || ticks==120 && mc.screen==null)mc.player.connection.sendCommand("squad");
            if(ticks<150)return;
            if(!(mc.screen instanceof FieldTablet t))throw new AssertionError("no tablet "+mc.screen);
            switch(ticks) {
                case 150 -> click(t,"Create company");
                case 265 -> {type(t,"Raven");t.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);}
                case 290 -> click(t,"Bank");
                case 305 -> click(t,"Deposit credits");
                case 315 -> type(t,"90");
                case 325 -> click(t,"Deposit RC");
                case 350 -> click(t,"Orders");
                case 370 -> {
                    EditBox b=(EditBox)t.children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow();
                    t.mouseClicked(b.getX()+4,b.getY()+4,0);t.mouseReleased(b.getX()+4,b.getY()+4,0);
                    type(t,"emer");
                }
                case 385 -> click(t,"/squad emergency");
                case 400 -> click(t,"Company");
                case 420 -> click(t,"Support");
                case 435 -> mc.player.connection.sendCommand("squad view 6");
                case 450 -> {
                    var server=mc.getSingleplayerServer();
                    server.execute(()->server.getPlayerList().getPlayerByName("URProbe").getInventory().add(new net.minecraft.world.item.ItemStack(com.undeadrealm.ballistics.ModItems.BEACON.get())));
                }
                case 455 -> click(t,"Flights");
                case 472 -> {click(t,"Distress beacon");click(t,"X Z");type(t,"120");t.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);type(t,"-80");}
                case 500 -> {System.out.println("FLOW passed");stopped=true;t.onClose();mc.stop();}
            }
            if(ticks==160 || ticks==280 || ticks==320 || ticks==341 || ticks==360 || ticks==390 || ticks==410 || ticks==430 || ticks==445 || ticks==465 || ticks==485)
                Screenshot.grab(mc.gameDirectory,"flow"+ticks+".png",mc.getMainRenderTarget(),msg->{});
        }catch(Throwable e){System.out.println("FLOW failed "+e);e.printStackTrace();stopped=true;mc.stop();}
    }
}
