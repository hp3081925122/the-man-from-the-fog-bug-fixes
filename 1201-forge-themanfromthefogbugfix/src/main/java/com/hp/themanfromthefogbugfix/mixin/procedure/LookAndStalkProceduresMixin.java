package com.hp.themanfromthefogbugfix.mixin.procedure;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfProcedureHelper;
import javax.annotation.Nullable;
import net.mcreator.man.procedures.LookProcedure;
import net.mcreator.man.procedures.ManfromthefogOnEntityTickUpdate2Procedure;
import net.mcreator.man.procedures.MftfhangNaturalEntitySpawningConditionProcedure;
import net.mcreator.man.procedures.MftfhangOnEntityTickUpdateProcedure;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 凝视触发防穿墙、观察态近身消失与倒吊雾中人刷新/行为修复集合。
 */
public final class LookAndStalkProceduresMixin {
    private LookAndStalkProceduresMixin() {
    }

    /**
     * 修复凝视射线 303 次每 tick 风暴、隔墙触发仇恨、专服崩溃与 Optional.orElse(null) 空指针。
     */
    @Mixin(value = LookProcedure.class, remap = false)
    public static abstract class LookProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$handlePlayerLook(
                @Nullable Event event,
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isCombatEnabled()) {
                return;
            }
            MftfProcedureHelper.handlePlayerLookAtMan(world, entity);
            ci.cancel();
        }
    }

    /**
     * 修复观察态雾中人近身消失中的专服崩溃、旁观者误触发、双端叠音与背景实体白扫问题。
     */
    @Mixin(value = ManfromthefogOnEntityTickUpdate2Procedure.class, remap = false)
    public static abstract class ManfromthefogVanishProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$tickStalkerVanish(
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isCombatEnabled()) {
                return;
            }
            MftfProcedureHelper.tickStalkerVanish(world, entity);
            ci.cancel();
        }
    }

    /**
     * 修复倒吊雾中人自然刷新条件中的 X/Z 坐标颠倒、WorldGenRegion 白天绕过、全维度乱刷与高频重扫。
     */
    @Mixin(value = MftfhangNaturalEntitySpawningConditionProcedure.class, remap = false)
    public static abstract class MftfhangSpawnConditionProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDD)Z",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$checkMftfhangSpawn(
                LevelAccessor world,
                double x,
                double y,
                double z,
                CallbackInfoReturnable<Boolean> cir
        ) {
            if (!MftfBugFixConfig.isSpawningEnabled()) {
                return;
            }
            cir.setReturnValue(MftfProcedureHelper.canMftfhangSpawnNaturally(world, x, y, z));
        }
    }

    /**
     * 修复倒吊雾中人在下界无限漂浮、每 tick 药水包风暴、专服崩溃与变身后继续执行问题。
     */
    @Mixin(value = MftfhangOnEntityTickUpdateProcedure.class, remap = false)
    public static abstract class MftfhangTickProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$tickMftfhang(
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isSpawningEnabled() && !MftfBugFixConfig.isCombatEnabled()) {
                return;
            }
            MftfProcedureHelper.tickMftfhang(world, entity);
            ci.cancel();
        }
    }
}
