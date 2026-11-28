package com.hp.themanfromthefogbugfix.helper;

import com.hp.themanfromthefogbugfix.client.MftfClientHelper;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.mcreator.man.configuration.ManconfigConfiguration;
import net.mcreator.man.entity.ManaggresiveEntity;
import net.mcreator.man.entity.ManfromthefogEntity;
import net.mcreator.man.entity.ManfromthefogbackEntity;
import net.mcreator.man.entity.MftfhangEntity;
import net.mcreator.man.init.ManModEnchantments;
import net.mcreator.man.init.ManModEntities;
import net.mcreator.man.init.ManModItems;
import net.mcreator.man.init.ManModSounds;
import net.mcreator.man.network.ManModVariables;
import net.mcreator.man.world.inventory.CassetteRecorderGuiMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * 位于 mixin 包外的过程修复逻辑助手，集中承载全部活跃 procedures/ 的服务端权威实现与预分配常量，
 * 避免在 mixin 包内声明静态常量或暴露跨包工具类引发类加载异常。
 */
public final class MftfProcedureHelper {
    // 预分配模组扩展方块标签，消除高频构造开销
    public static final TagKey<Block> TAG_FORGE_DOORS = BlockTags.create(new ResourceLocation("forge", "doors"));
    public static final TagKey<Block> TAG_FORGE_FENCES = BlockTags.create(new ResourceLocation("forge", "fences"));

    // 预分配进度标识符，配合 MftfBugFixHelper.grantAdvancementSafely 防止 MCR-31 崩溃
    public static final ResourceLocation ADV_KILL = new ResourceLocation("man", "kill");
    public static final ResourceLocation ADV_FOG_SPEED = new ResourceLocation("man", "fog_speed_advancement");
    public static final ResourceLocation ADV_FOG_PROTECTION = new ResourceLocation("man", "fog_protection_a_dvancement");

    // 保留原模组官方外部链接
    private static final String URL_KOFI = "https://ko-fi.com/mproductions";
    private static final String URL_CASSETTE_VIDEO = "https://youtu.be/xRFD7WI4N44?si=j_kIveexgHe7AaLU";

    private MftfProcedureHelper() {
    }

    /**
     * 服务端使用瞬态属性修饰符维护雾速附魔加成，根治原版每 tick 覆写基础移速的问题。
     */
    public static void handleFogSpeedTick(Entity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        if (entity instanceof Player player) {
            ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
            boolean hasFogSpeed = EnchantmentHelper.getItemEnchantmentLevel(ManModEnchantments.FOGSPEED.get(), feet) > 0;
            MftfBugFixHelper.updateFogSpeedModifier(player, hasFogSpeed);
        }
    }

