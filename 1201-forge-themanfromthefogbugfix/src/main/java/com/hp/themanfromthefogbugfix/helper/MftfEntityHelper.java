package com.hp.themanfromthefogbugfix.helper;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import software.bernie.geckolib.core.animation.RawAnimation;

/**
 * 位于 mixin 包外的实体与动画共享常量助手（避免 MCR-44⑥⑦ 的类加载与 clinit 顺序异常）。
 */
public final class MftfEntityHelper {
    // 攻击态雾中人动态碰撞箱：站立贴合 3.22 格高模型，爬行钻 1 格矮洞时切回 0.5x0.9
    public static final EntityDimensions AGGRO_STANDING = EntityDimensions.scalable(0.6F, 2.8F);
    public static final EntityDimensions AGGRO_CRAWLING = EntityDimensions.scalable(0.5F, 0.9F);
    public static final EntityDimensions HANG_STANDING = EntityDimensions.scalable(0.6F, 2.6F);

    // 预分配静态 RawAnimation 常量，消除每帧堆分配
    public static final RawAnimation ANIM_STARE = RawAnimation.begin().thenLoop("stare");
    public static final RawAnimation ANIM_SWIM = RawAnimation.begin().thenLoop("swim");
    public static final RawAnimation ANIM_CRAWL_2 = RawAnimation.begin().thenLoop("crawl_2");
    public static final RawAnimation ANIM_CLIMB = RawAnimation.begin().thenLoop("climb");
    public static final RawAnimation ANIM_CRAWL = RawAnimation.begin().thenLoop("crawl");
    public static final RawAnimation ANIM_HANG = RawAnimation.begin().thenLoop("hang");

    // 预分配模型与贴图 ResourceLocation 常量
    public static final ResourceLocation TEX_STALKER = new ResourceLocation("man", "textures/entities/stalker.png");
    public static final ResourceLocation TEX_STALKER_GLOW = new ResourceLocation("man", "textures/entities/stalker_glow.png");
    public static final ResourceLocation GEO_MAN = new ResourceLocation("man", "geo/the_man_from_the_fog.geo.json");
    public static final ResourceLocation ANIM_FILE_MAN = new ResourceLocation("man", "animations/the_man_from_the_fog.animation.json");

    // 实体追踪半径收敛（区块）
    public static final int TRACKING_RANGE_STALKER = 10;
    public static final int TRACKING_RANGE_AGGRO = 12;
    public static final int TRACKING_RANGE_HANG = 8;

    private MftfEntityHelper() {
    }
}
