package com.hp.themanfromthefogbugfix.helper;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.network.MftfJumpscareSyncPacket;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.AbstractMap.SimpleEntry;
import net.mcreator.man.configuration.ManconfigConfiguration;
import net.mcreator.man.entity.ManaggresiveEntity;
import net.mcreator.man.entity.ManfromthefogEntity;
import net.mcreator.man.init.ManModBlocks;
import net.mcreator.man.init.ManModEntities;
import net.mcreator.man.init.ManModSounds;
import net.mcreator.man.init.ManModVillagerProfessions;
import net.mcreator.man.network.ManModVariables;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 位于 mixin 包外的公共静态助手，集中承载核心队列清理、专服安全模式判断、
 * 精准停音发包、属性修饰符、进度安全发放、安全地表刷怪选点与旧存档交易迁移。
 */
public final class MftfBugFixHelper {
    public static final Logger LOGGER = LogManager.getLogger("TheManFromTheFogBugFixes");

    // 固定 UUID 瞬态移速修饰符，替代 EntchantmentTickProcedure 的 setBaseValue 坏档写法
    public static final UUID FOG_SPEED_MODIFIER_UUID = UUID.fromString("9e7d3c42-48b1-4a76-b7a2-5f3b8c1d0e91");
    public static final double FOG_SPEED_BONUS = 0.035D;

    // 精准停音目标音效资源路径（彻底替代无参 stopsound @p）
    public static final ResourceLocation SOUND_LOOP = new ResourceLocation("man", "loop");
    public static final ResourceLocation SOUND_LOOK = new ResourceLocation("man", "look");
    public static final ResourceLocation SOUND_SAFETY_INSTRUCTIONS = new ResourceLocation("man", "safety_instructions");
    public static final ResourceLocation SOUND_VANISH = new ResourceLocation("man", "vanish");
    public static final ResourceLocation SOUND_JUMPSCARE = new ResourceLocation("man", "jumpscare");

    // 缓存方块标签，消除 ManaggresiveOnEntityTickUpdateProcedure 每 tick 重复构造
    public static final TagKey<Block> TAG_CONTAINER = BlockTags.create(new ResourceLocation("man", "container"));
    public static final TagKey<Block> TAG_GLASS = BlockTags.create(new ResourceLocation("forge", "glass"));
    public static final TagKey<Block> TAG_GLASS_PANES = BlockTags.create(new ResourceLocation("forge", "glass_panes"));
    public static final TagKey<Block> TAG_FENCE_GATES = BlockTags.create(new ResourceLocation("forge", "fence_gates"));

    // 缓存实体一次性初始化与阶段推进状态
    public static final String TAG_INIT_DONE = "mftfbugfix_init_done";
    public static final String TAG_STAGE1_DONE = "mftfbugfix_stage1_done";
    public static final String TAG_STAGE2_DONE = "mftfbugfix_stage2_done";
    public static final String TAG_ONE_SHOT_LOCK = "mftfbugfix_consumed";

    // 服务端每玩家禁睡提示冷却（tick）
    private static final Map<UUID, Long> NOSLEEP_LAST_MSG_TICK = new HashMap<>();
    // 服务端主队列引用（由 ManModWorkQueueMixin 注册用于停服清理）
    private static volatile Collection<SimpleEntry<Runnable, Integer>> registeredWorkQueue;
    // 本次存档是否已针对配置校准过首次 reset 阈值
    private static boolean timerBootstrapped = false;

    private MftfBugFixHelper() {
    }

    public static void registerWorkQueue(Collection<SimpleEntry<Runnable, Integer>> queue) {
        registeredWorkQueue = queue;
    }

    public static void onServerStopped() {
        Collection<SimpleEntry<Runnable, Integer>> q = registeredWorkQueue;
        if (q != null) {
            q.clear();
        }
        NOSLEEP_LAST_MSG_TICK.clear();
        timerBootstrapped = false;
    }

