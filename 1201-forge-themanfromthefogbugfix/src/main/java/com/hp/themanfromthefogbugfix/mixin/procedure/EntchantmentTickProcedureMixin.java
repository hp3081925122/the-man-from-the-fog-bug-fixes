package com.hp.themanfromthefogbugfix.mixin.procedure;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfProcedureHelper;
import javax.annotation.Nullable;
import net.mcreator.man.procedures.EntchantmentTickProcedure;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 修复雾速附魔每 tick 双端覆写玩家基础移速属性的问题（MCR-26），改用服务端瞬态属性修饰符。
 */
@Mixin(value = EntchantmentTickProcedure.class, remap = false)
public abstract class EntchantmentTickProcedureMixin {
    @Inject(
            method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void mftfbugfix$useTransientModifier(@Nullable Event event, Entity entity, CallbackInfo ci) {
        if (!MftfBugFixConfig.isCombatEnabled()) {
            return;
        }
        MftfProcedureHelper.handleFogSpeedTick(entity);
        ci.cancel();
    }
}
