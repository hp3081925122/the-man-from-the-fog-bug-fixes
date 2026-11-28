package com.hp.themanfromthefogbugfix.mixin.procedure;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBugFixHelper;
import com.hp.themanfromthefogbugfix.helper.MftfProcedureHelper;
import net.mcreator.man.procedures.CassetteplayaudioProcedure;
import net.mcreator.man.procedures.CassetterecorderBlockDestroyedByPlayerProcedure;
import net.mcreator.man.procedures.CassettestopProcedure;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 磁带机播放、破坏停音与取出停音逻辑修复集合。
 */
public final class CassetteProceduresMixin {
    private CassetteProceduresMixin() {
    }

    /**
     * 修复磁带机播放时的容器校验缺失与 tellraw @p 错发他人问题。
     */
    @Mixin(value = CassetteplayaudioProcedure.class, remap = false)
    public static abstract class CassetteplayaudioProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$playCassetteSafely(
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            MftfProcedureHelper.handleCassettePlay(world, entity);
            ci.cancel();
        }
    }

    /**
     * 修复敲击/破坏磁带机时裸 stopsound @p 清空全服其他模组音轨的问题。
     */
    @Mixin(value = CassetterecorderBlockDestroyedByPlayerProcedure.class, remap = false)
    public static abstract class CassetterecorderDestroyedProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDD)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$stopCassetteAudioPrecisely(
                LevelAccessor world,
                double x,
                double y,
                double z,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            if (world instanceof ServerLevel serverLevel) {
                MftfBugFixHelper.stopCassetteAudioNear(serverLevel, new Vec3(x + 0.5D, y + 0.5D, z + 0.5D), 64.0D);
            }
            ci.cancel();
        }
    }

    /**
     * 修复磁带机取出停音的逻辑运算符错误（|| 改为 &&）、容器越权校验与裸 stopsound @p 问题。
     */
    @Mixin(value = CassettestopProcedure.class, remap = false)
    public static abstract class CassettestopProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$stopCassetteWhenBothSlotsEmpty(
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            MftfProcedureHelper.handleCassetteStop(world, entity);
            ci.cancel();
        }
    }
}