    /**
     * 攻击态雾中人（ManaggresiveEntity）初次生成初始化：
     * 仅在服务端首次生成时通过幂等锁执行一次，杜绝双雷、三倍爆音与重载刷新追逐时限。
     */
    public static void initManAggressiveOnSpawn(LevelAccessor world, double x, double y, double z, Entity entity) {
        ServerLevel serverLevel = resolveServerLevel(world);
        if (serverLevel == null || !(entity instanceof ManaggresiveEntity) || entity.isRemoved()) {
            return;
        }
        CompoundTag data = entity.getPersistentData();
        if (data.getBoolean(MftfBugFixHelper.TAG_INIT_DONE)) {
            return;
        }
        data.putBoolean(MftfBugFixHelper.TAG_INIT_DONE, true);

        MftfBugFixHelper.spawnVisualLightning(serverLevel, x, y, z);

        double rawMin = ManconfigConfiguration.MIN_CHASE_DURATION.get();
        double rawMax = ManconfigConfiguration.MAX_CHASE_DURATION.get();
        double minDur = Math.max(20.0D, Math.min(rawMin, rawMax));
        double maxDur = Math.max(minDur, Math.max(rawMin, rawMax));
        double deadline = Mth.nextDouble(serverLevel.getRandom(), minDur, maxDur);
        data.putDouble("deadline", deadline);
        data.putBoolean("ready", true);

        BlockPos pos = BlockPos.containing(x, y, z);
        serverLevel.playSound(null, pos, ManModSounds.LOOK.get(), SoundSource.HOSTILE, 3.0F, 1.0F);
        serverLevel.playSound(null, pos, ManModSounds.LOOP.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
    }

    /**
     * 攻击态雾中人服务端权威主循环，集中修复跨维拆主世界、负硬度挖穿基岩、裸 stopsound、
     * 攀爬指令与延迟队列风暴、每 tick 几十次重复射线、双端自减同步风暴等全部 14 项问题。
     */
    public static void tickManAggressive(LevelAccessor world, Entity entity) {
        if (!(world instanceof ServerLevel serverLevel) || entity == null || entity.isRemoved()) {
            return;
        }

        CompoundTag data = entity.getPersistentData();

        // 每 105 tick 续播追逐音乐，使用 >= 防止跳过精确值
        double loopTimer = data.getDouble("loop_timer") + 1.0D;
        if (loopTimer >= 105.0D) {
            serverLevel.playSound(null, entity.blockPosition(), ManModSounds.LOOP.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
            loopTimer = 0.0D;
        }
        data.putDouble("loop_timer", loopTimer);

        // 防止被船或矿车困住
        if (entity.isPassenger()) {
            entity.stopRiding();
        }

        // 水中高速浮游：节流刷新海豚的恩惠并限制垂直上升速度避免深水弹射
        BlockPos waterCheckPos = BlockPos.containing(entity.getX(), entity.getY() + 0.2D, entity.getZ());
        if (entity.isInWater() || serverLevel.getFluidState(waterCheckPos).is(FluidTags.WATER)) {
            entity.fallDistance = 0.0F;
            if (entity instanceof LivingEntity living) {
                MobEffectInstance existing = living.getEffect(MobEffects.DOLPHINS_GRACE);
                if (existing == null || existing.getDuration() <= 10) {
                    living.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 40, 1, false, false));
                }
            }
            Vec3 vel = entity.getDeltaMovement();
            double nextVy = vel.y < 0.0D ? 0.03D : Math.min(0.18D, vel.y + 0.03D);
            entity.setDeltaMovement(vel.x, nextVy, vel.z);
        }

        Mob mob = entity instanceof Mob m ? m : null;
        LivingEntity target = mob != null ? mob.getTarget() : null;
        if (target != null && !target.isAlive()) {
            target = null;
        }

        ManaggresiveEntity aggro = entity instanceof ManaggresiveEntity a ? a : null;
        int breakTimer = aggro != null ? aggro.getEntityData().get(ManaggresiveEntity.DATA_BreakTimer) : 0;
        boolean brokeBlockThisTick = false;

        if (target != null) {
            // 保留追逐时朝向目标的额外推力
            Vec3 vel = entity.getDeltaMovement();
            double vx = vel.x;
            double vz = vel.z;
            if (entity.getX() < target.getX()) {
                vx += 0.03D;
            } else if (entity.getX() > target.getX()) {
                vx -= 0.03D;
            }
            if (entity.getZ() < target.getZ()) {
                vz += 0.03D;
            } else if (entity.getZ() > target.getZ()) {
                vz -= 0.03D;
            }
            entity.setDeltaMovement(vx, vel.y, vz);

            Vec3 eyePos = entity.getEyePosition(1.0F);
            Vec3 lookVec = entity.getViewVector(1.0F);

            // 攀墙机制：移除每 tick 队列轰炸与错误选择器 tp 指令，改用原生视线控制
            if (Boolean.TRUE.equals(ManconfigConfiguration.CLIMBING.get())) {
                BlockHitResult climbHit = serverLevel.clip(new ClipContext(
                        eyePos,
                        eyePos.add(lookVec.scale(1.0D)),
                        ClipContext.Block.OUTLINE,
                        ClipContext.Fluid.NONE,
                        entity
                ));
                boolean frontSolid = climbHit.getType() == HitResult.Type.BLOCK
                        && serverLevel.getBlockState(climbHit.getBlockPos()).canOcclude();
                if (frontSolid && target.getY() >= entity.getY() + 3.0D) {
                    entity.setDeltaMovement(0.0D, 0.75D, 0.0D);
                    entity.setSprinting(true);
                    mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
                } else {
                    entity.setSprinting(false);
                }
            }

            // 追逐模式拆方块：仅操作当前维度，统一 2.5 格单次射线，严格防护基岩/容器/游戏规则
            if (Boolean.TRUE.equals(ManconfigConfiguration.BREAK_BLOCKS.get()) && breakTimer <= 0) {
                BlockHitResult breakHit = serverLevel.clip(new ClipContext(
                        eyePos,
                        eyePos.add(lookVec.scale(2.5D)),
                        ClipContext.Block.OUTLINE,
                        ClipContext.Fluid.NONE,
                        entity
                ));
                if (breakHit.getType() == HitResult.Type.BLOCK) {
                    BlockPos hitPos = breakHit.getBlockPos();
                    BlockState hitState = serverLevel.getBlockState(hitPos);
                    boolean isExtraSpecialTag = hitState.is(TAG_FORGE_DOORS)
                            || hitState.is(BlockTags.FENCES)
                            || hitState.is(TAG_FORGE_FENCES);
                    boolean targetUnderRoof = target.getY() + 2.0D
                            < serverLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.getBlockX(), target.getBlockZ());
                    double effectiveHardness = targetUnderRoof ? ManconfigConfiguration.BLOCK_HARDNESS.get() : -1.0D;

                    boolean canBreak = isExtraSpecialTag
                            ? MftfBugFixHelper.canBreakBlockSafely(serverLevel, hitPos, Double.MAX_VALUE, true)
                            : MftfBugFixHelper.canBreakBlockSafely(serverLevel, hitPos, effectiveHardness, true);
                    if (canBreak) {
                        serverLevel.destroyBlock(hitPos, true, entity);
                        resetBreakTimer(aggro);
                        brokeBlockThisTick = true;
                    }
                }
            }
        } else if (entity.isSprinting()) {
            entity.setSprinting(false);
        }

