package com.hp.themanfromthefogbugfix.mixin.procedure;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBugFixHelper;
import com.hp.themanfromthefogbugfix.helper.MftfProcedureHelper;
import javax.annotation.Nullable;
import net.mcreator.man.network.ManModVariables;
import net.mcreator.man.procedures.ManfromthefogOnEntityTickUpdateProcedure;
import net.mcreator.man.procedures.NewworldProcedure;
import net.mcreator.man.procedures.ResettimerpProcedure;
import net.mcreator.man.procedures.SpawnmancommandProcedure;
import net.mcreator.man.procedures.SpawnsoundProcedure;
import net.mcreator.man.procedures.TimerglobalProcedure;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 全局计时器、观察态雾中人刷怪、生成音效、重置计时、召唤指令与新世界欢迎流程修复集合。
 */
public final class TimerglobalAndSpawnProceduresMixin {
    private TimerglobalAndSpawnProceduresMixin() {
    }

    /**
     * 取消原 PlayerTickEvent 驱动的全局计时器，交由服务端 ServerTickEvent 单次权威推进。
     */
    @Mixin(value = TimerglobalProcedure.class, remap = false)
    public static abstract class TimerglobalProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$cancelPlayerDrivenGlobalTimer(
                @Nullable Event event,
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                CallbackInfo ci
        ) {
            if (MftfBugFixConfig.isSpawningEnabled()) {
                ci.cancel();
            }
        }
    }

    /**
     * 替换原 spreadplayers 刷怪逻辑，使用原生安全地表采样并遵守主世界、和平难度与 doMobSpawning 规则。
     */
    @Mixin(value = ManfromthefogOnEntityTickUpdateProcedure.class, remap = false)
    public static abstract class ManfromthefogSpawnProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$spawnStalkerSafely(
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isSpawningEnabled()) {
                return;
            }
            if (world instanceof ServerLevel serverLevel && entity != null) {
                MftfBugFixHelper.trySpawnStalkerNear(serverLevel, entity, false);
            }
            ci.cancel();
        }
    }

    /**
     * 仅在服务端将刷怪阈值归零并标记持久化，避免无效网络广播。
     */
    @Mixin(value = ResettimerpProcedure.class, remap = false)
    public static abstract class ResettimerpProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$resetTimerServerOnly(LevelAccessor world, CallbackInfo ci) {
            if (!MftfBugFixConfig.isSpawningEnabled()) {
                return;
            }
            if (world instanceof ServerLevel serverLevel) {
                ManModVariables.MapVariables mapVars = ManModVariables.MapVariables.get(serverLevel);
                if (mapVars != null) {
                    mapVars.reset = 0.0D;
                    mapVars.setDirty();
                }
            }
            ci.cancel();
        }
    }

    /**
     * 仅在服务端以等概率随机播放一次生成音效，消除静态变量竞态与双端叠音。
     */
    @Mixin(value = SpawnsoundProcedure.class, remap = false)
    public static abstract class SpawnsoundProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$playRandomSpawnSoundServerOnly(LevelAccessor world, Entity entity, CallbackInfo ci) {
            if (!MftfBugFixConfig.isSpawningEnabled()) {
                return;
            }
            if (world instanceof ServerLevel serverLevel && entity != null) {
                MftfBugFixHelper.playRandomSpawnSound(serverLevel, entity);
            }
            ci.cancel();
        }
    }

    /**
     * 修复 /man spawn 指令使用 tellraw @p 错发他人与群系标签割裂问题，改为原生可翻译反馈并调用安全刷怪。
     */
    @Mixin(value = SpawnmancommandProcedure.class, remap = false)
    public static abstract class SpawnmancommandProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$handleSpawnCommand(
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isSpawningEnabled()) {
                return;
            }
            MftfProcedureHelper.handleSpawnManCommand(world, entity);
            ci.cancel();
        }
    }

    /**
     * 修复首进世界使用 tellraw @p 与 give @p 导致多人抢包的问题，直接面向登录玩家发放可翻译消息与磁带。
     */
    @Mixin(value = NewworldProcedure.class, remap = false)
    public static abstract class NewworldProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDD)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$handleNewWorldDirect(
                @Nullable Event event,
                LevelAccessor world,
                double x,
                double y,
                double z,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            MftfProcedureHelper.handleNewWorld(event, world, x, y, z);
            ci.cancel();
        }
    }
}
