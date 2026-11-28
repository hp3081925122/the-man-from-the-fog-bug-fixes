package com.hp.themanfromthefogbugfix.mixin.entity;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import com.hp.themanfromthefogbugfix.helper.MftfEntityHelper;
import net.mcreator.man.init.ManModEntities;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.RegistryObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 修复 MCR-14 及碰撞箱注册缺陷：
 * 1. 收敛 4 个实体的追踪半径（同步覆写 clientTrackingRange 与 Forge 的 trackingRangeSupplier）；
 * 2. 将 mftfhang 生物分类由 AMBIENT 修正为 MONSTER，防止绕过和平模式与敌对刷怪上限；
 * 3. 在启用碰撞箱修复时，将 managgresive 与 mftfhang 基础碰撞箱修正为贴合 3.22 格高模型的站立尺寸。
 */
@Mixin(value = ManModEntities.class, remap = false)
public abstract class EntityTypeRegistrationMixin {

    @Inject(method = "register", at = @At("HEAD"))
    private static <T extends Entity> void mftf$fixEntityRegistration(
            String registryname,
            EntityType.Builder<T> entityTypeBuilder,
            CallbackInfoReturnable<RegistryObject<EntityType<T>>> cir
    ) {
        if (!MftfBugFixConfig.isEntitiesEnabled() || registryname == null || entityTypeBuilder == null) {
            return;
        }
        EntityTypeBuilderAccessor accessor = (EntityTypeBuilderAccessor) entityTypeBuilder;

        switch (registryname) {
            case "managgresive" -> {
                // 收敛追击态雾中人追踪半径至 12 区块（原值误填 200 区块）
                accessor.mftf$setClientTrackingRange(MftfEntityHelper.TRACKING_RANGE_AGGRO);
                accessor.mftf$setTrackingRangeSupplier(type -> MftfEntityHelper.TRACKING_RANGE_AGGRO);
                if (MftfBugFixConfig.isFixAggressiveHitboxEnabled()) {
                    accessor.mftf$setDimensions(MftfEntityHelper.AGGRO_STANDING);
                }
            }
            case "manfromthefog", "manfromthefogback" -> {
                // 收敛观察态雾中人追踪半径至 10 区块（原值误填 64 区块）
                accessor.mftf$setClientTrackingRange(MftfEntityHelper.TRACKING_RANGE_STALKER);
                accessor.mftf$setTrackingRangeSupplier(type -> MftfEntityHelper.TRACKING_RANGE_STALKER);
            }
            case "mftfhang" -> {
                // 修正倒吊雾中人追踪半径至 8 区块，并将分类由 AMBIENT 修正为 MONSTER
                accessor.mftf$setClientTrackingRange(MftfEntityHelper.TRACKING_RANGE_HANG);
                accessor.mftf$setTrackingRangeSupplier(type -> MftfEntityHelper.TRACKING_RANGE_HANG);
                accessor.mftf$setCategory(MobCategory.MONSTER);
                if (MftfBugFixConfig.isFixAggressiveHitboxEnabled()) {
                    accessor.mftf$setDimensions(MftfEntityHelper.HANG_STANDING);
                }
            }
            default -> {
            }
        }
    }
}
