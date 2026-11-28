package com.hp.themanfromthefogbugfix.mixin.procedure;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBugFixHelper;
import com.hp.themanfromthefogbugfix.helper.MftfProcedureHelper;
import javax.annotation.Nullable;
import net.mcreator.man.entity.ManaggresiveEntity;
import net.mcreator.man.procedures.JumpscareDisplayOverlayIngameProcedure;
import net.mcreator.man.procedures.JumpscareoverlaycommandProcedure;
import net.mcreator.man.procedures.JumpscareoverlayingameProcedure;
import net.mcreator.man.procedures.KilledManProcedure;
import net.mcreator.man.procedures.NosleepProcedure;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 死亡跳杀与眼泪献祭免死、跳杀覆盖层状态、调试指令、击杀进度与在场禁睡修复集合。
 */
public final class JumpscareAndDeathProceduresMixin {
    private JumpscareAndDeathProceduresMixin() {
    }

    /**
     * 修复死亡事件中的 Optional.orElse(null) 崩溃、跳杀与免死顺序颠倒、吞整组眼泪、全服跳杀串扰与指令刷屏。
     */
    @Mixin(value = JumpscareDisplayOverlayIngameProcedure.class, remap = false)
    public static abstract class JumpscareDeathProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$handleDeathAndSacrifice(
                @Nullable Event event,
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                Entity sourceentity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isCombatEnabled()) {
                return;
            }
            MftfProcedureHelper.handlePlayerDeathByMan(event, world, x, y, z, entity, sourceentity);
            ci.cancel();
        }
    }

    /**
     * 取消每玩家每 tick 递减全服跳杀变量与同步风暴，并将覆盖层显示条件改为纯只读查询。
     */
    @Mixin(value = JumpscareoverlayingameProcedure.class, remap = false)
    public static abstract class JumpscareOverlayTickMixin {
        @Inject(
                method = "onPlayerTick(Lnet/minecraftforge/event/TickEvent$PlayerTickEvent;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$cancelGlobalOverlayTick(TickEvent.PlayerTickEvent event, CallbackInfo ci) {
            if (MftfBugFixConfig.isCombatEnabled()) {
                ci.cancel();
            }
        }

        @Inject(
                method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;)Z",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$readOnlyOverlayState(
                @Nullable Event event,
                LevelAccessor world,
                CallbackInfoReturnable<Boolean> cir
        ) {
            if (!MftfBugFixConfig.isCombatEnabled()) {
                return;
            }
            cir.setReturnValue(MftfProcedureHelper.queryJumpscareOverlayReadOnly(world));
        }
    }

    /**
     * 修复 /man debug jumpscare_screen 指令，改用独立 S2C 跳杀同步包。
     */
    @Mixin(value = JumpscareoverlaycommandProcedure.class, remap = false)
    public static abstract class JumpscareCommandMixin {
        @Inject(
                method = "execute(Lnet/minecraft/world/level/LevelAccessor;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$triggerJumpscarePacket(LevelAccessor world, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCombatEnabled()) {
                return;
            }
            MftfProcedureHelper.triggerJumpscareCommand(world);
            ci.cancel();
        }
    }

    /**
     * 修复击杀雾中人进度缺失判空及远程/多人围攻漏发成就问题。
     */
    @Mixin(value = KilledManProcedure.class, remap = false)
    public static abstract class KilledManProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$grantKillAdvancementSafely(
                @Nullable Event event,
                LevelAccessor world,
                double x,
                double y,
                double z,
                Entity entity,
                Entity sourceentity,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isCombatEnabled()) {
                return;
            }
            if (entity instanceof ManaggresiveEntity && sourceentity instanceof ServerPlayer killer) {
                MftfBugFixHelper.grantAdvancementSafely(killer, MftfProcedureHelper.ADV_KILL);
            }
            ci.cancel();
        }
    }

    /**
     * 修复在场禁睡双端伤害、硬编码文本与创造模式刷屏问题。
     */
    @Mixin(value = NosleepProcedure.class, remap = false)
    public static abstract class NosleepProcedureMixin {
        @Inject(
                method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$handleNoSleep(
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
            MftfProcedureHelper.handleNoSleepTick(world, entity);
            ci.cancel();
        }
    }
}
