package com.hp.themanfromthefogbugfix.mixin.entity;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfEntityHelper;
import net.mcreator.man.configuration.ManconfigConfiguration;
import net.mcreator.man.entity.ManaggresiveEntity;
import net.mcreator.man.entity.ManfromthefogEntity;
import net.mcreator.man.entity.ManfromthefogbackEntity;
import net.mcreator.man.entity.MftfhangEntity;
import net.mcreator.man.init.ManModEntities;
import net.mcreator.man.procedures.MftfhangNaturalEntitySpawningConditionProcedure;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;

/**
 * 集中修复 The Man From The Fog 全部 4 个实体的公共缺陷与单体缺陷：
 * 1. FourEntitiesTickDeathAndRefreshMixin：修复 tickDeath 双倍经验/漏发死亡烟雾/客户端早删、跳过 baseTick 每 tick 冗余 refreshDimensions、缓存受击与死亡音效；
 * 2. ManaggresiveEntityFixMixin：站立/钻洞动态碰撞箱、战利品表接管掉落、收敛 FOLLOW_RANGE、零分配动画与优先级修复；
 * 3. StalkerEntitiesFixMixin：清理 4 个重复 LookAtPlayerGoal、修复引用不存在的 attack 动画；
 * 4. ManfromthefogbackSoundFixMixin：消除不存在的 man:lurk 环境音查表；
 * 5. MftfhangEntityFixMixin：零分配动画常量与兼容 WorldGenRegion 的严格刷怪规则。
 */
public final class ManEntitiesCommonFixMixin {

    private ManEntitiesCommonFixMixin() {
    }

    /**
     * 4 个雾中人实体公共修复（MCR-20）：
     * - tickDeath 恢复原版 1.20.1 行为（去重经验掉落、补发 60 号死亡烟雾广播、仅服务端销毁）；
     * - baseTick 窗口内拦截无意义每 tick refreshDimensions，仅在首次初始化或姿态/钻洞状态/碰撞箱配置变更时放行一次；
     * - 直接返回原版 SoundEvents 常量，避免每次受击/死亡构造 ResourceLocation 查注册表。
     */
    @Mixin({
            ManaggresiveEntity.class,
            ManfromthefogEntity.class,
            ManfromthefogbackEntity.class,
            MftfhangEntity.class
    })
    public abstract static class FourEntitiesTickDeathAndRefreshMixin extends Monster {

        @Unique
        private boolean mftf$inBaseTick;

        @Unique
        private boolean mftf$dimInitialized;

        @Unique
        private Pose mftf$lastPose;

        @Unique
        private boolean mftf$lastCrawling;

        @Unique
        private boolean mftf$lastHitboxEnabled;

        protected FourEntitiesTickDeathAndRefreshMixin(EntityType<? extends Monster> entityType, Level level) {
            super(entityType, level);
        }

        @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
        private void mftf$fixTickDeath(CallbackInfo ci) {
            if (!MftfBugFixConfig.isEntitiesEnabled()) {
                return;
            }
            this.deathTime++;
            if (this.deathTime >= 20 && !this.level().isClientSide() && !this.isRemoved()) {
                this.level().broadcastEntityEvent(this, (byte) 60);
                this.remove(Entity.RemovalReason.KILLED);
            }
            ci.cancel();
        }

        @Inject(method = "baseTick", at = @At("HEAD"))
        private void mftf$enterBaseTick(CallbackInfo ci) {
            this.mftf$inBaseTick = true;
        }

        @Inject(method = "baseTick", at = @At("RETURN"))
        private void mftf$exitBaseTick(CallbackInfo ci) {
            this.mftf$inBaseTick = false;
        }

        @Override
        public void refreshDimensions() {
            if (this.mftf$inBaseTick && MftfBugFixConfig.isEntitiesEnabled()) {
                Pose pose = this.getPose();
                boolean crawling = this.isShiftKeyDown();
                boolean hitboxEnabled = MftfBugFixConfig.isFixAggressiveHitboxEnabled();
                if (this.mftf$dimInitialized
                        && this.mftf$lastPose == pose
                        && this.mftf$lastCrawling == crawling
                        && this.mftf$lastHitboxEnabled == hitboxEnabled) {
                    return;
                }
                this.mftf$dimInitialized = true;
                this.mftf$lastPose = pose;
                this.mftf$lastCrawling = crawling;
                this.mftf$lastHitboxEnabled = hitboxEnabled;
            }
            super.refreshDimensions();
        }

        @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
        private void mftf$useCachedHurtSound(DamageSource ds, CallbackInfoReturnable<SoundEvent> cir) {
            if (MftfBugFixConfig.isEntitiesEnabled()) {
                cir.setReturnValue(SoundEvents.GENERIC_HURT);
            }
        }

