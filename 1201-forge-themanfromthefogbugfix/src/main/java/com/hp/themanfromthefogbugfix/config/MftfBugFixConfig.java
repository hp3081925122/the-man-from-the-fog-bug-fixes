package com.hp.themanfromthefogbugfix.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * The Man From The Fog Bug Fixes 双端配置项。
 * 所有读取方法均先校验 SPEC.isLoaded()，防止引导期 Mixin 切入原版类时提前读未加载配置报错。
 */
public final class MftfBugFixConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ForgeConfigSpec.Builder commonBuilder = new ForgeConfigSpec.Builder();
        COMMON = new Common(commonBuilder);
        COMMON_SPEC = commonBuilder.build();

        ForgeConfigSpec.Builder clientBuilder = new ForgeConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();
    }

    private MftfBugFixConfig() {
    }

    public static final class Common {
        public final ForgeConfigSpec.BooleanValue coreAndNetworkFixesEnabled;
        public final ForgeConfigSpec.BooleanValue spawningAndTimerFixesEnabled;
        public final ForgeConfigSpec.BooleanValue entityAiAndHitboxFixesEnabled;
        public final ForgeConfigSpec.BooleanValue fixAggressiveHitbox;
        public final ForgeConfigSpec.IntValue aggressiveFollowRangeCap;
        public final ForgeConfigSpec.BooleanValue blockBreakingAndCombatFixesEnabled;
        public final ForgeConfigSpec.BooleanValue protectContainersAndBlockEntities;

        Common(ForgeConfigSpec.Builder builder) {
            builder.comment("核心框架、网络同步、磁带机容器与旧存档交易修复").push("core");
            coreAndNetworkFixesEnabled = builder
                    .comment("启用 workQueue 加固、网络包线程安全注册、ManModVariables 修复、磁带机容器/包校验及邪教徒空气交易迁移")
                    .define("coreAndNetworkFixesEnabled", true);
            builder.pop();

            builder.comment("全局刷怪计时器、刷怪规则与倒吊雾中人（mftfhang）修复").push("spawning");
            spawningAndTimerFixesEnabled = builder
                    .comment("启用服务端单次计时器、消除每 tick syncData 风暴、尊重 doMobSpawning/和平难度/主世界维度、原生安全找点及倒吊怪修复")
                    .define("spawningAndTimerFixesEnabled", true);
            builder.pop();

            builder.comment("实体追踪半径、分类、碰撞箱、AI 与战利品表修复").push("entities");
            entityAiAndHitboxFixesEnabled = builder
                    .comment("启用 4 实体追踪半径收敛、mftfhang 生物分类修正、tickDeath 去双倍经验、禁用冗余 refreshDimensions、去重 Goal 与战利品表修复")
                    .define("entityAiAndHitboxFixesEnabled", true);
            fixAggressiveHitbox = builder
                    .comment("将攻击态雾中人（managgresive）站立碰撞箱修正为 0.6x2.8、爬行钻洞时动态切回 0.5x0.9，避免砍胸口/头部挥空")
                    .define("fixAggressiveHitbox", true);
            aggressiveFollowRangeCap = builder
                    .comment("攻击态雾中人寻路 FOLLOW_RANGE 上限（原版硬写 200 易引发寻路尖峰，设 200 则保留原值）")
                    .defineInRange("aggressiveFollowRangeCap", 64, 16, 200);
            builder.pop();

            builder.comment("拆方块防护、凝视射线防穿墙、专服安全、精准停音与战斗/附魔修复").push("combat");
            blockBreakingAndCombatFixesEnabled = builder
                    .comment("启用拆方块防挖穿基岩与跨维误拆主世界、尊重 mobGriefing、精准定向停音、FogSpeed 瞬态属性修饰符、跳杀与眼泪免死修复、防穿墙凝视及专服防崩")
                    .define("blockBreakingAndCombatFixesEnabled", true);
            protectContainersAndBlockEntities = builder
                    .comment("拆方块时除 man:container 标签外，额外保护所有带 Container 方块实体的存储容器免被误毁")
                    .define("protectContainersAndBlockEntities", true);
            builder.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue clientRenderOptimizationEnabled;
        public final ForgeConfigSpec.BooleanValue localizeHardcodedTextAndTooltips;
        public final ForgeConfigSpec.BooleanValue showTearUsageTooltip;

        Client(ForgeConfigSpec.Builder builder) {
            builder.comment("客户端渲染优化、GeckoLib 优化与跳杀界面修复").push("client");
            clientRenderOptimizationEnabled = builder
                    .comment("启用 EntityAnimationFactory 防吞动画、4 实体切换 entityCutoutNoCull、模型/发光层缓存与判空、跳杀 GL 状态修复与磁带机 GUI 优化")
                    .define("clientRenderOptimizationEnabled", true);
            localizeHardcodedTextAndTooltips = builder
                    .comment("将磁带机容器标题、禁睡提示、视频/赞助链接与指令提示替换为可翻译语言键")
                    .define("localizeHardcodedTextAndTooltips", true);
            showTearUsageTooltip = builder
                    .comment("为雾中人之泪（Tear of the Man）补充简短可本地化说明，提示 1.4 丢地+手持书的免死仪式用法")
                    .define("showTearUsageTooltip", true);
            builder.pop();
        }
    }

    public static boolean isCoreEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.coreAndNetworkFixesEnabled.get();
    }

    public static boolean isSpawningEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.spawningAndTimerFixesEnabled.get();
    }

    public static boolean isEntitiesEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.entityAiAndHitboxFixesEnabled.get();
    }

    public static boolean isFixAggressiveHitboxEnabled() {
        return isEntitiesEnabled() && (!COMMON_SPEC.isLoaded() || COMMON.fixAggressiveHitbox.get());
    }

    public static int getAggressiveFollowRangeCap() {
        return COMMON_SPEC.isLoaded() ? COMMON.aggressiveFollowRangeCap.get() : 64;
    }

    public static boolean isCombatEnabled() {
        return !COMMON_SPEC.isLoaded() || COMMON.blockBreakingAndCombatFixesEnabled.get();
    }

    public static boolean isProtectContainersEnabled() {
        return isCombatEnabled() && (!COMMON_SPEC.isLoaded() || COMMON.protectContainersAndBlockEntities.get());
    }

    public static boolean isClientRenderOptEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.clientRenderOptimizationEnabled.get();
    }

    public static boolean isLocalizeEnabled() {
        return !CLIENT_SPEC.isLoaded() || CLIENT.localizeHardcodedTextAndTooltips.get();
    }

    public static boolean isShowTearUsageTooltipEnabled() {
        return isLocalizeEnabled() && (!CLIENT_SPEC.isLoaded() || CLIENT.showTearUsageTooltip.get());
    }
}
