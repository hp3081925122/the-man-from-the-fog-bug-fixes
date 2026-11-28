package com.hp.themanfromthefogbugfix.mixin.block;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBlockAndNetHelper;
import com.hp.themanfromthefogbugfix.helper.MftfBugFixHelper;
import javax.annotation.Nullable;
import net.mcreator.man.block.CassetteRecorderBlock;
import net.mcreator.man.block.entity.CassetteRecorderBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 修复磁带机方块与方块实体的地图色缺失、形状缓存、破坏停音、本地化标题、自动化黑洞槽位与能力失效缺陷。
 */
public final class CassetteRecorderBlockAndBeMixin {
    private CassetteRecorderBlockAndBeMixin() {
    }

    @Mixin(CassetteRecorderBlock.class)
    public abstract static class CassetteRecorderBlockMixin {
        @ModifyArg(
                method = "<init>",
                at = @At(
                        value = "INVOKE",
                        target = "Lnet/minecraft/world/level/block/Block;<init>(Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)V"
                ),
                index = 0
        )
        private static BlockBehaviour.Properties mftfbugfix$addMapColor(BlockBehaviour.Properties properties) {
            if (MftfBugFixConfig.isCoreEnabled()) {
                return properties.mapColor(MapColor.COLOR_GRAY);
            }
            return properties;
        }

        @Inject(method = "getShape", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$returnCachedShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
            if (MftfBugFixConfig.isCoreEnabled()) {
                cir.setReturnValue(MftfBlockAndNetHelper.getCassetteRecorderShape(state.getValue(CassetteRecorderBlock.FACING)));
            }
        }

        @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$preventAttackPrematureStop(BlockState blockstate, Level world, BlockPos pos, Player entity, CallbackInfo ci) {
            if (MftfBugFixConfig.isCoreEnabled()) {
                ci.cancel();
            }
        }

        @Inject(method = "onRemove", at = @At("HEAD"))
        private void mftfbugfix$stopAudioOnRemove(BlockState state, Level world, BlockPos pos, BlockState newState, boolean isMoving, CallbackInfo ci) {
            if (MftfBugFixConfig.isCoreEnabled()
                    && !state.is(newState.getBlock())
                    && world instanceof ServerLevel serverLevel) {
                MftfBugFixHelper.stopCassetteAudioNear(serverLevel, Vec3.atCenterOf(pos), 64.0D);
            }
        }

        @Inject(method = "use", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$useWithLocalizedTitle(BlockState blockstate, Level world, BlockPos pos, Player entity, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            if (entity instanceof ServerPlayer serverPlayer) {
                MftfBlockAndNetHelper.openCassetteScreen(serverPlayer, pos);
            }
            cir.setReturnValue(InteractionResult.sidedSuccess(world.isClientSide));
        }
    }

    @Mixin(CassetteRecorderBlockEntity.class)
    public abstract static class CassetteRecorderBlockEntityMixin extends RandomizableContainerBlockEntity {
        @Shadow(remap = false)
        @Final
        private LazyOptional<? extends IItemHandler>[] handlers;

        protected CassetteRecorderBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Inject(method = "getDefaultName", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$localizeDefaultName(CallbackInfoReturnable<Component> cir) {
            if (MftfBugFixConfig.isCoreEnabled() && MftfBugFixConfig.isLocalizeEnabled()) {
                cir.setReturnValue(Component.translatable("block.man.cassette_recorder_block"));
            }
        }

        @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$localizeDisplayName(CallbackInfoReturnable<Component> cir) {
            if (MftfBugFixConfig.isCoreEnabled() && MftfBugFixConfig.isLocalizeEnabled()) {
                cir.setReturnValue(Component.translatable("block.man.cassette_recorder_block"));
            }
        }

        @Inject(method = "getSlotsForFace", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$returnCachedSlots(Direction side, CallbackInfoReturnable<int[]> cir) {
            if (MftfBugFixConfig.isCoreEnabled()) {
                cir.setReturnValue(MftfBlockAndNetHelper.CASSETTE_SLOTS);
            }
        }

        @Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$restrictPlaceItem(int index, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
            if (MftfBugFixConfig.isCoreEnabled()) {
                cir.setReturnValue(MftfBlockAndNetHelper.isValidCassetteSlotItem(index, stack));
            }
        }

        @Inject(method = "canPlaceItemThroughFace", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$restrictPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction, CallbackInfoReturnable<Boolean> cir) {
            if (MftfBugFixConfig.isCoreEnabled()) {
                cir.setReturnValue(MftfBlockAndNetHelper.isValidCassetteSlotItem(index, stack));
            }
        }

        @Inject(method = "canTakeItemThroughFace", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$restrictTakeItemThroughFace(int index, ItemStack stack, Direction direction, CallbackInfoReturnable<Boolean> cir) {
            if (MftfBugFixConfig.isCoreEnabled() && (index < 0 || index >= 2)) {
                cir.setReturnValue(false);
            }
        }

        @Override
        public void invalidateCaps() {
            super.invalidateCaps();
            if (MftfBugFixConfig.isCoreEnabled() && this.handlers != null) {
                for (LazyOptional<? extends IItemHandler> handler : this.handlers) {
                    if (handler != null) {
                        handler.invalidate();
                    }
                }
            }
        }
    }
}
