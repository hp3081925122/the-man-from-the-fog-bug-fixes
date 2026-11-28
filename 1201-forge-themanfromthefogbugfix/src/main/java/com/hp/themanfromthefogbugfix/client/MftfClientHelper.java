package com.hp.themanfromthefogbugfix.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * 纯客户端共享渲染常量与独立玩家跳杀计时器（与服务端严格隔离）。
 */
public final class MftfClientHelper {
    public static final ResourceLocation TEX_JUMPSCARE_SCREEN = new ResourceLocation("man", "textures/screens/the_man_from_the_fog.png");
    public static final ResourceLocation TEX_CASSETTE_GUI = new ResourceLocation("man", "textures/screens/cassette_recorder_overlay.png");
    public static final RenderType EYES_STALKER_GLOW = RenderType.eyes(new ResourceLocation("man", "textures/entities/stalker_glow.png"));

    private static volatile int localJumpscareTicks = 0;

    private MftfClientHelper() {
    }

    public static void setJumpscareTicks(int ticks) {
        localJumpscareTicks = Math.max(0, ticks);
    }

    public static int getJumpscareTicks() {
        return localJumpscareTicks;
    }

    public static boolean isJumpscareActive() {
        return localJumpscareTicks > 0;
    }

    public static void tickClient() {
        int current = localJumpscareTicks;
        if (current > 0) {
            localJumpscareTicks = current - 1;
        }
    }

    public static void resetClientState() {
        localJumpscareTicks = 0;
    }
}
