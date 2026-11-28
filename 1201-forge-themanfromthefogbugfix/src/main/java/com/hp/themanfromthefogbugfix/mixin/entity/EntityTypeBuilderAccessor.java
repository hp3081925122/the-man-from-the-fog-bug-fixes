package com.hp.themanfromthefogbugfix.mixin.entity;

import java.util.function.ToIntFunction;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 访问器：在实体注册期安全覆写 EntityType.Builder 的分类、追踪半径（双路径兼容 Forge 1.20.1）与基础碰撞箱尺寸。
 */
@Mixin(EntityType.Builder.class)
public interface EntityTypeBuilderAccessor {

    @Mutable
    @Accessor("category")
    void mftf$setCategory(MobCategory category);

    @Accessor("clientTrackingRange")
    void mftf$setClientTrackingRange(int range);

    @Accessor(value = "trackingRangeSupplier", remap = false)
    void mftf$setTrackingRangeSupplier(ToIntFunction<EntityType<?>> supplier);

    @Accessor("dimensions")
    void mftf$setDimensions(EntityDimensions dimensions);
}