        // 超时消失：精准停止追逐音频（终结 Sanity #73），销毁后立即返回避免继续执行
        double chaseTimer = data.getDouble("timer");
        if (data.getBoolean("ready") && chaseTimer >= data.getDouble("deadline")) {
            if (MftfBugFixHelper.tryAcquireOneShotLock(entity)) {
                MftfBugFixHelper.stopChaseSoundsNear(serverLevel, entity.position(), 96.0D);
                serverLevel.playSound(null, entity.blockPosition(), ManModSounds.VANISH.get(), SoundSource.HOSTILE, 2.0F, 1.0F);
                MftfBugFixHelper.spawnVisualLightning(serverLevel, entity.getX(), entity.getY(), entity.getZ());
                entity.discard();
            }
            return;
        }
        data.putDouble("timer", chaseTimer + 1.0D);

        // 低头爬行姿态：仅在头顶 1~2 格存在实心阻挡方块时切爬行，忽略洞穴空气与花草火把
        BlockPos basePos = entity.blockPosition();
        BlockState above1 = serverLevel.getBlockState(basePos.above(1));
        BlockState above2 = serverLevel.getBlockState(basePos.above(2));
        boolean lowCeiling = (!above1.isAir() && above1.blocksMotion()) || (!above2.isAir() && above2.blocksMotion());
        if (entity.isShiftKeyDown() != lowCeiling) {
            entity.setShiftKeyDown(lowCeiling);
        }

