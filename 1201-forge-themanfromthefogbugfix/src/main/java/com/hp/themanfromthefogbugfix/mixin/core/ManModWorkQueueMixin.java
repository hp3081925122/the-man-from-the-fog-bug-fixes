package com.hp.themanfromthefogbugfix.mixin.core;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfBugFixHelper;
import java.util.AbstractMap.SimpleEntry;
import java.util.Collection;
import net.mcreator.man.ManMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.util.thread.SidedThreadGroups;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 修复 ManMod 延迟队列的零/负延迟泄漏、O(N*M) 移除、单任务异常中断与停服残留问题。
 */
@Mixin(value = ManMod.class, remap = false)
public abstract class ManModWorkQueueMixin {
    @Shadow
    @Final
    private static Collection<SimpleEntry<Runnable, Integer>> workQueue;

    @Inject(method = "queueServerWork", at = @At("HEAD"), cancellable = true)
    private static void mftfbugfix$queueServerWork(int tick, Runnable action, CallbackInfo ci) {
        if (!MftfBugFixConfig.isCoreEnabled()) {
            return;
        }
        MftfBugFixHelper.registerWorkQueue(workQueue);
        if (action == null) {
            ci.cancel();
            return;
        }
        if (tick <= 0) {
            if (Thread.currentThread().getThreadGroup() == SidedThreadGroups.SERVER) {
                workQueue.add(new SimpleEntry<>(action, 1));
            }
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mftfbugfix$tick(TickEvent.ServerTickEvent event, CallbackInfo ci) {
        if (!MftfBugFixConfig.isCoreEnabled()) {
            return;
        }
        MftfBugFixHelper.registerWorkQueue(workQueue);
        if (event != null && event.phase == TickEvent.Phase.END) {
            MftfBugFixHelper.tickWorkQueueSafely(workQueue);
        }
        ci.cancel();
    }
}
