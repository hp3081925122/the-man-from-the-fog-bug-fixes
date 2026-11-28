package com.hp.themanfromthefogbugfix;

import com.hp.themanfromthefogbugfix.client.MftfClientHelper;
import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBugFixHelper;
import com.hp.themanfromthefogbugfix.network.MftfJumpscareSyncPacket;
import java.nio.file.Path;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.resource.PathPackResources;

/**
 * The Man From The Fog Bug Fixes 主入口。
 * 负责双端配置注册、独立跳杀包通道、TOP 级客户端内置覆盖资源包、
 * 服务端全局计时器调度、停服清理与旧存档邪教徒交易迁移。
 */
@Mod(TheManFromTheFogBugFixMod.MOD_ID)
public final class TheManFromTheFogBugFixMod {
    public static final String MOD_ID = "themanfromthefogbugfix";

    public TheManFromTheFogBugFixMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, MftfBugFixConfig.COMMON_SPEC, "themanfromthefogbugfix-common.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, MftfBugFixConfig.CLIENT_SPEC, "themanfromthefogbugfix-client.toml");

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onAddPackFinders);

        MinecraftForge.EVENT_BUS.register(this);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MinecraftForge.EVENT_BUS.register(ClientEvents.class));
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(MftfJumpscareSyncPacket::register);
    }

    private void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        Path packPath = ModList.get().getModFileById(MOD_ID).getFile().findResource("resourcepacks", "themanfromthefogbugfix_overrides");
        Pack pack = Pack.readMetaAndCreate(
                MOD_ID + ":client_overrides",
                Component.literal("The Man From The Fog Bug Fixes Overrides"),
                true,
                id -> new PathPackResources(id, true, packPath),
                PackType.CLIENT_RESOURCES,
                Pack.Position.TOP,
                PackSource.BUILT_IN
        );
        if (pack != null) {
            event.addRepositorySource(consumer -> consumer.accept(pack));
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            MftfBugFixHelper.tickGlobalSpawnTimer(event.getServer());
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        MftfBugFixHelper.onServerStopped();
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            MftfBugFixHelper.migrateLegacyCultistTrades(event.getEntity());
        }
    }

    /**
     * 仅在物理客户端注册的事件监听，管理独立跳杀倒计时与退服清状态。
     */
    public static final class ClientEvents {
        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                MftfClientHelper.tickClient();
            }
        }

        @SubscribeEvent
        public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            MftfClientHelper.resetClientState();
        }
    }
}
