package com.hp.themanfromthefogbugfix.mixin.core;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBlockAndNetHelper;
import java.util.function.Supplier;
import net.mcreator.man.network.ManModVariables;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 修复 ManModVariables 网络同步、假玩家发包、克隆生命周期、空 NBT 与 MapVariables 空指针缺陷。
 */
public final class ManModVariablesMixin {
    private ManModVariablesMixin() {
    }

    @Mixin(value = ManModVariables.PlayerVariables.class, remap = false)
    public abstract static class PlayerVariablesMixin {
        @Inject(method = "readNBT", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$guardReadNbt(Tag tag, CallbackInfo ci) {
            if (MftfBugFixConfig.isCoreEnabled() && !(tag instanceof CompoundTag)) {
                ci.cancel();
            }
        }

        @Inject(method = "syncPlayerVariables", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$skipFakeOrDisconnectedPlayer(Entity entity, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            if (!(entity instanceof ServerPlayer serverPlayer)
                    || serverPlayer instanceof FakePlayer
                    || serverPlayer.connection == null) {
                ci.cancel();
            }
        }
    }

    @Mixin(value = ManModVariables.PlayerVariablesSyncMessage.class, remap = false)
    public abstract static class PlayerVariablesSyncMessageMixin {
        @Shadow
        @Final
        private ManModVariables.PlayerVariables data;

        @Inject(method = "buffer", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$guardNullDataBuffer(ManModVariables.PlayerVariablesSyncMessage message, FriendlyByteBuf buffer, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            ManModVariables.PlayerVariables vars = message != null
                    ? ((PlayerVariablesSyncMessageMixin) (Object) message).data
                    : null;
            if (vars == null) {
                buffer.writeNbt(new CompoundTag());
                ci.cancel();
            }
        }

        @Inject(method = "handler", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$safeClientHandler(ManModVariables.PlayerVariablesSyncMessage message, Supplier<NetworkEvent.Context> contextSupplier, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            NetworkEvent.Context context = contextSupplier.get();
            ManModVariables.PlayerVariables syncedData = message != null
                    ? ((PlayerVariablesSyncMessageMixin) (Object) message).data
                    : null;
            context.enqueueWork(() -> {
                if (!context.getDirection().getReceptionSide().isServer() && syncedData != null) {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MftfBlockAndNetHelper.ClientOnly.applyPlayerVariables(syncedData));
                }
            });
            context.setPacketHandled(true);
            ci.cancel();
        }
    }

    @Mixin(value = ManModVariables.EventBusVariableHandlers.class, remap = false)
    public abstract static class EventBusVariableHandlersMixin {
        @Inject(method = "onPlayerLoggedInSyncPlayerVariables", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$onPlayerLoggedInSync(PlayerEvent.PlayerLoggedInEvent event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            ci.cancel();
            if (event.getEntity() instanceof ServerPlayer serverPlayer
                    && !(serverPlayer instanceof FakePlayer)
                    && serverPlayer.connection != null) {
                serverPlayer.getCapability(ManModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                        .ifPresent(vars -> vars.syncPlayerVariables(serverPlayer));
            }
        }

        @Inject(method = "onPlayerRespawnedSyncPlayerVariables", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$onPlayerRespawnedSync(PlayerEvent.PlayerRespawnEvent event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            ci.cancel();
            if (event.getEntity() instanceof ServerPlayer serverPlayer
                    && !(serverPlayer instanceof FakePlayer)
                    && serverPlayer.connection != null) {
                serverPlayer.getCapability(ManModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                        .ifPresent(vars -> vars.syncPlayerVariables(serverPlayer));
            }
        }

        @Inject(method = "onPlayerChangedDimensionSyncPlayerVariables", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$onPlayerChangedDimensionSync(PlayerEvent.PlayerChangedDimensionEvent event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            ci.cancel();
            if (event.getEntity() instanceof ServerPlayer serverPlayer
                    && !(serverPlayer instanceof FakePlayer)
                    && serverPlayer.connection != null) {
                serverPlayer.getCapability(ManModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                        .ifPresent(vars -> vars.syncPlayerVariables(serverPlayer));
            }
        }

        @Inject(method = "onPlayerLoggedIn", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$guardLoggedInSavedDataSync(PlayerEvent.PlayerLoggedInEvent event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            if (!(event.getEntity() instanceof ServerPlayer serverPlayer)
                    || serverPlayer instanceof FakePlayer
                    || serverPlayer.connection == null) {
                ci.cancel();
            }
        }

        @Inject(method = "onPlayerChangedDimension", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$guardDimChangeSavedDataSync(PlayerEvent.PlayerChangedDimensionEvent event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            if (!(event.getEntity() instanceof ServerPlayer serverPlayer)
                    || serverPlayer instanceof FakePlayer
                    || serverPlayer.connection == null) {
                ci.cancel();
            }
        }

        @Inject(method = "clonePlayer", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$safeClonePlayer(PlayerEvent.Clone event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            ci.cancel();
            Player originalPlayer = event.getOriginal();
            Player newPlayer = event.getEntity();
            if (originalPlayer == null
                    || newPlayer == null
                    || originalPlayer instanceof FakePlayer
                    || newPlayer instanceof FakePlayer) {
                return;
            }
            originalPlayer.reviveCaps();
            try {
                originalPlayer.getCapability(ManModVariables.PLAYER_VARIABLES_CAPABILITY, null).ifPresent(original ->
                        newPlayer.getCapability(ManModVariables.PLAYER_VARIABLES_CAPABILITY, null).ifPresent(clone -> {
                            clone.sanity_timer = original.sanity_timer;
                            clone.sanity = original.sanity;
                            clone.bed_clicked = original.bed_clicked;
                            clone.blackout_overlay = original.blackout_overlay;
                            clone.book = original.book;
                            clone.tear = original.tear;
                            clone.FOVDefault = original.FOVDefault;
                        })
                );
            } finally {
                originalPlayer.invalidateCaps();
            }
        }
    }

    @Mixin(value = ManModVariables.SavedDataSyncMessage.class, remap = false)
    public abstract static class SavedDataSyncMessageMixin {
        @Shadow
        @Final
        private int type;

        @Shadow
        private SavedData data;

        @Inject(method = "buffer", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$alwaysWriteValidTag(ManModVariables.SavedDataSyncMessage message, FriendlyByteBuf buffer, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            if (message == null || buffer == null) {
                return;
            }
            SavedDataSyncMessageMixin self = (SavedDataSyncMessageMixin) (Object) message;
            buffer.writeInt(self.type);
            CompoundTag tag = self.data != null ? self.data.save(new CompoundTag()) : new CompoundTag();
            buffer.writeNbt(tag != null ? tag : new CompoundTag());
            ci.cancel();
        }
    }

    @Mixin(value = ManModVariables.MapVariables.class, remap = false)
    public abstract static class MapVariablesMixin {
        @Shadow
        private static ManModVariables.MapVariables clientSide;

        @Inject(method = "get", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$safeGetMapVariables(LevelAccessor world, CallbackInfoReturnable<ManModVariables.MapVariables> cir) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            if (world instanceof ServerLevelAccessor serverLevelAcc) {
                ServerLevel level = serverLevelAcc.getLevel();
                MinecraftServer server = level != null ? level.getServer() : null;
                ServerLevel overworld = server != null ? server.getLevel(Level.OVERWORLD) : null;
                if (overworld != null) {
                    cir.setReturnValue(overworld.getDataStorage().computeIfAbsent(
                            ManModVariables.MapVariables::load,
                            ManModVariables.MapVariables::new,
                            ManModVariables.MapVariables.DATA_NAME
                    ));
                    return;
                }
            }
            cir.setReturnValue(clientSide);
        }
    }
}
