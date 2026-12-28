package com.undeadrealm.ballistics;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.function.Consumer;

public record TabletPacket(String json) implements CustomPacketPayload {
    public static final Type<TabletPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(UndeadRealmBallistics.MOD_ID,"tablet"));
    static final StreamCodec<RegistryFriendlyByteBuf,TabletPacket> CODEC=StreamCodec.of(
        (buf,msg)->buf.writeUtf(msg.json),buf->new TabletPacket(buf.readUtf()));
    public static Consumer<String> display=ignored->{};
    public Type<TabletPacket> type(){ return TYPE; }
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1.3").playToClient(TYPE,CODEC,(msg,ctx)->ctx.enqueueWork(()->display.accept(msg.json)));
    }
}
