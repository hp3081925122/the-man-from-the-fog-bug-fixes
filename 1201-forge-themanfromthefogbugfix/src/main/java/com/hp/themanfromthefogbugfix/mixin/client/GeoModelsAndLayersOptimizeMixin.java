package com.hp.themanfromthefogbugfix.mixin.client;

import com.hp.themanfromthefogbugfix.client.MftfClientHelper;
import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfEntityHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.mcreator.man.entity.ManaggresiveEntity;
import net.mcreator.man.entity.ManfromthefogEntity;
import net.mcreator.man.entity.ManfromthefogbackEntity;
import net.mcreator.man.entity.MftfhangEntity;
import net.mcreator.man.entity.layer.ManaggresiveLayer;
import net.mcreator.man.entity.layer.ManfromthefogLayer;
import net.mcreator.man.entity.layer.ManfromthefogbackLayer;
import net.mcreator.man.entity.layer.MftfhangLayer;
import net.mcreator.man.entity.model.ManaggresiveModel;
import net.mcreator.man.entity.model.ManfromthefogModel;
import net.mcreator.man.entity.model.ManfromthefogbackModel;
import net.mcreator.man.entity.model.MftfhangModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * 统一优化 4 个雾中人 GeckoLib 模型与发光渲染层：
 * 1. 缓存动画、几何体与默认贴图 ResourceLocation，消除每帧重复分配；
 * 2. 为 ManfromthefogbackModel 与 MftfhangModel 的头部动画补充 EntityModelData 判空，防止百科或界面渲染空指针；
 * 3. 发光层遇到隐身实体立即跳过，复用入参 bakedModel 与静态 RenderType 常量，避免重复烘焙查询。
 */
public final class GeoModelsAndLayersOptimizeMixin {

    private GeoModelsAndLayersOptimizeMixin() {
    }

    /**
     * 攻击态雾中人模型资源路径缓存。
     */
    @Mixin(value = ManaggresiveModel.class, remap = false)
    public static abstract class ManaggresiveModelOptimizeMixin {

        @Inject(
                method = "getAnimationResource(Lnet/mcreator/man/entity/ManaggresiveEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheAnimationResource(ManaggresiveEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(MftfEntityHelper.ANIM_FILE_MAN);
            }
        }

