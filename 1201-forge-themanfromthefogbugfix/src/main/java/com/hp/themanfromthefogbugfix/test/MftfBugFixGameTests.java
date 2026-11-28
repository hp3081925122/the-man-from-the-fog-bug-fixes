package com.hp.themanfromthefogbugfix.test;

import com.hp.themanfromthefogbugfix.TheManFromTheFogBugFixMod;
import com.hp.themanfromthefogbugfix.helper.MftfBugFixHelper;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.mcreator.man.ManMod;
import net.mcreator.man.block.entity.CassetteRecorderBlockEntity;
import net.mcreator.man.entity.ManaggresiveEntity;
import net.mcreator.man.init.ManModBlocks;
import net.mcreator.man.init.ManModEnchantments;
import net.mcreator.man.init.ManModEntities;
import net.mcreator.man.init.ManModItems;
import net.mcreator.man.init.ManModVillagerProfessions;
import net.mcreator.man.network.ManModVariables;
import net.mcreator.man.procedures.EntchantmentTickProcedure;
import net.mcreator.man.procedures.JumpscareDisplayOverlayIngameProcedure;
import net.mcreator.man.procedures.KilledManProcedure;
import net.mcreator.man.procedures.ManaggresiveOnInitialEntitySpawnProcedure;
import net.mcreator.man.procedures.MftfhangNaturalEntitySpawningConditionProcedure;
import net.mcreator.man.procedures.NosleepProcedure;
import net.mcreator.man.procedures.SpawnsoundProcedure;
import net.mcreator.man.world.inventory.CassetteRecorderGuiMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Pose;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.spongepowered.asm.mixin.MixinEnvironment;

/**
 * The Man From The Fog Bug Fixes（1.20.1 Forge）服务端自动化 GameTest 回归验收套件。
 * 覆盖 Mixin 全量审计、延迟队列与变量加固、磁带机方块与容器、邪教徒结构与旧档交易迁移、
 * 附魔属性与减伤修复、实体追踪/碰撞箱/分类/战利品、拆方块防护、跳杀与击杀进度、倒吊怪刷怪与初始化幂等、专服辅助安全。
 */