        @Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
        private void mftf$useCachedDeathSound(CallbackInfoReturnable<SoundEvent> cir) {
            if (MftfBugFixConfig.isEntitiesEnabled()) {
                cir.setReturnValue(SoundEvents.GENERIC_DEATH);
            }
        }
    }

    /**
     * 攻击态雾中人（ManaggresiveEntity）专项修复：
     * - 站立 0.6x2.8 / 钻 1 格矮洞 0.5x0.9 动态碰撞箱切换；
     * - 取消硬编码雾中人之泪掉落（保留父类装备掉落），改由标准 JSON 实体战利品表掉落（MCR-40）；
     * - 按配置上限收敛 FOLLOW_RANGE，防止 200 格大半径寻路卡顿（MCR-17）；
     * - 使用预分配 RawAnimation 静态常量并修正爬墙/钻洞/游泳动画优先级。
     */
    @Mixin(ManaggresiveEntity.class)
    public abstract static class ManaggresiveEntityFixMixin extends Monster {

        @Shadow(remap = false)
        public String animationprocedure;

        protected ManaggresiveEntityFixMixin(EntityType<? extends Monster> entityType, Level level) {
            super(entityType, level);
        }

        @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
        private void mftf$dynamicAggressiveDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
            if (!MftfBugFixConfig.isFixAggressiveHitboxEnabled()) {
                // 配置关闭碰撞箱修复时回退原版 0.5x0.9 尺寸，避免被注册期默认站立尺寸锁死
                cir.setReturnValue(MftfEntityHelper.AGGRO_CRAWLING);
                return;
            }
            cir.setReturnValue(this.isShiftKeyDown() ? MftfEntityHelper.AGGRO_CRAWLING : MftfEntityHelper.AGGRO_STANDING);
        }

        @Inject(method = "dropCustomDeathLoot", at = @At("HEAD"), cancellable = true)
        private void mftf$deferTearDropToLootTable(DamageSource source, int looting, boolean recentlyHitIn, CallbackInfo ci) {
            if (MftfBugFixConfig.isEntitiesEnabled()) {
                // 保留父类装备掉落逻辑，取消硬编码雾中人之泪掉落交由标准实体战利品表处理
                super.dropCustomDeathLoot(source, looting, recentlyHitIn);
                ci.cancel();
            }
        }

        @Inject(method = "createAttributes", at = @At("RETURN"), remap = false)
        private static void mftf$clampAggressiveFollowRange(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
            if (!MftfBugFixConfig.isEntitiesEnabled()) {
                return;
            }
            AttributeSupplier.Builder builder = cir.getReturnValue();
            if (builder != null) {
                int cap = Math.min(200, Math.max(16, MftfBugFixConfig.getAggressiveFollowRangeCap()));
                if (cap < 200) {
                    builder.add(Attributes.FOLLOW_RANGE, cap);
                }
            }
        }