        @Inject(
                method = "getModelResource(Lnet/mcreator/man/entity/ManaggresiveEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheModelResource(ManaggresiveEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(MftfEntityHelper.GEO_MAN);
            }
        }

        @Inject(
                method = "getTextureResource(Lnet/mcreator/man/entity/ManaggresiveEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheTextureResource(ManaggresiveEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            String tex = entity != null ? entity.getTexture() : null;
            if (tex == null || tex.isEmpty() || "stalker".equals(tex)) {
                cir.setReturnValue(MftfEntityHelper.TEX_STALKER);
            }
        }
    }

    /**
     * 观察态雾中人模型资源路径缓存。
     */
    @Mixin(value = ManfromthefogModel.class, remap = false)
    public static abstract class ManfromthefogModelOptimizeMixin {

        @Inject(
                method = "getAnimationResource(Lnet/mcreator/man/entity/ManfromthefogEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheAnimationResource(ManfromthefogEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(MftfEntityHelper.ANIM_FILE_MAN);
            }
        }

        @Inject(
                method = "getModelResource(Lnet/mcreator/man/entity/ManfromthefogEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheModelResource(ManfromthefogEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(MftfEntityHelper.GEO_MAN);
            }
        }

        @Inject(
                method = "getTextureResource(Lnet/mcreator/man/entity/ManfromthefogEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheTextureResource(ManfromthefogEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            String tex = entity != null ? entity.getTexture() : null;
            if (tex == null || tex.isEmpty() || "stalker".equals(tex)) {
                cir.setReturnValue(MftfEntityHelper.TEX_STALKER);
            }
        }
    }

    /**
     * 幻影雾中人模型资源路径缓存与头部骨骼数据判空守卫。
     */
    @Mixin(value = ManfromthefogbackModel.class, remap = false)
    public static abstract class ManfromthefogbackModelOptimizeMixin {

        @Inject(
                method = "getAnimationResource(Lnet/mcreator/man/entity/ManfromthefogbackEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheAnimationResource(ManfromthefogbackEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(MftfEntityHelper.ANIM_FILE_MAN);
            }
        }

        @Inject(
                method = "getModelResource(Lnet/mcreator/man/entity/ManfromthefogbackEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheModelResource(ManfromthefogbackEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(MftfEntityHelper.GEO_MAN);
            }
        }

        @Inject(
                method = "getTextureResource(Lnet/mcreator/man/entity/ManfromthefogbackEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheTextureResource(ManfromthefogbackEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            String tex = entity != null ? entity.getTexture() : null;
            if (tex == null || tex.isEmpty() || "stalker".equals(tex)) {
                cir.setReturnValue(MftfEntityHelper.TEX_STALKER);
            }
        }

        @Inject(
                method = "setCustomAnimations(Lnet/mcreator/man/entity/ManfromthefogbackEntity;JLsoftware/bernie/geckolib/core/animation/AnimationState;)V",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$guardMissingEntityModelData(
                ManfromthefogbackEntity animatable,
                long instanceId,
                AnimationState<ManfromthefogbackEntity> animationState,
                CallbackInfo ci
        ) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()
                    && (animationState == null || animationState.getData(DataTickets.ENTITY_MODEL_DATA) == null)) {
                ci.cancel();
            }
        }
    }

    /**
     * 倒吊雾中人模型资源路径缓存与头部骨骼数据判空守卫。
     */
    @Mixin(value = MftfhangModel.class, remap = false)
    public static abstract class MftfhangModelOptimizeMixin {

        @Inject(
                method = "getAnimationResource(Lnet/mcreator/man/entity/MftfhangEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheAnimationResource(MftfhangEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(MftfEntityHelper.ANIM_FILE_MAN);
            }
        }

        @Inject(
                method = "getModelResource(Lnet/mcreator/man/entity/MftfhangEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheModelResource(MftfhangEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()) {
                cir.setReturnValue(MftfEntityHelper.GEO_MAN);
            }
        }

        @Inject(
                method = "getTextureResource(Lnet/mcreator/man/entity/MftfhangEntity;)Lnet/minecraft/resources/ResourceLocation;",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$cacheTextureResource(MftfhangEntity entity, CallbackInfoReturnable<ResourceLocation> cir) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            String tex = entity != null ? entity.getTexture() : null;
            if (tex == null || tex.isEmpty() || "stalker".equals(tex)) {
                cir.setReturnValue(MftfEntityHelper.TEX_STALKER);
            }
        }

        @Inject(
                method = "setCustomAnimations(Lnet/mcreator/man/entity/MftfhangEntity;JLsoftware/bernie/geckolib/core/animation/AnimationState;)V",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$guardMissingEntityModelData(
                MftfhangEntity animatable,
                long instanceId,
                AnimationState<MftfhangEntity> animationState,
                CallbackInfo ci
        ) {
            if (MftfBugFixConfig.isClientRenderOptEnabled()
                    && (animationState == null || animationState.getData(DataTickets.ENTITY_MODEL_DATA) == null)) {
                ci.cancel();
            }
        }
    }

    /**
     * 攻击态雾中人发光层隐身判断、模型复用与 RenderType 静态缓存。
     */
    @Mixin(value = ManaggresiveLayer.class, remap = false)
    public static abstract class ManaggresiveLayerOptimizeMixin extends GeoRenderLayer<ManaggresiveEntity> {

        protected ManaggresiveLayerOptimizeMixin(GeoRenderer<ManaggresiveEntity> entityRendererIn) {
            super(entityRendererIn);
        }

        @Inject(
                method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/mcreator/man/entity/ManaggresiveEntity;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$optimizeGlowLayer(
                PoseStack poseStack,
                ManaggresiveEntity animatable,
                BakedGeoModel bakedModel,
                RenderType renderType,
                MultiBufferSource bufferSource,
                VertexConsumer buffer,
                float partialTick,
                int packedLight,
                int packedOverlay,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            ci.cancel();
            if (animatable == null || animatable.isInvisible() || bufferSource == null) {
                return;
            }
            BakedGeoModel targetModel = bakedModel != null ? bakedModel : this.getDefaultBakedModel(animatable);
            RenderType glowRenderType = MftfClientHelper.EYES_STALKER_GLOW;
            this.getRenderer().reRender(
                    targetModel,
                    poseStack,
                    bufferSource,
                    animatable,
                    glowRenderType,
                    bufferSource.getBuffer(glowRenderType),
                    partialTick,
                    packedLight,
                    OverlayTexture.NO_OVERLAY,
                    1.0F,
                    1.0F,
                    1.0F,
                    1.0F
            );
        }
    }

    /**
     * 观察态雾中人发光层隐身判断、模型复用与 RenderType 静态缓存。
     */
    @Mixin(value = ManfromthefogLayer.class, remap = false)
    public static abstract class ManfromthefogLayerOptimizeMixin extends GeoRenderLayer<ManfromthefogEntity> {

        protected ManfromthefogLayerOptimizeMixin(GeoRenderer<ManfromthefogEntity> entityRendererIn) {
            super(entityRendererIn);
        }

        @Inject(
                method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/mcreator/man/entity/ManfromthefogEntity;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$optimizeGlowLayer(
                PoseStack poseStack,
                ManfromthefogEntity animatable,
                BakedGeoModel bakedModel,
                RenderType renderType,
                MultiBufferSource bufferSource,
                VertexConsumer buffer,
                float partialTick,
                int packedLight,
                int packedOverlay,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            ci.cancel();
            if (animatable == null || animatable.isInvisible() || bufferSource == null) {
                return;
            }
            BakedGeoModel targetModel = bakedModel != null ? bakedModel : this.getDefaultBakedModel(animatable);
            RenderType glowRenderType = MftfClientHelper.EYES_STALKER_GLOW;
            this.getRenderer().reRender(
                    targetModel,
                    poseStack,
                    bufferSource,
                    animatable,
                    glowRenderType,
                    bufferSource.getBuffer(glowRenderType),
                    partialTick,
                    packedLight,
                    OverlayTexture.NO_OVERLAY,
                    1.0F,
                    1.0F,
                    1.0F,
                    1.0F
            );
        }
    }

    /**
     * 幻影雾中人发光层隐身判断、模型复用与 RenderType 静态缓存。
     */
    @Mixin(value = ManfromthefogbackLayer.class, remap = false)
    public static abstract class ManfromthefogbackLayerOptimizeMixin extends GeoRenderLayer<ManfromthefogbackEntity> {

        protected ManfromthefogbackLayerOptimizeMixin(GeoRenderer<ManfromthefogbackEntity> entityRendererIn) {
            super(entityRendererIn);
        }

        @Inject(
                method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/mcreator/man/entity/ManfromthefogbackEntity;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$optimizeGlowLayer(
                PoseStack poseStack,
                ManfromthefogbackEntity animatable,
                BakedGeoModel bakedModel,
                RenderType renderType,
                MultiBufferSource bufferSource,
                VertexConsumer buffer,
                float partialTick,
                int packedLight,
                int packedOverlay,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            ci.cancel();
            if (animatable == null || animatable.isInvisible() || bufferSource == null) {
                return;
            }
            BakedGeoModel targetModel = bakedModel != null ? bakedModel : this.getDefaultBakedModel(animatable);
            RenderType glowRenderType = MftfClientHelper.EYES_STALKER_GLOW;
            this.getRenderer().reRender(
                    targetModel,
                    poseStack,
                    bufferSource,
                    animatable,
                    glowRenderType,
                    bufferSource.getBuffer(glowRenderType),
                    partialTick,
                    packedLight,
                    OverlayTexture.NO_OVERLAY,
                    1.0F,
                    1.0F,
                    1.0F,
                    1.0F
            );
        }
    }

    /**
     * 倒吊雾中人发光层隐身判断、模型复用与 RenderType 静态缓存。
     */
    @Mixin(value = MftfhangLayer.class, remap = false)
    public static abstract class MftfhangLayerOptimizeMixin extends GeoRenderLayer<MftfhangEntity> {

        protected MftfhangLayerOptimizeMixin(GeoRenderer<MftfhangEntity> entityRendererIn) {
            super(entityRendererIn);
        }

        @Inject(
                method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/mcreator/man/entity/MftfhangEntity;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;FII)V",
                at = @At("HEAD"),
                cancellable = true,
                remap = false
        )
        private void mftfBugFix$optimizeGlowLayer(
                PoseStack poseStack,
                MftfhangEntity animatable,
                BakedGeoModel bakedModel,
                RenderType renderType,
                MultiBufferSource bufferSource,
                VertexConsumer buffer,
                float partialTick,
                int packedLight,
                int packedOverlay,
                CallbackInfo ci
        ) {
            if (!MftfBugFixConfig.isClientRenderOptEnabled()) {
                return;
            }
            ci.cancel();
            if (animatable == null || animatable.isInvisible() || bufferSource == null) {
                return;
            }
            BakedGeoModel targetModel = bakedModel != null ? bakedModel : this.getDefaultBakedModel(animatable);
            RenderType glowRenderType = MftfClientHelper.EYES_STALKER_GLOW;
            this.getRenderer().reRender(
                    targetModel,
                    poseStack,
                    bufferSource,
                    animatable,
                    glowRenderType,
                    bufferSource.getBuffer(glowRenderType),
                    partialTick,
                    packedLight,
                    OverlayTexture.NO_OVERLAY,
                    1.0F,
                    1.0F,
                    1.0F,
                    1.0F
            );
        }
    }
}
