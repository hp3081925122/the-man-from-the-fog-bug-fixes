package com.hp.themanfromthefogbugfix.mixin.client;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfEntityHelper;
import net.mcreator.man.client.renderer.ManaggresiveRenderer;
import net.mcreator.man.client.renderer.ManfromthefogRenderer;
import net.mcreator.man.client.renderer.ManfromthefogbackRenderer;
import net.mcreator.man.client.renderer.MftfhangRenderer;
import net.mcreator.man.entity.ManaggresiveEntity;
import net.mcreator.man.entity.ManfromthefogEntity;
import net.mcreator.man.entity.ManfromthefogbackEntity;
import net.mcreator.man.entity.MftfhangEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 将 4 个纯二值透明度雾中人实体渲染器的渲染类型从 entityTranslucent 切换为 entityCutoutNoCull，
 * 消除水体、玻璃与云层透视排序异常及光影阴影异常，同时复用入参贴图避免重复查询。
 */
public final class GeoRendererCutoutMixin {

    private GeoRendererCutoutMixin() {
    }

    /**
     * 攻击态雾中人渲染器切换为 entityCutoutNoCull。
     */
    @Mixin(value = ManaggresiveRenderer.class, remap = false)
    public static abstract class ManaggresiveRendererCutoutMixin {

        @Inject(
                method = "getRenderType(Lnet/mcreator/man/entity/ManaggresiveEntity;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/renderer/MultiBufferSource;F)Lnet/minecraft/client/renderer/RenderType;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$useCutoutRenderType(
                ManaggresiveEntity animatable,
                ResourceLocation texture,
                MultiBufferSource bufferSource,
                float partialTick,
                CallbackInfoReturnable<RenderType> cir
        ) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(RenderType.entityCutoutNoCull(texture != null ? texture : MftfEntityHelper.TEX_STALKER));
            }
        }
    }

    /**
     * 观察态雾中人渲染器切换为 entityCutoutNoCull。
     */
    @Mixin(value = ManfromthefogRenderer.class, remap = false)
    public static abstract class ManfromthefogRendererCutoutMixin {

        @Inject(
                method = "getRenderType(Lnet/mcreator/man/entity/ManfromthefogEntity;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/renderer/MultiBufferSource;F)Lnet/minecraft/client/renderer/RenderType;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$useCutoutRenderType(
                ManfromthefogEntity animatable,
                ResourceLocation texture,
                MultiBufferSource bufferSource,
                float partialTick,
                CallbackInfoReturnable<RenderType> cir
        ) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(RenderType.entityCutoutNoCull(texture != null ? texture : MftfEntityHelper.TEX_STALKER));
            }
        }
    }

    /**
     * 幻影雾中人渲染器切换为 entityCutoutNoCull。
     */
    @Mixin(value = ManfromthefogbackRenderer.class, remap = false)
    public static abstract class ManfromthefogbackRendererCutoutMixin {

        @Inject(
                method = "getRenderType(Lnet/mcreator/man/entity/ManfromthefogbackEntity;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/renderer/MultiBufferSource;F)Lnet/minecraft/client/renderer/RenderType;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$useCutoutRenderType(
                ManfromthefogbackEntity animatable,
                ResourceLocation texture,
                MultiBufferSource bufferSource,
                float partialTick,
                CallbackInfoReturnable<RenderType> cir
        ) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(RenderType.entityCutoutNoCull(texture != null ? texture : MftfEntityHelper.TEX_STALKER));
            }
        }
    }

    /**
     * 倒吊雾中人渲染器切换为 entityCutoutNoCull。
     */
    @Mixin(value = MftfhangRenderer.class, remap = false)
    public static abstract class MftfhangRendererCutoutMixin {

        @Inject(
                method = "getRenderType(Lnet/mcreator/man/entity/MftfhangEntity;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/renderer/MultiBufferSource;F)Lnet/minecraft/client/renderer/RenderType;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$useCutoutRenderType(
                MftfhangEntity animatable,
                ResourceLocation texture,
                MultiBufferSource bufferSource,
                float partialTick,
                CallbackInfoReturnable<RenderType> cir
        ) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(RenderType.entityCutoutNoCull(texture != null ? texture : MftfEntityHelper.TEX_STALKER));
            }
        }
    }
}