    /**
     * 安全 O(N) 执行延迟队列任务：单任务异常隔离且停服自动清理。
     */
    public static void tickWorkQueueSafely(Collection<SimpleEntry<Runnable, Integer>> queue) {
        if (queue == null || queue.isEmpty()) {
            return;
        }
        Iterator<SimpleEntry<Runnable, Integer>> it = queue.iterator();
        while (it.hasNext()) {
            SimpleEntry<Runnable, Integer> entry = it.next();
            if (entry == null || entry.getKey() == null) {
                it.remove();
                continue;
            }
            int nextTick = entry.getValue() - 1;
            entry.setValue(nextTick);
            if (nextTick <= 0) {
                it.remove();
                try {
                    entry.getKey().run();
                } catch (Throwable t) {
                    LOGGER.error("MFTF workQueue task failed and was isolated", t);
                }
            }
        }
    }

    /**
     * 物理专服安全的游戏模式判断，彻底替代 MCreator 中直引 Minecraft.getInstance() 的 checkGamemode。
     */
    public static boolean isGameMode(Entity entity, GameType targetMode) {
        if (entity == null || targetMode == null) {
            return false;
        }
        if (entity instanceof ServerPlayer sp) {
            return sp.gameMode.getGameModeForPlayer() == targetMode;
        }
        if (entity instanceof Player player) {
            return switch (targetMode) {
                case CREATIVE -> player.isCreative();
                case SPECTATOR -> player.isSpectator();
                case SURVIVAL -> !player.isCreative() && !player.isSpectator() && player.mayBuild();
                case ADVENTURE -> !player.isCreative() && !player.isSpectator() && !player.mayBuild();
            };
        }
        return false;
    }

