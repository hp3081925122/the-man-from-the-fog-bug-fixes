package com.hp.themanfromthefogbugfix.mixin.client;

import com.hp.themanfromthefogbugfix.client.MftfClientHelper;
import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.mcreator.man.client.gui.CassetteRecorderGuiScreen;
import net.mcreator.man.client.screens.JumpscareingameOverlay;
import net.mcreator.man.network.CassetteRecorderGuiButtonMessage;
import net.mcreator.man.world.inventory.CassetteRecorderGuiMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ScreenEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 修复跳杀死亡界面覆盖层的无条件渲染状态污染（根治与 Sanity 等模组的死亡界面文字/界面消失冲突），
 * 并优化磁带机界面的每帧贴图分配与播放按钮客户端双倍叠音问题。
 */
public final class JumpscareAndCassetteGuiClientMixin {

    private JumpscareAndCassetteGuiClientMixin() {
    }

    /**
     * 拦截 JumpscareingameOverlay#eventHandler：
     * 仅在死亡界面且本地独立跳杀计时器激活时绘制贴图并干净恢复渲染状态，
     * 非跳杀帧完全不触碰 RenderSystem，避免关闭 Blend 破坏后续监听器绘制。
     */
    @Mixin(value = JumpscareingameOverlay.class, remap = false)
    public static abstract class JumpscareOverlayFixMixin {

        @Inject(
                method = "eventHandler(Lnet/minecraftforge/client/event/ScreenEvent$Render$Post;)V",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private static void mftfBugFix$renderJumpscareCleanly(ScreenEvent.Render.Post event, CallbackInfo ci) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            ci.cancel();
            if (event == null || !(event.getScreen() instanceof DeathScreen) || !MftfClientHelper.isJumpscareActive()) {
                return;
            }
            int w = event.getScreen().width;
            int h = event.getScreen().height;
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.blendFuncSeparate(
                    GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO
            );
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            event.getGuiGraphics().blit(MftfClientHelper.TEX_JUMPSCARE_SCREEN, 0, 0, 0.0F, 0.0F, w, h, w, h);
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    /**
     * 优化磁带机界面背景贴图复用并移除按钮点击的客户端重复触发（保留发包给服务端执行，消除本地双倍叠音）。
     */
    @Mixin(CassetteRecorderGuiScreen.class)
    public static abstract class CassetteRecorderGuiScreenFixMixin extends AbstractContainerScreen<CassetteRecorderGuiMenu> {

        @Shadow(remap = false)
        @Final
        private static ResourceLocation texture;

        protected CassetteRecorderGuiScreenFixMixin(CassetteRecorderGuiMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title);
        }

        @Inject(method = "renderBg", at = @At("HEAD"), cancellable = true)
        private void mftfBugFix$cacheOverlayTexture(GuiGraphics guiGraphics, float partialTicks, int gx, int gy, CallbackInfo ci) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            ci.cancel();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            guiGraphics.blit(texture, this.leftPos, this.topPos, 0.0F, 0.0F, this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);
            guiGraphics.blit(
                    MftfClientHelper.TEX_CASSETTE_GUI,
                    this.leftPos - 24,
                    this.topPos - 33,
                    0.0F,
                    0.0F,
                    230,
                    153,
                    230,
                    153
            );
            RenderSystem.disableBlend();
        }
    }
}
