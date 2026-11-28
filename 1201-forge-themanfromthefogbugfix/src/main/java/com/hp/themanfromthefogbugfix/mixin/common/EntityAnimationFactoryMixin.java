package com.hp.themanfromthefogbugfix.mixin.common;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.mcreator.man.entity.ManaggresiveEntity;
import net.mcreator.man.entity.ManfromthefogEntity;
import net.mcreator.man.entity.ManfromthefogbackEntity;
import net.mcreator.man.entity.MftfhangEntity;
import net.mcreator.man.init.EntityAnimationFactory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.animatable.GeoEntity;

/**
 * 修复双端 EntityAnimationFactory#onEntityTick（MCR-38）：
 * 1. 首行以 instanceof GeoEntity 快速过滤全服无关生物，并将 4 个独立 if 改为 else if 短路链；
 * 2. 客户端侧立即消费并归位同步动画名；服务端侧保留至少 2 tick 待同步发包后再复位 "undefined"，
 *    防止 jumpscare 等一次性动画在同步至客户端前被服务端同 tick 吞掉。
 */
@Mixin(value = EntityAnimationFactory.class, remap = false)
public abstract class EntityAnimationFactoryMixin {

    /** 记录服务端实体最近观测到的非默认同步动画名，延迟 2 tick 复位避免同 tick 吞动画 */
    @Unique
    private static final Map<LivingEntity, String> MFTF_SERVER_LAST_ANIM =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** 记录服务端实体首次观测到当前动画名时的实体刻度 */
    @Unique
    private static final Map<LivingEntity, Integer> MFTF_SERVER_FIRST_TICK =
            Collections.synchronizedMap(new WeakHashMap<>());

    @Inject(method = "onEntityTick", at = @At("HEAD"), cancellable = true)
    private static void mftf$optimizeEntityAnimationTick(LivingEvent.LivingTickEvent event, CallbackInfo ci) {
        if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
            return;
        }
        ci.cancel();
        if (event == null) {
            return;
        }
        LivingEntity entity = event.getEntity();
        // 首行快速过滤全服绝大部分非 GeoEntity 生物
        if (!(entity instanceof GeoEntity)) {
            return;
        }

        String synced;
        if (entity instanceof ManaggresiveEntity syncable) {
            synced = syncable.getSyncedAnimation();
        } else if (entity instanceof ManfromthefogEntity syncable) {
            synced = syncable.getSyncedAnimation();
        } else if (entity instanceof ManfromthefogbackEntity syncable) {
            synced = syncable.getSyncedAnimation();
        } else if (entity instanceof MftfhangEntity syncable) {
            synced = syncable.getSyncedAnimation();
        } else {
            return;
        }

        if (synced == null || "undefined".equals(synced)) {
            if (!entity.level().isClientSide() && !MFTF_SERVER_LAST_ANIM.isEmpty()) {
                MFTF_SERVER_LAST_ANIM.remove(entity);
                MFTF_SERVER_FIRST_TICK.remove(entity);
            }
            return;
        }

        if (entity.level().isClientSide()) {
            // 客户端侧直接消费动画并归位，避免同一一次性动画反复触发
            mftf$consumeAndResetAnimation(entity, synced);
        } else {
            // 服务端侧保留至少 2 tick 供实体同步数据包发出后再归位，防止联机与单机吞动画
            int nowTick = entity.tickCount;
            String prevAnim = MFTF_SERVER_LAST_ANIM.get(entity);
            Integer firstTick = MFTF_SERVER_FIRST_TICK.get(entity);
            if (firstTick == null || !synced.equals(prevAnim)) {
                MFTF_SERVER_LAST_ANIM.put(entity, synced);
                MFTF_SERVER_FIRST_TICK.put(entity, nowTick);
            } else if (nowTick - firstTick >= 2 || nowTick < firstTick) {
                mftf$consumeAndResetAnimation(entity, synced);
                MFTF_SERVER_LAST_ANIM.remove(entity);
                MFTF_SERVER_FIRST_TICK.remove(entity);
            }
        }
    }

    @Unique
    private static void mftf$consumeAndResetAnimation(LivingEntity entity, String animation) {
        if (entity instanceof ManaggresiveEntity syncable) {
            syncable.setAnimation("undefined");
            syncable.animationprocedure = animation;
        } else if (entity instanceof ManfromthefogEntity syncable) {
            syncable.setAnimation("undefined");
            syncable.animationprocedure = animation;
        } else if (entity instanceof ManfromthefogbackEntity syncable) {
            syncable.setAnimation("undefined");
            syncable.animationprocedure = animation;
        } else if (entity instanceof MftfhangEntity syncable) {
            syncable.setAnimation("undefined");
            syncable.animationprocedure = animation;
        }
    }
}