    public static boolean isSurvivalOrAdventure(Entity entity) {
        if (entity == null) {
            return false;
        }
        if (entity instanceof ServerPlayer sp) {
            GameType mode = sp.gameMode.getGameModeForPlayer();
            return mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return false;
    }

    public static boolean isCreativeOrSpectator(Entity entity) {
        if (entity == null) {
            return false;
        }
        if (entity instanceof ServerPlayer sp) {
            GameType mode = sp.gameMode.getGameModeForPlayer();
            return mode == GameType.CREATIVE || mode == GameType.SPECTATOR;
        }
        if (entity instanceof Player player) {
            return player.isCreative() || player.isSpectator();
        }
        return false;
    }

    /**
     * 仅向目标玩家发送精准停音包，彻底替代无过滤 stopsound @p，避免掐灭 Sanity 等其他模组音轨。
     */
    public static void stopSoundForPlayer(ServerPlayer player, ResourceLocation soundId, SoundSource source) {
        if (player == null || player instanceof FakePlayer || player.connection == null) {
            return;
        }
        player.connection.send(new ClientboundStopSoundPacket(soundId, source));
    }

    public static void stopChaseSoundsNear(ServerLevel level, Vec3 center, double radius) {
        if (level == null || center == null) {
            return;
        }
        double maxDistSq = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!(player instanceof FakePlayer) && player.connection != null && player.position().distanceToSqr(center) <= maxDistSq) {
                player.connection.send(new ClientboundStopSoundPacket(SOUND_LOOP, SoundSource.HOSTILE));
                player.connection.send(new ClientboundStopSoundPacket(SOUND_LOOK, SoundSource.HOSTILE));
            }
        }
    }

    public static void stopCassetteAudioNear(ServerLevel level, Vec3 center, double radius) {
        if (level == null || center == null) {
            return;
        }
        double maxDistSq = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!(player instanceof FakePlayer) && player.connection != null && player.position().distanceToSqr(center) <= maxDistSq) {
                player.connection.send(new ClientboundStopSoundPacket(SOUND_SAFETY_INSTRUCTIONS, SoundSource.AMBIENT));
            }
        }
    }

    /**
     * 安全发放进度，缺失进度时优雅跳过防止 MCR-31 NPE 崩服。
     */
    public static void grantAdvancementSafely(ServerPlayer player, ResourceLocation advId) {
        if (player == null || player instanceof FakePlayer || player.server == null || advId == null) {
            return;
        }
        Advancement adv = player.server.getAdvancements().getAdvancement(advId);
        if (adv == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
        if (!progress.isDone()) {
            for (String criteria : progress.getRemainingCriteria()) {
                player.getAdvancements().award(adv, criteria);
            }
        }
    }

    /**
     * 一次性幂等锁，防止同一实体在同 tick 内重复触发变身/刷怪/献祭。
     */
    public static boolean tryAcquireOneShotLock(Entity entity) {
        if (entity == null || entity.isRemoved()) {
            return false;
        }
        if (entity.getPersistentData().getBoolean(TAG_ONE_SHOT_LOCK)) {
            return false;
        }
        entity.getPersistentData().putBoolean(TAG_ONE_SHOT_LOCK, true);
        return true;
    }

    /**
     * 安全生成视觉闪电（含判空，遵循 LIGHTNINGS 配置）。
     */
    public static void spawnVisualLightning(ServerLevel level, double x, double y, double z) {
        if (level == null || !Boolean.TRUE.equals(ManconfigConfiguration.LIGHTNINGS.get())) {
            return;
        }
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(Vec3.atBottomCenterOf(BlockPos.containing(x, y, z)));
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
    }

    /**
     * 从 5 种生成音效中按等概率（各 20%）仅在服务端播一次，不写入静态全局变量。
     */
    public static void playRandomSpawnSound(ServerLevel level, Entity anchor) {
        if (level == null || anchor == null || !Boolean.TRUE.equals(ManconfigConfiguration.SPAWN_SOUNDS.get())) {
            return;
        }
        int pick = level.getRandom().nextInt(5);
        SoundEvent sound;
        float pitch;
        switch (pick) {
            case 0 -> {
                sound = ManModSounds.SPAWN_1.get();
                pitch = 0.5F;
            }
            case 1 -> {
                sound = ManModSounds.SPAWN_2.get();
                pitch = 0.5F;
            }
            case 2 -> {
                sound = ManModSounds.SPAWN_3.get();
                pitch = 0.5F;
            }
            case 3 -> {
                sound = ManModSounds.SPAWN_4.get();
                pitch = 1.0F;
            }
            default -> {
                sound = ManModSounds.SPAWN_5.get();
                pitch = 1.0F;
            }
        }
        if (sound != null) {
            level.playSound(null, anchor.blockPosition(), sound, SoundSource.HOSTILE, 3.0F, pitch);
        }
    }

    /**
     * 使用原生随机采样寻找安全地表坐标，彻底替代会错抓实体及在空岛/海洋卡死的 spreadplayers 命令。
     */
    public static BlockPos findSafeSurfaceSpawnPos(ServerLevel level, BlockPos origin, int minDist, int maxDist) {
        if (level == null || origin == null) {
            return null;
        }
        int lo = Math.max(4, Math.min(minDist, maxDist));
        int hi = Math.max(lo, Math.max(minDist, maxDist));
        RandomSource rand = level.getRandom();
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = rand.nextDouble() * Math.PI * 2.0D;
            double dist = lo + rand.nextDouble() * (hi - lo);
            int tx = origin.getX() + Mth.floor(Math.cos(angle) * dist);
            int tz = origin.getZ() + Mth.floor(Math.sin(angle) * dist);
            if (!level.hasChunkAt(new BlockPos(tx, origin.getY(), tz))) {
                continue;
            }
            int ty = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
            if (ty <= level.getMinBuildHeight() + 1 || ty >= level.getMaxBuildHeight() - 3) {
                continue;
            }
            BlockPos groundPos = new BlockPos(tx, ty - 1, tz);
            BlockPos feetPos = new BlockPos(tx, ty, tz);
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isFaceSturdy(level, groundPos, Direction.UP)) {
                continue;
            }
            if (!groundState.getFluidState().isEmpty() || !level.getFluidState(feetPos).isEmpty()) {
                continue;
            }
            if (!level.getBlockState(feetPos).getCollisionShape(level, feetPos).isEmpty()) {
                continue;
            }
            if (!level.getBlockState(feetPos.above()).getCollisionShape(level, feetPos.above()).isEmpty()) {
                continue;
            }
            if (!level.getBlockState(feetPos.above(2)).getCollisionShape(level, feetPos.above(2)).isEmpty()) {
                continue;
            }
            return feetPos;
        }
        return null;
    }

    /**
     * 安全生成一只观察态雾中人（ManfromthefogEntity），用于全局计时器与 /man spawn。
     */
    public static boolean trySpawnStalkerNear(ServerLevel level, Entity anchor, boolean ignoreGameRule) {
        if (level == null || anchor == null) {
            return false;
        }
        if (!Boolean.TRUE.equals(ManconfigConfiguration.ENABLE_SPAWNING.get())) {
            return false;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (!ignoreGameRule && !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) {
            return false;
        }
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        if (!Boolean.TRUE.equals(ManconfigConfiguration.SPAWN_AT_DAY.get()) && level.isDay()) {
            return false;
        }
        Vec3 pos = anchor.position();
        AABB checkBox = AABB.ofSize(pos, 200.0D, 200.0D, 200.0D);
        if (!level.getEntitiesOfClass(ManfromthefogEntity.class, checkBox, Entity::isAlive).isEmpty()) {
            return false;
        }
        if (!level.getEntitiesOfClass(ManaggresiveEntity.class, checkBox, Entity::isAlive).isEmpty()) {
            return false;
        }
        BlockPos spawnPos = findSafeSurfaceSpawnPos(level, anchor.blockPosition(), 35, 99);
        if (spawnPos == null) {
            return false;
        }
        ManfromthefogEntity spawned = ManModEntities.MANFROMTHEFOG.get().spawn(level, spawnPos, MobSpawnType.MOB_SUMMONED);
        if (spawned == null) {
            return false;
        }
        playRandomSpawnSound(level, anchor);
        if (anchor instanceof ServerPlayer sp) {
            grantAdvancementSafely(sp, new ResourceLocation("man", "feelingwatched"));
        }
        return true;
    }

    /**
     * 服务端每 tick 单次推进全局刷怪计时器（替代原 TimerglobalProcedure 在 PlayerTickEvent 造成的多人 N 倍速与每 tick syncData 风暴）。
     */
    public static void tickGlobalSpawnTimer(MinecraftServer server) {
        if (server == null || !MftfBugFixConfig.isSpawningEnabled()) {
            return;
        }
        ServerLevel overworld = server.overworld();
        if (overworld == null || overworld.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        ManModVariables.MapVariables mapVars = ManModVariables.MapVariables.get(overworld);
        if (mapVars == null) {
            return;
        }

        double minRate = Math.max(20.0D, ManconfigConfiguration.MIN_SPAWN_RATE.get());
        double maxRate = Math.max(minRate, ManconfigConfiguration.MAX_SPAWN_RATE.get());

        // 首次启动时若 reset 为原版硬编码 5000 且越出用户配置区间，校准到用户配置的 [min, max]
        if (!timerBootstrapped) {
            timerBootstrapped = true;
            if (mapVars.reset > 0.0D && (mapVars.reset < minRate || mapVars.reset > maxRate)) {
                mapVars.reset = Math.round(Mth.nextDouble(overworld.getRandom(), minRate, maxRate));
                mapVars.setDirty();
            }
        }

        // 筛选主世界存活的露天非旁观/创造玩家，仅推进一次计时器（多人不再 N 倍速）
        List<ServerPlayer> surfacePlayers = overworld.getPlayers(p ->
                p.isAlive()
                        && !(p instanceof FakePlayer)
                        && !isCreativeOrSpectator(p)
                        && p.getY() + 2.0D >= overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()));

        if (!surfacePlayers.isEmpty()) {
            mapVars.timer_global += 1.0D;
            if (mapVars.timer_global >= mapVars.reset) {
                mapVars.reset = Math.round(Mth.nextDouble(overworld.getRandom(), minRate, maxRate));
                mapVars.timer_global = 0.0D;
                mapVars.setDirty();
                ServerPlayer chosen = surfacePlayers.get(overworld.getRandom().nextInt(surfacePlayers.size()));
                trySpawnStalkerNear(overworld, chosen, false);
            } else if ((overworld.getGameTime() & 31L) == 0L) {
                // 仅低频标脏持久化，绝不每 tick 全服 broadcast syncData
                mapVars.setDirty();
            }
        }

        // 非旧版凝视机制下，推进 Stage1 / Stage2 靠近与暴走逻辑（仅检查存在观察态雾中人的玩家）
        if (Boolean.TRUE.equals(ManconfigConfiguration.OLD_STALK_MECHANIC.get())) {
            return;
        }

        List<ServerPlayer> candidates = overworld.getPlayers(p ->
                p.isAlive() && !(p instanceof FakePlayer) && !isCreativeOrSpectator(p));
        if (candidates.isEmpty()) {
            return;
        }

        ManfromthefogEntity activeStalker = null;
        ServerPlayer targetPlayer = null;
        for (ServerPlayer p : candidates) {
            AABB box = AABB.ofSize(p.position(), 200.0D, 200.0D, 200.0D);
            List<ManfromthefogEntity> nearby = overworld.getEntitiesOfClass(ManfromthefogEntity.class, box, Entity::isAlive);
            if (!nearby.isEmpty()) {
                activeStalker = nearby.get(0);
                targetPlayer = p;
                break;
            }
        }

        if (activeStalker == null || targetPlayer == null) {
            return;
        }

        mapVars.ring_timer += 1.0D;
        double stage1Rate = Math.max(1.0D, ManconfigConfiguration.STAGE1_SPAWN_RATE.get());
        double stage2Rate = Math.max(stage1Rate + 1.0D, ManconfigConfiguration.STAGE2_SPAWN_RATE.get());

        // Stage 1：拉近至 35~40 格（使用 >= 避免精确相等跳过锁死，且用实体 NBT 标记防重复触发）
        if (mapVars.ring_timer >= stage1Rate && mapVars.ring_timer < stage2Rate
                && !activeStalker.getPersistentData().getBoolean(TAG_STAGE1_DONE)) {
            activeStalker.getPersistentData().putBoolean(TAG_STAGE1_DONE, true);
            BlockPos closerPos = findSafeSurfaceSpawnPos(overworld, targetPlayer.blockPosition(), 35, 45);
            if (closerPos != null) {
                activeStalker.teleportTo(closerPos.getX() + 0.5D, closerPos.getY(), closerPos.getZ() + 0.5D);
            }
            playRandomSpawnSound(overworld, targetPlayer);
        }

        // Stage 2：超时未看时变身攻击态追击（带幂等锁，零 Optional.orElse(null) NPE）
        if (mapVars.ring_timer >= stage2Rate && tryAcquireOneShotLock(activeStalker)) {
            BlockPos stalkerPos = activeStalker.blockPosition();
            activeStalker.discard();
            ManaggresiveEntity aggro = ManModEntities.MANAGGRESIVE.get().spawn(overworld, stalkerPos, MobSpawnType.MOB_SUMMONED);
            if (aggro != null) {
                aggro.setTarget(targetPlayer);
                if (Boolean.TRUE.equals(ManconfigConfiguration.DARKNESS_EFFECT.get())) {
                    int dur = Math.max(1, (int) Math.round(ManconfigConfiguration.DARKNESS_EFFECT_DURATION.get()));
                    targetPlayer.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.DARKNESS, dur, 1, false, false));
                }
            }
            mapVars.ring_timer = 0.0D;
            mapVars.setDirty();
        }
    }

    /**
     * 服务端使用瞬态 AttributeModifier 管理 FogSpeed 附魔移速加成，绝不覆盖玩家基础移速。
     */
    public static void updateFogSpeedModifier(Player player, boolean hasFogSpeed) {
        if (player == null || player.level().isClientSide()) {
            return;
        }
        AttributeInstance speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr == null) {
            return;
        }
        boolean hasMod = speedAttr.getModifier(FOG_SPEED_MODIFIER_UUID) != null;
        if (hasFogSpeed && !hasMod) {
            speedAttr.addTransientModifier(new AttributeModifier(
                    FOG_SPEED_MODIFIER_UUID,
                    "Fog speed enchantment bonus",
                    FOG_SPEED_BONUS,
                    AttributeModifier.Operation.ADDITION
            ));
        } else if (!hasFogSpeed && hasMod) {
            speedAttr.removeModifier(FOG_SPEED_MODIFIER_UUID);
        }
    }

    /**
     * 旧存档邪教徒村民交易迁移：修复原 house.nbt 写入已删除 ID man:cassetteplayer 导致 8 绿宝石换空气的交易。
     */
    public static void migrateLegacyCultistTrades(Entity entity) {
        if (!MftfBugFixConfig.isCoreEnabled() || !(entity instanceof Villager villager) || villager.level().isClientSide()) {
            return;
        }
        if (villager.getVillagerData().getProfession() != ManModVillagerProfessions.CULTIST.get()) {
            return;
        }
        MerchantOffers offers = villager.getOffers();
        if (offers == null || offers.isEmpty()) {
            return;
        }
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer offer = offers.get(i);
            if (offer != null && offer.getResult().isEmpty() && offer.getBaseCostA().is(Items.EMERALD)) {
                MerchantOffer fixed = new MerchantOffer(
                        offer.getBaseCostA().copy(),
                        offer.getCostB().copy(),
                        new ItemStack(ManModBlocks.CASSETTE_RECORDER_BLOCK.get()),
                        offer.getUses(),
                        offer.getMaxUses(),
                        offer.getXp(),
                        offer.getPriceMultiplier(),
                        offer.getDemand()
                );
                offers.set(i, fixed);
            }
        }
    }

    /**
     * 服务端触发单玩家跳杀覆盖层，通过独立 S2C 包只发给目标玩家。
     */
    public static void triggerJumpscareForPlayer(ServerPlayer player, int ticks) {
        MftfJumpscareSyncPacket.sendToPlayer(player, ticks);
    }

    /**
     * 禁睡消息节流，避免创造模式/无法醒来场景每 tick 刷屏 20 条消息。
     */
    public static boolean canSendNoSleepMessage(Player player, long gameTime) {
        if (player == null) {
            return false;
        }
        Long last = NOSLEEP_LAST_MSG_TICK.get(player.getUUID());
        if (last != null && gameTime - last < 40L) {
            return false;
        }
        NOSLEEP_LAST_MSG_TICK.put(player.getUUID(), gameTime);
        return true;
    }

    /**
     * 检查玩家当前打开的菜单是否为有效的磁带机菜单且在合法交互距离内。
     */
    public static boolean isValidCassetteMenu(Player player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        return player.containerMenu instanceof net.mcreator.man.world.inventory.CassetteRecorderGuiMenu menu
                && menu.stillValid(player);
    }

    /**
     * 判断方块是否可安全被雾中人破坏：
     * 排除空气、不可破坏方块（基岩/命令方块/末地门等 destroySpeed < 0）、容器标签与可选的 Container 方块实体。
     */
    public static boolean canBreakBlockSafely(ServerLevel level, BlockPos pos, double maxHardness, boolean allowSpecialTagBypass) {
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return false;
        }
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        // 硬度 < 0 为基岩/屏障/末地传送门框架/命令方块等不可破坏方块，永不破坏
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0.0F) {
            return false;
        }
        if (state.is(TAG_CONTAINER)) {
            return false;
        }
        if (MftfBugFixConfig.isProtectContainersEnabled() && state.hasBlockEntity()) {
            if (level.getBlockEntity(pos) instanceof net.minecraft.world.Container) {
                return false;
            }
        }
        // 门/玻璃/栅栏门在追逐模式允许绕过常规硬度（但依然受基岩/容器/mobGriefing保护）
        if (allowSpecialTagBypass && (state.is(BlockTags.DOORS) || state.is(TAG_GLASS) || state.is(TAG_GLASS_PANES) || state.is(TAG_FENCE_GATES))) {
            return true;
        }
        // 配置设 <= -1.0 或 < 0.0 时按注释语义禁用普通硬度拆方块
        if (maxHardness < 0.0D) {
            return false;
        }
        return hardness <= maxHardness;
    }
}