        // 搜寻模式：先查配置开关，再单次找 100 格内最近生存/冒险玩家，节流导航并在遵循 BREAK_BLOCKS 前提下破墙
        if (target == null && Boolean.TRUE.equals(ManconfigConfiguration.SEARCH_MECHANIC.get())) {
            ServerPlayer nearest = findNearestSurvivalPlayer(serverLevel, entity.position(), 100.0D);
            if (nearest != null) {
                entity.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(nearest.getX(), nearest.getY() + 1.0D, nearest.getZ()));
                if (mob != null && ((entity.tickCount % 10) == 0 || mob.getNavigation().isDone())) {
                    mob.getNavigation().moveTo(nearest.getX(), nearest.getY(), nearest.getZ(), 1.0D);
                }
                if (Boolean.TRUE.equals(ManconfigConfiguration.BREAK_BLOCKS.get())
                        && !brokeBlockThisTick
                        && breakTimer <= 0
                        && isWithinBox(entity.position(), nearest.position(), 3.5D)) {
                    Vec3 eyePos = entity.getEyePosition(1.0F);
                    Vec3 lookVec = entity.getViewVector(1.0F);
                    BlockHitResult searchHit = serverLevel.clip(new ClipContext(
                            eyePos,
                            eyePos.add(lookVec.scale(2.5D)),
                            ClipContext.Block.OUTLINE,
                            ClipContext.Fluid.NONE,
                            entity
                    ));
                    if (searchHit.getType() == HitResult.Type.BLOCK) {
                        BlockPos hitPos = searchHit.getBlockPos();
                        if (MftfBugFixHelper.canBreakBlockSafely(
                                serverLevel, hitPos, ManconfigConfiguration.BLOCK_HARDNESS_SEARCH.get(), false)) {
                            serverLevel.destroyBlock(hitPos, true, entity);
                            resetBreakTimer(aggro);
                            brokeBlockThisTick = true;
                        }
                    }
                }
            }
        }

        // 仅在服务端且倒计时 > 0 时递减，彻底消除双端无限自减与同步包风暴
        if (aggro != null && !brokeBlockThisTick && breakTimer > 0) {
            aggro.getEntityData().set(ManaggresiveEntity.DATA_BreakTimer, breakTimer - 1);
        }
    }

    /**
     * 处理 /man spawn 指令：使用原生消息反馈与翻译键，并在忽略 doMobSpawning 前提下尝试原生安全刷怪。
     */
    public static void handleSpawnManCommand(LevelAccessor world, Entity entity) {
        if (!(world instanceof ServerLevel serverLevel) || entity == null) {
            return;
        }
        if (!Boolean.TRUE.equals(ManconfigConfiguration.ENABLE_SPAWNING.get())) {
            sendRedItalic(entity, "message.man.spawn_cmd.disabled");
            return;
        }
        if (!Boolean.TRUE.equals(ManconfigConfiguration.SPAWN_AT_DAY.get()) && serverLevel.isDay()) {
            sendRedItalic(entity, "message.man.spawn_cmd.day_disabled");
            return;
        }
        if (entity.level().dimension() != Level.OVERWORLD || serverLevel.dimension() != Level.OVERWORLD) {
            sendRedItalic(entity, "message.man.spawn_cmd.wrong_dim");
            return;
        }
        boolean spawned = MftfBugFixHelper.trySpawnStalkerNear(serverLevel, entity, true);
        if (!spawned) {
            sendRedItalic(entity, "message.man.spawn_cmd.no_spot");
        }
    }

    /**
     * 处理首次进入新世界的 Ko-fi 提示与安全指南磁带发放，直接精确发送给登录玩家避免多人抢包。
     */
    public static void handleNewWorld(@Nullable Event event, LevelAccessor world, double x, double y, double z) {
        if (!(world instanceof ServerLevel serverLevel)) {
            return;
        }
        ServerPlayer targetPlayer = null;
        if (event instanceof PlayerEvent.PlayerLoggedInEvent loginEvent
                && loginEvent.getEntity() instanceof ServerPlayer sp
                && !(sp instanceof FakePlayer)) {
            targetPlayer = sp;
        }
        if (targetPlayer == null) {
            targetPlayer = findNearestRealPlayer(serverLevel, new Vec3(x, y, z), Double.MAX_VALUE);
        }
        if (targetPlayer == null) {
            return;
        }

        ManModVariables.MapVariables mapVars = ManModVariables.MapVariables.get(serverLevel);
        if (mapVars == null || mapVars.new_world) {
            return;
        }
        mapVars.new_world = true;
        mapVars.setDirty();

        Component hoverText = Component.translatable("message.man.newworld.kofi_hover")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC);
        Component kofiMsg = Component.translatable("message.man.newworld.kofi")
                .withStyle(style -> style
                        .withColor(ChatFormatting.BLUE)
                        .withBold(true)
                        .withItalic(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, URL_KOFI))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hoverText)));
        targetPlayer.sendSystemMessage(kofiMsg);

        ItemHandlerHelper.giveItemToPlayer(targetPlayer, new ItemStack(ManModItems.CASSETTE_1SAFETYINSTRUCTIONS.get()));
    }

    /**
     * 服务端防穿墙凝视检测：先廉价筛选 105 格内观察态雾中人，再做视线夹角/包围盒交点与单次 VISUAL 射线遮挡检查，
     * 彻底杜绝 303 次射线风暴、隔墙触发仇恨与 Optional.orElse(null) 崩溃。
     */
    public static void handlePlayerLookAtMan(LevelAccessor world, Entity entity) {
        if (!(world instanceof ServerLevel serverLevel)
                || !(entity instanceof ServerPlayer player)
                || player instanceof FakePlayer
                || !player.isAlive()) {
            return;
        }
        if ((player.tickCount & 1) != 0) {
            return;
        }
        if (!MftfBugFixHelper.isSurvivalOrAdventure(player)) {
            return;
        }

        Vec3 playerPos = player.position();
        List<ManfromthefogEntity> candidates = serverLevel.getEntitiesOfClass(
                ManfromthefogEntity.class,
                AABB.ofSize(playerPos, 210.0D, 210.0D, 210.0D),
                e -> e.isAlive() && !e.isRemoved()
        );
        if (candidates.isEmpty()) {
            return;
        }

        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 lookVec = player.getViewVector(1.0F).normalize();

        for (ManfromthefogEntity man : candidates) {
            Vec3 chestPos = new Vec3(man.getX(), man.getY() + man.getBbHeight() * 0.65D, man.getZ());
            double distSq = eyePos.distanceToSqr(chestPos);
            if (distSq > 102.0D * 102.0D || distSq < 0.04D) {
                continue;
            }
            double dist = Math.sqrt(distSq);
            Vec3 toTarget = chestPos.subtract(eyePos).scale(1.0D / dist);
            double dot = lookVec.dot(toTarget);
            if (dot <= 0.90D) {
                continue;
            }

            // 仅当准星射线穿过目标膨胀包围盒或处于极窄中心视野锥内时视为直视
            Vec3 rayEnd = eyePos.add(lookVec.scale(Math.min(102.0D, dist + 1.5D)));
            Optional<Vec3> boxHit = man.getBoundingBox().inflate(0.5D).clip(eyePos, rayEnd);
            if (boxHit.isEmpty() && dot < 0.996D) {
                continue;
            }

            // 使用 VISUAL 视觉射线校验眼部到目标中上部之间无任何实心/遮挡方块
            BlockHitResult blockHit = serverLevel.clip(new ClipContext(
                    eyePos,
                    chestPos,
                    ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE,
                    player
            ));
            if (blockHit.getType() != HitResult.Type.MISS
                    && blockHit.getLocation().distanceToSqr(eyePos) < distSq - 0.04D) {
                continue;
            }

            if (!MftfBugFixHelper.tryAcquireOneShotLock(man)) {
                continue;
            }

            triggerLookInteraction(serverLevel, player, man);
            return;
        }
    }

    private static void triggerLookInteraction(ServerLevel serverLevel, ServerPlayer player, ManfromthefogEntity man) {
        Vec3 manPos = man.position();
        BlockPos spawnPos = man.blockPosition();

        if (Boolean.TRUE.equals(ManconfigConfiguration.OLD_STALK_MECHANIC.get())) {
            man.discard();
            spawnAggroAgainstPlayer(serverLevel, spawnPos, player, false);
            return;
        }

        boolean vanish = serverLevel.getRandom().nextBoolean();
        if (vanish) {
            serverLevel.sendParticles(ParticleTypes.CLOUD, manPos.x, manPos.y, manPos.z, 10, 0.0D, 2.0D, 0.0D, 0.5D);
            man.discard();
            resetRingTimer(serverLevel);
        } else {
            man.discard();
            spawnAggroAgainstPlayer(serverLevel, spawnPos, player, true);
        }
    }

    private static void spawnAggroAgainstPlayer(ServerLevel serverLevel, BlockPos spawnPos, ServerPlayer player, boolean clearRingTimer) {
        ManaggresiveEntity aggro = ManModEntities.MANAGGRESIVE.get().spawn(serverLevel, spawnPos, MobSpawnType.MOB_SUMMONED);
        if (aggro != null) {
            aggro.setYRot(serverLevel.getRandom().nextFloat() * 360.0F);
            aggro.setTarget(player);
        }
        if (clearRingTimer) {
            resetRingTimer(serverLevel);
        }
        if (Boolean.TRUE.equals(ManconfigConfiguration.DARKNESS_EFFECT.get())) {
            int duration = Math.max(1, (int) Math.round(ManconfigConfiguration.DARKNESS_EFFECT_DURATION.get()));
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, duration, 1, false, false));
        }
    }

    /**
     * 观察态雾中人近身消失逻辑：最先短路客户端与 ManfromthefogbackEntity，排除创造与旁观者玩家。
     */
    public static void tickStalkerVanish(LevelAccessor world, Entity entity) {
        if (world == null
                || world.isClientSide()
                || !(world instanceof ServerLevel serverLevel)
                || entity == null
                || entity.isRemoved()
                || entity instanceof ManfromthefogbackEntity) {
            return;
        }

        double boxSize = Math.max(2.0D, ManconfigConfiguration.VANISH_DISTANCE.get());
        double half = boxSize * 0.5D;
        Vec3 center = entity.position();

        boolean playerTooClose = false;
        for (ServerPlayer player : serverLevel.players()) {
            if (player.isAlive()
                    && !(player instanceof FakePlayer)
                    && MftfBugFixHelper.isSurvivalOrAdventure(player)
                    && isWithinBox(center, player.position(), half)) {
                playerTooClose = true;
                break;
            }
        }

        if (playerTooClose && MftfBugFixHelper.tryAcquireOneShotLock(entity)) {
            entity.discard();
            serverLevel.playSound(null, entity.blockPosition(), ManModSounds.VANISH.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
            resetRingTimer(serverLevel);
            MftfBugFixHelper.spawnVisualLightning(serverLevel, entity.getX(), entity.getY(), entity.getZ());
        }
    }

    /**
     * 倒吊雾中人自然刷新条件：修复 X/Z 坐标颠倒、WorldGenRegion 绕过白天、非主世界乱刷与 8 次 300 格重复扫描。
     */
    public static boolean canMftfhangSpawnNaturally(LevelAccessor world, double x, double y, double z) {
        if (world == null || !Boolean.TRUE.equals(ManconfigConfiguration.ENABLE_SPAWNING.get())) {
            return false;
        }
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }

        ServerLevel backingLevel = resolveServerLevel(world);
        if (backingLevel == null || backingLevel.dimension() != Level.OVERWORLD) {
            return false;
        }
        if (backingLevel.isDay()) {
            return false;
        }

        BlockPos spawnPos = BlockPos.containing(x, y, z);
        if (world.canSeeSkyFromBelowWater(spawnPos)) {
            return false;
        }
        // 遵守基础方块光照限制，防止在满火把玩家屋内生成
        if (world.getBrightness(LightLayer.BLOCK, spawnPos) > 7) {
            return false;
        }

        Vec3 center = new Vec3(x, y, z);
        if (!world.getEntitiesOfClass(MftfhangEntity.class, AABB.ofSize(center, 300.0D, 300.0D, 300.0D), Entity::isAlive).isEmpty()) {
            return false;
        }

        Player nearestPlayer = findNearestPlayerInAccessor(world, backingLevel, center, 150.0D);
        if (nearestPlayer == null) {
            return false;
        }

        int px = nearestPlayer.getBlockX();
        int pz = nearestPlayer.getBlockZ();
        if (!world.hasChunk(px >> 4, pz >> 4)) {
            return false;
        }

        int playerSurfaceY = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
        if (nearestPlayer.getY() >= playerSurfaceY) {
            int spawnSurfaceY = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawnPos.getX(), spawnPos.getZ());
            return y >= spawnSurfaceY;
        }
        return true;
    }

    /**
     * 倒吊雾中人主循环：仅服务端执行，限制漂浮仅在主世界有顶棚处节流触发，变身后立即返回。
     */
    public static void tickMftfhang(LevelAccessor world, Entity entity) {
        if (!(world instanceof ServerLevel serverLevel) || entity == null || entity.isRemoved()) {
            return;
        }

        // 仅在主世界不见天且头顶 8 格内有实心顶棚时节流施加漂浮，根治下界无限飞天与每 tick 药水包风暴
        BlockPos pos = entity.blockPosition();
        if (serverLevel.dimension() == Level.OVERWORLD
                && !serverLevel.canSeeSkyFromBelowWater(pos)
                && hasSolidCeilingWithin(serverLevel, pos, 8)
                && entity instanceof LivingEntity living) {
            MobEffectInstance existing = living.getEffect(MobEffects.LEVITATION);
            if (existing == null || existing.getDuration() <= 4) {
                living.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 3, false, false));
            }
        }

        Vec3 center = entity.position();
        ServerPlayer nearest = findNearestNonSpectatorPlayer(serverLevel, center, 50.0D);
        if (nearest != null) {
            entity.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(nearest.getX(), nearest.getY() + 1.5D, nearest.getZ()));

            if (isWithinBox(center, nearest.position(), 7.5D)
                    && MftfBugFixHelper.isSurvivalOrAdventure(nearest)
                    && entity instanceof LivingEntity living
                    && living.hasLineOfSight(nearest)) {
                if (MftfBugFixHelper.tryAcquireOneShotLock(entity)) {
                    BlockPos spawnPos = entity.blockPosition();
                    entity.discard();
                    ManaggresiveEntity aggro = ManModEntities.MANAGGRESIVE.get().spawn(serverLevel, spawnPos, MobSpawnType.MOB_SUMMONED);
                    if (aggro != null) {
                        aggro.setYRot(serverLevel.getRandom().nextFloat() * 360.0F);
                        aggro.setTarget(nearest);
                    }
                    nearest.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 1, false, false));
                }
                return;
            }
        }

        // 先查廉价白天条件，再查 300 格内是否已有雾中人同类
        if (serverLevel.isDay()) {
            entity.discard();
            return;
        }
        AABB checkBox = AABB.ofSize(center, 300.0D, 300.0D, 300.0D);
        if (!serverLevel.getEntitiesOfClass(ManfromthefogEntity.class, checkBox, Entity::isAlive).isEmpty()
                || !serverLevel.getEntitiesOfClass(ManaggresiveEntity.class, checkBox, Entity::isAlive).isEmpty()) {
            entity.discard();
        }
    }

    /**
     * 处理玩家被攻击态雾中人击杀：优先判定 1.4 眼泪+书献祭免死，再处理独立玩家跳杀，
     * 彻底根治 Optional.orElse(null) 崩服、全服共享跳杀串扰、吞整组眼泪与指令刷屏。
     */
    public static void handlePlayerDeathByMan(
            @Nullable Event event,
            LevelAccessor world,
            double x,
            double y,
            double z,
            Entity entity,
            Entity sourceentity
    ) {
        if (!(world instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(entity instanceof ServerPlayer victim)
                || victim instanceof FakePlayer
                || !(sourceentity instanceof ManaggresiveEntity attacker)) {
            return;
        }
        if (event instanceof LivingDeathEvent deathEvent
                && deathEvent.getSource() != null
                && deathEvent.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        // 先判定 1.4 眼泪+书献祭免死仪式
        boolean mainBook = victim.getMainHandItem().is(Items.BOOK);
        boolean offBook = !mainBook && victim.getOffhandItem().is(Items.BOOK);
        if (mainBook || offBook) {
            ItemEntity nearestTear = findNearestTearItem(serverLevel, new Vec3(x, y, z), 4.0D);
            if (nearestTear != null) {
                ItemStack tearStack = nearestTear.getItem();
                if (tearStack.getCount() > 1) {
                    tearStack.shrink(1);
                    nearestTear.setItem(tearStack);
                } else {
                    nearestTear.discard();
                }

                if (mainBook) {
                    victim.getMainHandItem().shrink(1);
                } else {
                    victim.getOffhandItem().shrink(1);
                }
                victim.getInventory().setChanged();

                boolean hasSpeed = victim.hasEffect(MobEffects.MOVEMENT_SPEED);
                Enchantment ench = hasSpeed ? ManModEnchantments.FOGSPEED.get() : ManModEnchantments.FOG_PROTECTION.get();
                ItemStack bookReward = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(ench, 1));
                ItemEntity droppedBook = new ItemEntity(serverLevel, victim.getX(), victim.getY() + 0.2D, victim.getZ(), bookReward);
                serverLevel.addFreshEntity(droppedBook);

                MftfBugFixHelper.grantAdvancementSafely(victim, hasSpeed ? ADV_FOG_SPEED : ADV_FOG_PROTECTION);
                MftfBugFixHelper.stopChaseSoundsNear(serverLevel, attacker.position(), 96.0D);
                if (!attacker.isRemoved()) {
                    attacker.discard();
                }

                if (event != null && event.isCancelable()) {
                    event.setCanceled(true);
                } else if (event != null && event.hasResult()) {
                    event.setResult(Event.Result.DENY);
                }
                victim.setHealth(1.0F);
                return;
            }
        }

        // 未触发免死且开启跳杀配置：仅向受害者同步独立跳杀包并清理当前攻击者
        if (Boolean.TRUE.equals(ManconfigConfiguration.JUMPSCARE.get())) {
            MftfBugFixHelper.triggerJumpscareForPlayer(victim, 40);
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3, false, false));

            Vec3 frontPos = victim.position().add(victim.getLookAngle().scale(2.0D));
            attacker.teleportTo(frontPos.x, victim.getY(), frontPos.z);
            attacker.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(victim.getX(), victim.getY() + 1.5D, victim.getZ()));
            attacker.setAnimation("jumpscare");

            MftfBugFixHelper.stopChaseSoundsNear(serverLevel, victim.position(), 96.0D);
            serverLevel.playSound(null, victim.blockPosition(), ManModSounds.JUMPSCARE.get(), SoundSource.HOSTILE, 1.0F, 1.0F);

            if (!attacker.isRemoved()) {
                attacker.discard();
            }
        }
    }

    /**
     * 纯只读查询跳杀覆盖层激活状态：服务端恒返回 false，客户端通过 DistExecutor 安全读取独立计时器，绝不扣减或发包。
     */
    public static boolean queryJumpscareOverlayReadOnly(@Nullable LevelAccessor world) {
        if (world != null && !world.isClientSide()) {
            return false;
        }
        Boolean active = DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> () -> MftfClientHelper.isJumpscareActive());
        return Boolean.TRUE.equals(active);
    }

    /**
     * 调试指令 /man debug jumpscare_screen：向该维度在线玩家发送 30 tick 独立跳杀同步包。
     */
    public static void triggerJumpscareCommand(LevelAccessor world) {
        if (!(world instanceof ServerLevel serverLevel)) {
            return;
        }
        for (ServerPlayer player : serverLevel.players()) {
            if (!(player instanceof FakePlayer)) {
                MftfBugFixHelper.triggerJumpscareForPlayer(player, 30);
            }
        }
    }

    /**
     * 雾中人在场禁睡逻辑：仅服务端执行，使用 stopSleeping 优雅唤醒并节流发送可翻译提示，消除创造模式聊天刷屏。
     */
    public static void handleNoSleepTick(LevelAccessor world, Entity entity) {
        if (!(world instanceof ServerLevel serverLevel)
                || !(entity instanceof ServerPlayer player)
                || player instanceof FakePlayer) {
            return;
        }
        if (!player.isSleeping()) {
            return;
        }

        AABB box = AABB.ofSize(player.position(), 200.0D, 200.0D, 200.0D);
        boolean danger = !serverLevel.getEntitiesOfClass(ManaggresiveEntity.class, box, Entity::isAlive).isEmpty()
                || !serverLevel.getEntitiesOfClass(ManfromthefogEntity.class, box, Entity::isAlive).isEmpty();
        if (!danger) {
            return;
        }

        player.stopSleeping();
        if (!player.isCreative() && !player.isSpectator()) {
            player.hurt(serverLevel.damageSources().generic(), 0.1F);
        }
        if (MftfBugFixHelper.canSendNoSleepMessage(player, serverLevel.getGameTime())) {
            player.displayClientMessage(Component.translatable("message.man.nosleep"), false);
        }
    }

    /**
     * 磁带机播放音频：校验容器合法性与交互距离，原生发送可点击翻译视频链接给触发玩家。
     */
    public static void handleCassettePlay(LevelAccessor world, Entity entity) {
        if (!(world instanceof ServerLevel serverLevel)
                || !(entity instanceof ServerPlayer player)
                || player instanceof FakePlayer) {
            return;
        }
        if (!MftfBugFixHelper.isValidCassetteMenu(player)) {
            return;
        }

        CassetteRecorderGuiMenu menu = (CassetteRecorderGuiMenu) player.containerMenu;
        Map<Integer, Slot> slots = menu.get();
        if (slots == null) {
            return;
        }
        Slot s0 = slots.get(0);
        Slot s1 = slots.get(1);
        boolean hasTape = (s0 != null && s0.getItem().is(ManModItems.CASSETTE_1SAFETYINSTRUCTIONS.get()))
                || (s1 != null && s1.getItem().is(ManModItems.CASSETTE_1SAFETYINSTRUCTIONS.get()));
        if (!hasTape) {
            return;
        }

        BlockPos blockPos = new BlockPos(menu.x, menu.y, menu.z);
        serverLevel.playSound(null, blockPos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.closeContainer();
        serverLevel.playSound(null, blockPos, ManModSounds.SAFETY_INSTRUCTIONS.get(), SoundSource.AMBIENT, 1.0F, 1.0F);

        Component hoverText = Component.translatable("message.man.cassette.watch_video_hover");
        Component watchMsg = Component.translatable("message.man.cassette.watch_video")
                .withStyle(style -> style
                        .withItalic(true)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, URL_CASSETTE_VIDEO))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hoverText)));
        player.sendSystemMessage(watchMsg);
    }

    /**
     * 磁带机停止音频：校验容器合法性，且仅在槽 0 与槽 1 均不含磁带时精准停音并播按键声。
     */
    public static void handleCassetteStop(LevelAccessor world, Entity entity) {
        if (!(world instanceof ServerLevel serverLevel)
                || !(entity instanceof ServerPlayer player)
                || player instanceof FakePlayer) {
            return;
        }
        if (!MftfBugFixHelper.isValidCassetteMenu(player)) {
            return;
        }

        CassetteRecorderGuiMenu menu = (CassetteRecorderGuiMenu) player.containerMenu;
        Map<Integer, Slot> slots = menu.get();
        if (slots == null) {
            return;
        }
        Slot s0 = slots.get(0);
        Slot s1 = slots.get(1);
        boolean slot0HasTape = s0 != null && s0.getItem().is(ManModItems.CASSETTE_1SAFETYINSTRUCTIONS.get());
        boolean slot1HasTape = s1 != null && s1.getItem().is(ManModItems.CASSETTE_1SAFETYINSTRUCTIONS.get());
        if (!slot0HasTape && !slot1HasTape) {
            BlockPos blockPos = new BlockPos(menu.x, menu.y, menu.z);
            MftfBugFixHelper.stopCassetteAudioNear(serverLevel, Vec3.atCenterOf(blockPos), 64.0D);
            serverLevel.playSound(null, blockPos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    private static void resetBreakTimer(@Nullable ManaggresiveEntity aggro) {
        if (aggro != null) {
            int delay = Math.max(1, (int) Math.round(ManconfigConfiguration.BLOCK_BREAK_TIMER.get()));
            aggro.getEntityData().set(ManaggresiveEntity.DATA_BreakTimer, delay);
        }
    }

    private static void resetRingTimer(ServerLevel serverLevel) {
        ManModVariables.MapVariables mapVars = ManModVariables.MapVariables.get(serverLevel);
        if (mapVars != null && mapVars.ring_timer != 0.0D) {
            mapVars.ring_timer = 0.0D;
            mapVars.setDirty();
        }
    }

    private static void sendRedItalic(Entity entity, String translationKey) {
        entity.sendSystemMessage(Component.translatable(translationKey).withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
    }

    @Nullable
    private static ServerLevel resolveServerLevel(@Nullable LevelAccessor world) {
        if (world instanceof ServerLevel sl) {
            return sl;
        }
        if (world instanceof WorldGenRegion wgr) {
            return wgr.getLevel();
        }
        if (world instanceof ServerLevelAccessor sla) {
            return sla.getLevel();
        }
        return null;
    }

    private static boolean hasSolidCeilingWithin(ServerLevel level, BlockPos origin, int maxHeight) {
        for (int dy = 1; dy <= maxHeight; dy++) {
            BlockState state = level.getBlockState(origin.above(dy));
            if (!state.isAir() && state.blocksMotion()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWithinBox(Vec3 a, Vec3 b, double halfExtent) {
        return Math.abs(a.x - b.x) <= halfExtent
                && Math.abs(a.y - b.y) <= halfExtent
                && Math.abs(a.z - b.z) <= halfExtent;
    }

    @Nullable
    private static ServerPlayer findNearestSurvivalPlayer(ServerLevel level, Vec3 center, double maxRange) {
        double bestDistSq = maxRange * maxRange;
        ServerPlayer best = null;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player instanceof FakePlayer || !MftfBugFixHelper.isSurvivalOrAdventure(player)) {
                continue;
            }
            double dSq = player.position().distanceToSqr(center);
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                best = player;
            }
        }
        return best;
    }

    @Nullable
    private static ServerPlayer findNearestNonSpectatorPlayer(ServerLevel level, Vec3 center, double maxRange) {
        double bestDistSq = maxRange * maxRange;
        ServerPlayer best = null;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player instanceof FakePlayer || player.isSpectator()) {
                continue;
            }
            double dSq = player.position().distanceToSqr(center);
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                best = player;
            }
        }
        return best;
    }

    @Nullable
    private static ServerPlayer findNearestRealPlayer(ServerLevel level, Vec3 center, double maxRange) {
        double bestDistSq = maxRange >= 1.0E7D ? Double.MAX_VALUE : maxRange * maxRange;
        ServerPlayer best = null;
        for (ServerPlayer player : level.players()) {
            if (player instanceof FakePlayer) {
                continue;
            }
            double dSq = player.position().distanceToSqr(center);
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                best = player;
            }
        }
        return best;
    }

    @Nullable
    private static Player findNearestPlayerInAccessor(LevelAccessor world, ServerLevel backingLevel, Vec3 center, double maxRange) {
        double bestDistSq = maxRange * maxRange;
        Player best = null;
        if (world instanceof ServerLevel) {
            for (ServerPlayer player : backingLevel.players()) {
                if (!player.isAlive() || player instanceof FakePlayer || player.isSpectator()) {
                    continue;
                }
                double dSq = player.position().distanceToSqr(center);
                if (dSq <= bestDistSq) {
                    bestDistSq = dSq;
                    best = player;
                }
            }
            return best;
        }
        List<Player> players = world.getEntitiesOfClass(
                Player.class,
                AABB.ofSize(center, maxRange * 2.0D, maxRange * 2.0D, maxRange * 2.0D),
                p -> p.isAlive() && !(p instanceof FakePlayer) && !p.isSpectator()
        );
        for (Player player : players) {
            double dSq = player.position().distanceToSqr(center);
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                best = player;
            }
        }
        return best;
    }

    @Nullable
    private static ItemEntity findNearestTearItem(ServerLevel level, Vec3 center, double radius) {
        List<ItemEntity> items = level.getEntitiesOfClass(
                ItemEntity.class,
                new AABB(center, center).inflate(radius),
                itemEnt -> itemEnt.isAlive()
                        && !itemEnt.isRemoved()
                        && itemEnt.getItem().is(ManModItems.TEAROFTHEMAN.get())
        );
        ItemEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (ItemEntity itemEnt : items) {
            double dSq = itemEnt.distanceToSqr(center);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                best = itemEnt;
            }
        }
        return best;
    }
}