@GameTestHolder(TheManFromTheFogBugFixMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MftfBugFixGameTests {

    private MftfBugFixGameTests() {
    }

    /**
     * 1. 全量强制审计所有已加载 Mixin，校验目标类、签名与映射零异常。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void mixinEnvironmentAudit(GameTestHelper helper) {
        MixinEnvironment.getCurrentEnvironment().audit();
        helper.succeed();
    }

    /**
     * 2. 校验延迟任务队列 tick<=0 不泄漏、单任务抛异常不阻断后续任务，
     * 以及 PlayerVariables#readNBT(null) 判空与 SavedDataSyncMessage 空数据编解码对称。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void workQueueAndVariablesHardening(GameTestHelper helper) {
        ManModVariables.PlayerVariables playerVars = new ManModVariables.PlayerVariables();
        playerVars.readNBT(null);

        ManModVariables.SavedDataSyncMessage nullDataMsg = new ManModVariables.SavedDataSyncMessage(0, null);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        ManModVariables.SavedDataSyncMessage.buffer(nullDataMsg, buf);
        ManModVariables.SavedDataSyncMessage decoded = new ManModVariables.SavedDataSyncMessage(buf);
        helper.assertTrue(decoded != null, "SavedDataSyncMessage 空数据解码结果为 null");
        helper.assertTrue(buf.readableBytes() == 0,
                "SavedDataSyncMessage 空数据编解码不对称，剩余未读字节数=" + buf.readableBytes());

        AtomicBoolean negativeTickExecuted = new AtomicBoolean(false);
        AtomicBoolean zeroTickExecuted = new AtomicBoolean(false);
        AtomicBoolean postErrorExecuted = new AtomicBoolean(false);

        ManMod.queueServerWork(-5, () -> negativeTickExecuted.set(true));
        ManMod.queueServerWork(0, () -> {
            throw new RuntimeException("GameTest 预期异常：验证 workQueue 单任务异常隔离");
        });
        ManMod.queueServerWork(0, () -> zeroTickExecuted.set(true));
        ManMod.queueServerWork(2, () -> postErrorExecuted.set(true));

        helper.runAfterDelay(6, () -> {
            helper.assertTrue(negativeTickExecuted.get(), "workQueue 传入 tick=-5 的任务未能执行");
            helper.assertTrue(zeroTickExecuted.get(), "workQueue 传入 tick=0 的任务未能执行");
            helper.assertTrue(postErrorExecuted.get(), "workQueue 前置任务异常后阻断了后续任务执行");
            helper.succeed();
        });
    }

    /**
     * 3. 校验磁带机方块地图色与镐掘标签、方块实体槽位数组缓存与物品白名单，
     * 以及未绑定状态的 CassetteRecorderGuiMenu#stillValid 返回 false。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cassetteRecorderBlockAndBeHardening(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockState recorderState = ManModBlocks.CASSETTE_RECORDER_BLOCK.get().defaultBlockState();

        helper.assertTrue(recorderState.is(BlockTags.MINEABLE_WITH_PICKAXE),
                "磁带机方块未命中 minecraft:mineable/pickaxe 标签");

        try {
            level.setBlockAndUpdate(pos, recorderState);
            MapColor mapColor = recorderState.getMapColor(level, pos);
            helper.assertTrue(mapColor != MapColor.NONE,
                    "磁带机方块地图色仍为 MapColor.NONE，将在地图上隐形");

            BlockEntity blockEntity = level.getBlockEntity(pos);
            helper.assertTrue(blockEntity instanceof CassetteRecorderBlockEntity,
                    "放置磁带机后未能获取 CassetteRecorderBlockEntity");
            CassetteRecorderBlockEntity be = (CassetteRecorderBlockEntity) blockEntity;

            int[] slotsUp = be.getSlotsForFace(Direction.UP);
            int[] slotsNorth = be.getSlotsForFace(Direction.NORTH);
            helper.assertTrue(slotsUp.length == 2,
                    "磁带机 BE getSlotsForFace 应返回固定 2 槽，实际长度=" + slotsUp.length);
            helper.assertTrue(slotsUp == slotsNorth,
                    "磁带机 BE getSlotsForFace 未复用静态缓存数组实例");
            helper.assertTrue(!be.canPlaceItem(0, new ItemStack(Items.COBBLESTONE)),
                    "磁带机 BE canPlaceItem 应拒绝非磁带杂物");
            helper.assertTrue(be.canPlaceItem(0, new ItemStack(ManModItems.CASSETTE_1SAFETYINSTRUCTIONS.get())),
                    "磁带机 BE canPlaceItem 应允许安全指南磁带");

            Player player = helper.makeMockSurvivalPlayer();
            CassetteRecorderGuiMenu unboundMenu = new CassetteRecorderGuiMenu(1, player.getInventory(), null);
            helper.assertTrue(!unboundMenu.stillValid(player),
                    "未绑定的 CassetteRecorderGuiMenu#stillValid 应返回 false");
        } finally {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        helper.succeed();
    }

    /**
     * 4. 校验数据包覆写后的 man:house 结构不含已删除的 man:cassetteplayer 且包含 man:cassette_recorder_block，
     * 同时验证旧存档邪教徒空气交易可自动迁移为磁带机。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cultistHouseStructureAndLegacyTradeMigration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 2, 0));

        Optional<StructureTemplate> houseOpt = level.getStructureManager().get(new ResourceLocation("man", "house"));
        helper.assertTrue(houseOpt.isPresent(), "未能从结构管理器加载 man:house");
        String houseNbtText = houseOpt.get().save(new CompoundTag()).toString();
        helper.assertTrue(houseNbtText.contains("man:cassette_recorder_block"),
                "man:house 结构 NBT 中未找到修复后的 man:cassette_recorder_block");
        helper.assertTrue(!houseNbtText.contains("man:cassetteplayer"),
                "man:house 结构 NBT 中仍残留已删除物品 man:cassetteplayer");

        Villager cultist = EntityType.VILLAGER.create(level);
        helper.assertTrue(cultist != null, "无法创建测试用邪教徒村民");
        try {
            cultist.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            cultist.setVillagerData(cultist.getVillagerData()
                    .setProfession(ManModVillagerProfessions.CULTIST.get())
                    .setLevel(1));
            MerchantOffers offers = new MerchantOffers();
            offers.add(new MerchantOffer(new ItemStack(Items.EMERALD, 2), new ItemStack(Blocks.CHISELED_POLISHED_BLACKSTONE), 10, 1, 0.05F));
            offers.add(new MerchantOffer(new ItemStack(Items.EMERALD, 8), ItemStack.EMPTY, 1, 5, 0.07F));
            cultist.setOffers(offers);

            MftfBugFixHelper.migrateLegacyCultistTrades(cultist);
            ItemStack migratedResult = cultist.getOffers().get(1).getResult();
            helper.assertTrue(migratedResult.is(ManModBlocks.CASSETTE_RECORDER_BLOCK.get().asItem()),
                    "旧存档邪教徒空气交易未修复为磁带机，实际结果=" + migratedResult);
        } finally {
            cultist.discard();
        }
        helper.succeed();
    }

    /**
     * 5. 校验 FogSpeed 附魔通过瞬态修饰符加减速且绝不篡改玩家自定义基础移速，
     * 并验证 FogProtection 附魔对 BYPASSES_INVULNERABILITY（genericKill）伤害返回 0。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fogSpeedAttributeModifierAndFogProtectionBypass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockSurvivalPlayer();
        AttributeInstance speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(speedAttr != null, "测试玩家缺少 MOVEMENT_SPEED 属性");

        speedAttr.setBaseValue(0.15D);
        EntchantmentTickProcedure.execute(player);
        helper.assertTrue(Math.abs(speedAttr.getBaseValue() - 0.15D) < 1.0E-6D,
                "未穿 FogSpeed 靴子时基础移速被篡改，实际为 " + speedAttr.getBaseValue());
        helper.assertTrue(speedAttr.getModifier(MftfBugFixHelper.FOG_SPEED_MODIFIER_UUID) == null,
                "未穿 FogSpeed 靴子时不应挂载瞬态移速修饰符");

        ItemStack boots = new ItemStack(Items.IRON_BOOTS);
        boots.enchant(ManModEnchantments.FOGSPEED.get(), 1);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        EntchantmentTickProcedure.execute(player);
        helper.assertTrue(Math.abs(speedAttr.getBaseValue() - 0.15D) < 1.0E-6D,
                "穿戴 FogSpeed 靴子后基础移速被篡改，实际为 " + speedAttr.getBaseValue());
        AttributeModifier mod = speedAttr.getModifier(MftfBugFixHelper.FOG_SPEED_MODIFIER_UUID);
        helper.assertTrue(mod != null, "穿戴 FogSpeed 靴子后未挂载瞬态移速修饰符");
        helper.assertTrue(Math.abs(mod.getAmount() - MftfBugFixHelper.FOG_SPEED_BONUS) < 1.0E-6D,
                "FogSpeed 瞬态移速修饰符数值异常，期望 +0.035，实际为 " + mod.getAmount());

        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        EntchantmentTickProcedure.execute(player);
        helper.assertTrue(Math.abs(speedAttr.getBaseValue() - 0.15D) < 1.0E-6D,
                "脱下 FogSpeed 靴子后基础移速被篡改，实际为 " + speedAttr.getBaseValue());
        helper.assertTrue(speedAttr.getModifier(MftfBugFixHelper.FOG_SPEED_MODIFIER_UUID) == null,
                "脱下 FogSpeed 靴子后瞬态移速修饰符未被移除");

        int bypassProtection = ManModEnchantments.FOG_PROTECTION.get().getDamageProtection(1, level.damageSources().genericKill());
        helper.assertTrue(bypassProtection == 0,
                "FogProtection 对 genericKill(BYPASSES_INVULNERABILITY) 应返回 0，实际为 " + bypassProtection);
        int normalProtection = ManModEnchantments.FOG_PROTECTION.get().getDamageProtection(1, level.damageSources().generic());
        helper.assertTrue(normalProtection > 0,
                "FogProtection 对常规伤害应保留正向减伤，实际为 " + normalProtection);

        helper.succeed();
    }

    /**
     * 6. 校验 4 个实体追踪半径 <=12、倒吊雾中人分类为 MONSTER、
     * 攻击态雾中人站立/下蹲动态碰撞箱切换，以及 man:entities/managgresive 战利品表非空。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void entityTrackingHitboxCategoryAndLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 2, 0));

        helper.assertTrue(ManModEntities.MANFROMTHEFOG.get().clientTrackingRange() <= 12,
                "manfromthefog 追踪半径超限：" + ManModEntities.MANFROMTHEFOG.get().clientTrackingRange());
        helper.assertTrue(ManModEntities.MANAGGRESIVE.get().clientTrackingRange() <= 12,
                "managgresive 追踪半径超限：" + ManModEntities.MANAGGRESIVE.get().clientTrackingRange());
        helper.assertTrue(ManModEntities.MANFROMTHEFOGBACK.get().clientTrackingRange() <= 12,
                "manfromthefogback 追踪半径超限：" + ManModEntities.MANFROMTHEFOGBACK.get().clientTrackingRange());
        helper.assertTrue(ManModEntities.MFTFHANG.get().clientTrackingRange() <= 12,
                "mftfhang 追踪半径超限：" + ManModEntities.MFTFHANG.get().clientTrackingRange());

        helper.assertTrue(ManModEntities.MFTFHANG.get().getCategory() == MobCategory.MONSTER,
                "mftfhang 生物分类应为 MONSTER，实际为 " + ManModEntities.MFTFHANG.get().getCategory());

        ManaggresiveEntity aggro = ManModEntities.MANAGGRESIVE.get().create(level);
        helper.assertTrue(aggro != null, "无法创建 ManaggresiveEntity");
        try {
            aggro.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            aggro.setShiftKeyDown(false);
            EntityDimensions standing = aggro.getDimensions(Pose.STANDING);
            helper.assertTrue(Math.abs(standing.width - 0.6F) < 1.0E-4F && Math.abs(standing.height - 2.8F) < 1.0E-4F,
                    "攻击态雾中人站立碰撞箱应为 0.6x2.8，实际为 " + standing.width + "x" + standing.height);

            aggro.setShiftKeyDown(true);
            EntityDimensions crawling = aggro.getDimensions(Pose.STANDING);
            helper.assertTrue(Math.abs(crawling.width - 0.5F) < 1.0E-4F && Math.abs(crawling.height - 0.9F) < 1.0E-4F,
                    "攻击态雾中人下蹲爬行碰撞箱应为 0.5x0.9，实际为 " + crawling.width + "x" + crawling.height);
        } finally {
            aggro.discard();
        }

        LootTable aggroLoot = level.getServer().getLootData().getLootTable(
                new ResourceLocation("man", "entities/managgresive")
        );
        helper.assertTrue(aggroLoot != LootTable.EMPTY,
                "man:entities/managgresive 战利品表加载为空");

        helper.succeed();
    }

    /**
     * 7. 校验拆方块防护永不破坏基岩、maxHardness=-1.0 禁用普通方块破坏、
     * 箱子与潜影盒等容器受保护，以及 mobGriefing=false 拦截一切破坏。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void blockBreakingProtectsBedrockContainersAndMobGriefing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos bedrockPos = helper.absolutePos(new BlockPos(0, 2, 0));
        BlockPos stonePos = helper.absolutePos(new BlockPos(1, 2, 0));
        BlockPos chestPos = helper.absolutePos(new BlockPos(2, 2, 0));
        BlockPos shulkerPos = helper.absolutePos(new BlockPos(3, 2, 0));

        GameRules.BooleanValue mobGriefingRule = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean originalMobGriefing = mobGriefingRule.get();

        try {
            level.setBlockAndUpdate(bedrockPos, Blocks.BEDROCK.defaultBlockState());
            level.setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(shulkerPos, Blocks.SHULKER_BOX.defaultBlockState());

            mobGriefingRule.set(true, level.getServer());
            helper.assertTrue(!MftfBugFixHelper.canBreakBlockSafely(level, bedrockPos, 5.0D, true),
                    "拆方块防护在 maxHardness=5.0 时未能阻止破坏基岩");
            helper.assertTrue(!MftfBugFixHelper.canBreakBlockSafely(level, bedrockPos, -1.0D, true),
                    "拆方块防护在 maxHardness=-1.0 时未能阻止破坏基岩");
            helper.assertTrue(!MftfBugFixHelper.canBreakBlockSafely(level, stonePos, -1.0D, false),
                    "maxHardness=-1.0 应当禁用普通方块破坏");
            helper.assertTrue(MftfBugFixHelper.canBreakBlockSafely(level, stonePos, 2.0D, false),
                    "开启 mobGriefing 且硬度允许时应允许破坏普通石头");
            helper.assertTrue(!MftfBugFixHelper.canBreakBlockSafely(level, chestPos, 5.0D, true),
                    "箱子容器应受到拆方块保护");
            helper.assertTrue(!MftfBugFixHelper.canBreakBlockSafely(level, shulkerPos, 5.0D, true),
                    "潜影盒容器应受到拆方块保护");

            mobGriefingRule.set(false, level.getServer());
            helper.assertTrue(!MftfBugFixHelper.canBreakBlockSafely(level, stonePos, 5.0D, true),
                    "关闭 RULE_MOBGRIEFING 后仍允许破坏方块");
        } finally {
            mobGriefingRule.set(originalMobGriefing, level.getServer());
            level.setBlockAndUpdate(bedrockPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(stonePos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(chestPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(shulkerPos, Blocks.AIR.defaultBlockState());
        }
        helper.succeed();
    }

    /**
     * 8. 校验无近身 ManaggresiveEntity 时 JumpscareDisplayOverlayIngameProcedure 零空指针，
     * 且 KilledManProcedure 对 25 格远击杀者也能无异常执行。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void jumpscareTearRevivalNoNpeAndRangedKillAdvancement(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 2, 0));

        Player victim = helper.makeMockSurvivalPlayer();
        victim.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);

        ManaggresiveEntity distantMan = ManModEntities.MANAGGRESIVE.get().create(level);
        ManaggresiveEntity slainMan = ManModEntities.MANAGGRESIVE.get().create(level);
        helper.assertTrue(distantMan != null && slainMan != null, "无法创建测试用 ManaggresiveEntity");

        try {
            // 将攻击态雾中人置于 30 格外（超出原 ±5 格搜索范围），验证不会抛出 NPE
            distantMan.moveTo(pos.getX() + 30.5, pos.getY(), pos.getZ() + 0.5);
            level.addFreshEntity(distantMan);
            JumpscareDisplayOverlayIngameProcedure.execute(
                    level, victim.getX(), victim.getY(), victim.getZ(), victim, distantMan
            );

            // 验证 25 格远远程击杀者触发 KilledManProcedure 不抛空指针或距离过滤异常
            slainMan.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            level.addFreshEntity(slainMan);
            ServerPlayer rangedKiller = FakePlayerFactory.getMinecraft(level);
            rangedKiller.moveTo(pos.getX() + 25.5, pos.getY(), pos.getZ() + 0.5);
            KilledManProcedure.execute(
                    level, slainMan.getX(), slainMan.getY(), slainMan.getZ(), slainMan, rangedKiller
            );
        } finally {
            if (!distantMan.isRemoved()) {
                distantMan.discard();
            }
            if (!slainMan.isRemoved()) {
                slainMan.discard();
            }
        }
        helper.succeed();
    }

    /**
     * 9. 校验倒吊雾中人自然刷怪条件在白天返回 false 且无坐标错位异常，
     * 并验证 ManaggresiveOnInitialEntitySpawnProcedure 具备 TAG_INIT_DONE 幂等锁（连续调用 2 次仅初始化 1 次）。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void mftfhangSpawnSafetyAndInitialSpawnIdempotency(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 2, 0));

        long originalDayTime = level.getDayTime();
        ManaggresiveEntity aggro = ManModEntities.MANAGGRESIVE.get().create(level);
        helper.assertTrue(aggro != null, "无法创建初始化幂等测试用 ManaggresiveEntity");

        try {
            // 强制设为正午白天，验证倒吊雾中人拒绝生成且不因坐标非对称异常
            level.setDayTime(6000L);
            boolean canSpawnAtDay = MftfhangNaturalEntitySpawningConditionProcedure.execute(
                    level, pos.getX() + 17, pos.getY(), pos.getZ() - 9
            );
            helper.assertTrue(!canSpawnAtDay, "倒吊雾中人自然刷怪条件在白天应返回 false");

            // 校验首次初始化写入幂等标记，第二次重复调用不覆盖已有状态
            aggro.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            helper.assertTrue(!aggro.getPersistentData().getBoolean(MftfBugFixHelper.TAG_INIT_DONE),
                    "新创建实体在初始化前不应提前带有 TAG_INIT_DONE 标记");

            ManaggresiveOnInitialEntitySpawnProcedure.execute(level, aggro.getX(), aggro.getY(), aggro.getZ(), aggro);
            helper.assertTrue(aggro.getPersistentData().getBoolean(MftfBugFixHelper.TAG_INIT_DONE),
                    "首次执行初始生成过程后未写入 TAG_INIT_DONE 幂等标记");
            helper.assertTrue(aggro.getPersistentData().getBoolean("ready"),
                    "首次执行初始生成过程后未设置 ready 标记");

            // 写入哨兵值后二次触发，若幂等生效则哨兵值必须原样保持
            aggro.getPersistentData().putDouble("deadline", 12345.0D);
            ManaggresiveOnInitialEntitySpawnProcedure.execute(level, aggro.getX(), aggro.getY(), aggro.getZ(), aggro);
            helper.assertTrue(Math.abs(aggro.getPersistentData().getDouble("deadline") - 12345.0D) < 1.0E-6D,
                    "重复执行初始生成过程覆写了 deadline，幂等锁未生效");
        } finally {
            level.setDayTime(originalDayTime);
            aggro.discard();
        }
        helper.succeed();
    }

    /**
     * 10. 校验专服安全游戏模式判断对 null 返回 false 且无客户端类依赖，
     * 并验证 NosleepProcedure 与 SpawnsoundProcedure 在服务端安全执行零异常。
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void globalTimerAndDedicatedServerHelpers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 2, 0));
        Player player = helper.makeMockSurvivalPlayer();
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);

        helper.assertTrue(!MftfBugFixHelper.isGameMode(null, GameType.SURVIVAL),
                "isGameMode 对 null 实体应返回 false");
        helper.assertTrue(!MftfBugFixHelper.isGameMode(player, null),
                "isGameMode 对 null 模式应返回 false");
        helper.assertTrue(!MftfBugFixHelper.isSurvivalOrAdventure(null),
                "isSurvivalOrAdventure 对 null 实体应返回 false");
        helper.assertTrue(!MftfBugFixHelper.isCreativeOrSpectator(null),
                "isCreativeOrSpectator 对 null 实体应返回 false");
        helper.assertTrue(MftfBugFixHelper.isSurvivalOrAdventure(player),
                "生存模式测试玩家应满足 isSurvivalOrAdventure");
        helper.assertTrue(!MftfBugFixHelper.isCreativeOrSpectator(player),
                "生存模式测试玩家不应满足 isCreativeOrSpectator");

        NosleepProcedure.execute(level, player.getX(), player.getY(), player.getZ(), player);
        SpawnsoundProcedure.execute(level, player);

        helper.succeed();
    }
}
