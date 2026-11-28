package com.hp.themanfromthefogbugfix.mixin.procedure;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfProcedureHelper;
import net.mcreator.man.procedures.ManaggresiveOnEntityTickUpdateProcedure;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 接管攻击态雾中人每 tick 逻辑，统一修复拆方块灾难、跨维拆主世界、裸 stopsound、攀墙队列/指令风暴与专服崩溃。
 */
@Mixin(value = ManaggresiveOnEntityTickUpdateProcedure.class, remap = false)
public abstract class ManaggresiveTickProcedureMixin {
    @Inject(
            method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void mftfbugfix$tickManAggressive(LevelAccessor world, double x, double y, double z, Entity entity, CallbackInfo ci) {
        if (!MftfBugFixConfig.isCombatEnabled()) {
            return;
        }
        MftfProcedureHelper.tickManAggressive(world, entity);
        ci.cancel();
    }
}
