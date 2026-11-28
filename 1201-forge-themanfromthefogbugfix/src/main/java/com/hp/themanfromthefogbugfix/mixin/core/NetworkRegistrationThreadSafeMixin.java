package com.hp.themanfromthefogbugfix.mixin.core;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBlockAndNetHelper;
import net.mcreator.man.network.CassetteRecorderGuiButtonMessage;
import net.mcreator.man.network.CassetteRecorderGuiSlotMessage;
import net.mcreator.man.network.ManModVariables;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 将原模组 3 处并行 FMLCommonSetupEvent 中的裸网络消息注册统一迁入 enqueueWork 并加锁串行化。
 */
public final class NetworkRegistrationThreadSafeMixin {
    private NetworkRegistrationThreadSafeMixin() {
    }

    @Mixin(value = ManModVariables.class, remap = false)
    public abstract static class ManModVariablesInitMixin {
        @Inject(
                method = "init(Lnet/minecraftforge/fml/event/lifecycle/FMLCommonSetupEvent;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$enqueueVariablesMessages(FMLCommonSetupEvent event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            MftfBlockAndNetHelper.registerManModVariablesMessages(event);
            ci.cancel();
        }
    }

    @Mixin(value = CassetteRecorderGuiButtonMessage.class, remap = false)
    public abstract static class CassetteButtonInitMixin {
        @Inject(
                method = "registerMessage(Lnet/minecraftforge/fml/event/lifecycle/FMLCommonSetupEvent;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$enqueueButtonMessage(FMLCommonSetupEvent event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            MftfBlockAndNetHelper.registerCassetteButtonMessage(event);
            ci.cancel();
        }
    }

    @Mixin(value = CassetteRecorderGuiSlotMessage.class, remap = false)
    public abstract static class CassetteSlotInitMixin {
        @Inject(
                method = "registerMessage(Lnet/minecraftforge/fml/event/lifecycle/FMLCommonSetupEvent;)V",
                at = @At("HEAD"),
                cancellable = true
        )
        private static void mftfbugfix$enqueueSlotMessage(FMLCommonSetupEvent event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isCoreEnabled()) {
                return;
            }
            MftfBlockAndNetHelper.registerCassetteSlotMessage(event);
            ci.cancel();
        }
    }
}
