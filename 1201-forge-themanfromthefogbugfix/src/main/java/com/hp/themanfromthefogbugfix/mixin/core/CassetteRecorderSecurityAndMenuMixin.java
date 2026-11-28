package com.hp.themanfromthefogbugfix.mixin.core;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBlockAndNetHelper;
import com.hp.themanfromthefogbugfix.helper.MftfBugFixHelper;
import java.util.function.Supplier;
import net.mcreator.man.init.ManModBlocks;
import net.mcreator.man.network.CassetteRecorderGuiButtonMessage;
import net.mcreator.man.network.CassetteRecorderGuiSlotMessage;
import net.mcreator.man.procedures.CassetteplayaudioProcedure;
import net.mcreator.man.procedures.CassettestopProcedure;
import net.mcreator.man.world.inventory.CassetteRecorderGuiMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 修复磁带机 C2S 网络包坐标伪造漏洞、双端重复播音、容器合法性校验、Shift 移动校验与静态引用泄漏。
 */
public final class CassetteRecorderSecurityAndMenuMixin {
    private CassetteRecorderSecurityAndMenuMixin() {
    }

    @Mixin(value = CassetteRecorderGuiButtonMessage.class, remap = false)
    public abstract static class CassetteButtonMessageMixin {
        @Inject(method = "handleButtonAction", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$handleButtonActionSafely(Player entity, int buttonID, int x, int y, int z, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            ci.cancel();
            if (!(entity instanceof ServerPlayer serverPlayer) || serverPlayer.level().isClientSide()) {
                return;
            }
            if (!MftfBugFixHelper.isValidCassetteMenu(serverPlayer)) {
                return;
            }
            if (buttonID == 0 && serverPlayer.containerMenu instanceof CassetteRecorderGuiMenu menu) {
                BlockPos menuPos = new BlockPos(menu.x, menu.y, menu.z);
                if (serverPlayer.level().hasChunkAt(menuPos)) {
                    CassetteplayaudioProcedure.execute(serverPlayer.level(), menu.x, menu.y, menu.z, serverPlayer);
                }
            }
        }
    }

    @Mixin(value = CassetteRecorderGuiSlotMessage.class, remap = false)
    public abstract static class CassetteSlotMessageMixin {
        @Inject(method = "handleSlotAction", at = @At("HEAD"), cancellable = true)
        private static void mftfbugfix$handleSlotActionSafely(Player entity, int slot, int changeType, int meta, int x, int y, int z, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            ci.cancel();
            if (!(entity instanceof ServerPlayer serverPlayer) || serverPlayer.level().isClientSide()) {
                return;
            }
            if (!MftfBugFixHelper.isValidCassetteMenu(serverPlayer)) {
                return;
            }
            if (slot == 0 && changeType == 0 && serverPlayer.containerMenu instanceof CassetteRecorderGuiMenu menu) {
                BlockPos menuPos = new BlockPos(menu.x, menu.y, menu.z);
                if (serverPlayer.level().hasChunkAt(menuPos)) {
                    CassettestopProcedure.execute(serverPlayer.level(), menu.x, menu.y, menu.z, serverPlayer);
                }
            }
        }
    }

    @Mixin(CassetteRecorderGuiMenu.class)
    public abstract static class CassetteRecorderGuiMenuMixin {
        @Shadow(remap = false)
        @Final
        public Level world;

        @Shadow(remap = false)
        @Final
        public Player entity;

        @Shadow(remap = false)
        public int x;

        @Shadow(remap = false)
        public int y;

        @Shadow(remap = false)
        public int z;

        @Shadow(remap = false)
        private ContainerLevelAccess access;

        @Shadow(remap = false)
        private boolean bound;

        @Shadow(remap = false)
        private Supplier<Boolean> boundItemMatcher;

        @Shadow(remap = false)
        private Entity boundEntity;

        @Shadow(remap = false)
        private BlockEntity boundBlockEntity;

        @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$validateStillValid(Player player, CallbackInfoReturnable<Boolean> cir) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            if (player == null || !this.bound) {
                cir.setReturnValue(false);
                return;
            }
            if (this.boundItemMatcher != null) {
                cir.setReturnValue(Boolean.TRUE.equals(this.boundItemMatcher.get()));
                return;
            }
            if (this.boundBlockEntity != null) {
                if (this.boundBlockEntity.isRemoved()) {
                    cir.setReturnValue(false);
                    return;
                }
                boolean valid = this.access.evaluate((level, accessPos) ->
                        level == player.level()
                                && level.getBlockState(accessPos).is(ManModBlocks.CASSETTE_RECORDER_BLOCK.get())
                                && player.distanceToSqr(accessPos.getX() + 0.5D, accessPos.getY() + 0.5D, accessPos.getZ() + 0.5D) <= 64.0D,
                        false);
                cir.setReturnValue(valid);
                return;
            }
            if (this.boundEntity != null) {
                boolean valid = this.boundEntity.isAlive()
                        && this.boundEntity.level() == player.level()
                        && player.distanceToSqr(this.boundEntity) <= 64.0D;
                cir.setReturnValue(valid);
                return;
            }
            cir.setReturnValue(false);
        }

        @Inject(method = "slotChanged", at = @At("HEAD"), cancellable = true, remap = false)
        private void mftfbugfix$triggerSlotChangedServerOnly(int slotid, int ctype, int meta, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            ci.cancel();
            if (this.world != null && !this.world.isClientSide()) {
                CassetteRecorderGuiSlotMessage.handleSlotAction(this.entity, slotid, ctype, meta, this.x, this.y, this.z);
            }
        }

        @Inject(method = "moveItemStackTo", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$fixMoveItemStackTo(ItemStack movingStack, int startIndex, int endIndex, boolean reverseDirection, CallbackInfoReturnable<Boolean> cir) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
            cir.setReturnValue(MftfBlockAndNetHelper.moveItemStackToFixed(self.slots, movingStack, startIndex, endIndex, reverseDirection));
        }

        @Inject(method = "removed", at = @At("TAIL"))
        private void mftfbugfix$clearGuistateLeak(Player playerIn, CallbackInfo ci) {
            if (MftfBugFixConfig.isCoreEnabled() && playerIn != null && playerIn.level().isClientSide()) {
                CassetteRecorderGuiMenu.guistate.clear();
            }
        }
    }
}
