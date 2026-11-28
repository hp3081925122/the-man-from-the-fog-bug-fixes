package com.hp.themanfromthefogbugfix.mixin.core;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBlockAndNetHelper;
import net.mcreator.man.command.TimerCommand;
import net.minecraftforge.event.RegisterCommandsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 修复 /man 全部 4 条子命令始终返回 0（失败）导致条件命令方块与 execute store success 误判的问题。
 */
@Mixin(value = TimerCommand.class, remap = false)
public abstract class TimerCommandReturnMixin {
    @Inject(method = "registerCommand", at = @At("HEAD"), cancellable = true)
    private static void mftfbugfix$registerCommandsWithSuccessReturn(RegisterCommandsEvent event, CallbackInfo ci) {
        if (!MftfBugFixConfig.isCoreEnabled()) {
            return;
        }
        MftfBlockAndNetHelper.registerManCommands(event);
        ci.cancel();
    }
}
