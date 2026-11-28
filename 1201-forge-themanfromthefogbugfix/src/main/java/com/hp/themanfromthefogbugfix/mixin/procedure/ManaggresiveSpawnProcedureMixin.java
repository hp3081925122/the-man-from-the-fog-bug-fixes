package com.hp.themanfromthefogbugfix.mixin.procedure;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfProcedureHelper;
import javax.annotation.Nullable;
import net.mcreator.man.procedures.ManaggresiveOnInitialEntitySpawnProcedure;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 修复攻击态雾中人初次生成在区块重载、双端及 finalizeSpawn + EntityJoinLevelEvent 重复触发引发的双雷与三倍爆音问题。
 */
@Mixin(value = ManaggresiveOnInitialEntitySpawnProcedure.class, remap = false)
public abstract class ManaggresiveSpawnProcedureMixin {
    @Inject(
            method = "onEntitySpawned(Lnet/minecraftforge/event/entity/EntityJoinLevelEvent;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void mftfbugfix$skipClientAndDiskLoad(EntityJoinLevelEvent event, CallbackInfo ci) {
        if (!MftfBugFixConfig.isEntitiesEnabled()) {
            return;
        }
        if (event == null || event.loadedFromDisk() || event.getLevel().isClientSide()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void mftfbugfix$initOnceOnServer(
            @Nullable Event event,
            LevelAccessor world,
            double x,
            double y,
            double z,
            Entity entity,
            CallbackInfo ci
    ) {
        if (!MftfBugFixConfig.isEntitiesEnabled()) {
            return;
        }
        MftfProcedureHelper.initManAggressiveOnSpawn(world, x, y, z, entity);
        ci.cancel();
    }
}