        @Inject(method = "movementPredicate", at = @At("HEAD"), cancellable = true, remap = false)
        private void mftf$optimizeAggressiveMovementAnimation(AnimationState<?> event, CallbackInfoReturnable<PlayState> cir) {
            if (!MftfBugFixConfig.isEntitiesEnabled()) {
                return;
            }
            if (!"empty".equals(this.animationprocedure)) {
                cir.setReturnValue(PlayState.STOP);
                return;
            }
            // 特殊姿态（爬墙/钻洞爬行/游泳）优先于普通行走，避免非激怒钻洞播错动画
            if (this.isSprinting()) {
                cir.setReturnValue(event.setAndContinue(MftfEntityHelper.ANIM_CLIMB));
            } else if (this.isShiftKeyDown()) {
                cir.setReturnValue(event.setAndContinue(MftfEntityHelper.ANIM_CRAWL));
            } else if (this.isInWaterOrBubble()) {
                cir.setReturnValue(event.setAndContinue(MftfEntityHelper.ANIM_SWIM));
            } else if (event.isMoving()
                    || event.getLimbSwingAmount() <= -0.15F
                    || event.getLimbSwingAmount() >= 0.15F) {
                cir.setReturnValue(event.setAndContinue(MftfEntityHelper.ANIM_CRAWL_2));
            } else {
                cir.setReturnValue(event.setAndContinue(MftfEntityHelper.ANIM_STARE));
            }
        }
    }

    /**
     * 观察态雾中人双变体（ManfromthefogEntity / ManfromthefogbackEntity）专项修复：
     * - 清理 4 个完全重复的 200 格 LookAtPlayerGoal，仅保留 1 个 128 格标准 LookAtPlayerGoal；
     * - 修复 movementPredicate 引用不存在的 attack 动画，改用静态预分配常量消除每帧堆分配。
     */
    @Mixin({ManfromthefogEntity.class, ManfromthefogbackEntity.class})
    public abstract static class StalkerEntitiesFixMixin extends Monster {

        @Shadow(remap = false)
        public String animationprocedure;

        protected StalkerEntitiesFixMixin(EntityType<? extends Monster> entityType, Level level) {
            super(entityType, level);
        }

        @Inject(method = "registerGoals", at = @At("HEAD"), cancellable = true)
        private void mftf$deduplicateStalkerGoals(CallbackInfo ci) {
            if (!MftfBugFixConfig.isEntitiesEnabled()) {
                return;
            }
            super.registerGoals();
            this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 128.0F));
            ci.cancel();
        }

        @Inject(method = "movementPredicate", at = @At("HEAD"), cancellable = true, remap = false)
        private void mftf$fixMissingAttackAnimation(AnimationState<?> event, CallbackInfoReturnable<PlayState> cir) {
            if (!MftfBugFixConfig.isEntitiesEnabled()) {
                return;
            }
            if (!"empty".equals(this.animationprocedure)) {
                cir.setReturnValue(PlayState.STOP);
                return;
            }
            cir.setReturnValue(this.isAggressive() && event.isMoving()
                    ? event.setAndContinue(MftfEntityHelper.ANIM_CRAWL_2)
                    : event.setAndContinue(MftfEntityHelper.ANIM_STARE));
        }
    }

    /**
     * 背面观察态雾中人（ManfromthefogbackEntity）环境音修复：
     * 消除每次环境音轮询构造 ResourceLocation 查询不存在的 man:lurk 音效。
     */
    @Mixin(ManfromthefogbackEntity.class)
    public abstract static class ManfromthefogbackSoundFixMixin {

        @Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
        private void mftf$skipMissingLurkSound(CallbackInfoReturnable<SoundEvent> cir) {
            if (MftfBugFixConfig.isEntitiesEnabled()) {
                cir.setReturnValue(null);
            }
        }
    }

    /**
     * 倒吊雾中人（MftfhangEntity）专项修复：
     * - movementPredicate 使用预分配静态 ANIM_HANG 常量；
     * - 重写 init() 中的 SpawnPlacements（MCR-15），严格校验总刷怪开关、和平模式、非区块生成阶段、
     *   主世界维度、夜间、原版敌对黑暗光照、合法表面及倒吊刷怪条件，兼容 WorldGenRegion。
     */
    @Mixin(MftfhangEntity.class)
    public abstract static class MftfhangEntityFixMixin {

        @Shadow(remap = false)
        public String animationprocedure;

        @Inject(method = "movementPredicate", at = @At("HEAD"), cancellable = true, remap = false)
        private void mftf$optimizeHangMovementAnimation(AnimationState<?> event, CallbackInfoReturnable<PlayState> cir) {
            if (!MftfBugFixConfig.isEntitiesEnabled()) {
                return;
            }
            if ("empty".equals(this.animationprocedure)) {
                cir.setReturnValue(event.setAndContinue(MftfEntityHelper.ANIM_HANG));
            } else {
                cir.setReturnValue(PlayState.STOP);
            }
        }

        @Inject(method = "init", at = @At("HEAD"), cancellable = true, remap = false)
        private static void mftf$fixHangSpawnPlacement(CallbackInfo ci) {
            if (!MftfBugFixConfig.isSpawningEnabled()) {
                return;
            }
            ci.cancel();
            SpawnPlacements.register(
                    ManModEntities.MFTFHANG.get(),
                    SpawnPlacements.Type.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (entityType, world, reason, pos, random) -> {
                        if (!MftfBugFixConfig.isSpawningEnabled()) {
                            return MftfhangNaturalEntitySpawningConditionProcedure.execute(world, pos.getX(), pos.getY(), pos.getZ());
                        }
                        if (!Boolean.TRUE.equals(ManconfigConfiguration.ENABLE_SPAWNING.get())) {
                            return false;
                        }
                        if (world.getDifficulty() == Difficulty.PEACEFUL) {
                            return false;
                        }
                        // 区块生成期无附近玩家，直接跳过避免在 WorldGenRegion 上跨区块搜索实体
                        if (reason == MobSpawnType.CHUNK_GENERATION) {
                            return false;
                        }
                        // 通过 ServerLevelAccessor#getLevel 统一取真实维度与昼夜，兼容 WorldGenRegion 与 ServerLevel
                        ServerLevel serverLevel = world.getLevel();
                        if (serverLevel == null || serverLevel.dimension() != Level.OVERWORLD || serverLevel.isDay()) {
                            return false;
                        }
                        if (!Monster.isDarkEnoughToSpawn(world, pos, random)) {
                            return false;
                        }
                        if (!Mob.checkMobSpawnRules(entityType, world, reason, pos, random)) {
                            return false;
                        }
                        return MftfhangNaturalEntitySpawningConditionProcedure.execute(world, pos.getX(), pos.getY(), pos.getZ());
                    }
            );
        }
    }
}
