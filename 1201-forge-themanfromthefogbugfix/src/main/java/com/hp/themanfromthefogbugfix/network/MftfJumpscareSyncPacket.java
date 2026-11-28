package com.hp.themanfromthefogbugfix.network;

import com.hp.themanfromthefogbugfix.client.MftfClientHelper;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 仅针对目标玩家的独立 S2C 跳杀覆盖层时长同步包，
 * 避免原模组通过全服 MapVariables.overlay_ingame 每 tick 广播并牵连其他死亡界面玩家。
 */
public final class MftfJumpscareSyncPacket {
    private static final String PROTOCOL_VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("themanfromthefogbugfix", "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );
    private static boolean registered = false;

    private final int ticks;

    public MftfJumpscareSyncPacket(int ticks) {
        this.ticks = Math.max(0, ticks);
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        CHANNEL.messageBuilder(MftfJumpscareSyncPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MftfJumpscareSyncPacket::encode)
                .decoder(MftfJumpscareSyncPacket::decode)
                .consumerMainThread(MftfJumpscareSyncPacket::handle)
                .add();
    }

    public static void sendToPlayer(ServerPlayer player, int ticks) {
        if (player == null || player instanceof FakePlayer || player.connection == null) {
            return;
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new MftfJumpscareSyncPacket(ticks));
    }

    private static void encode(MftfJumpscareSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.ticks);
    }

    private static MftfJumpscareSyncPacket decode(FriendlyByteBuf buf) {
        return new MftfJumpscareSyncPacket(buf.readVarInt());
    }

    private static void handle(MftfJumpscareSyncPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MftfClientHelper.setJumpscareTicks(msg.ticks)));
        ctx.setPacketHandled(true);
    }
}
