package com.hp.themanfromthefogbugfix.mixin.core;

import com.hp.themanfromthefogbugfix.config.MftfBugFixConfig;
import java.util.List;
import javax.annotation.Nullable;
import net.mcreator.man.enchantment.FogProtectionEnchantment;
import net.mcreator.man.item.TearofthemanItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 修复雾之保护附魔未忽略无视无敌伤害，并为雾中人之泪补充可本地化仪式提示文本。
 */
public final class EnchantmentAndItemFixesMixin {
    private EnchantmentAndItemFixesMixin() {
    }

    @Mixin(FogProtectionEnchantment.class)
    public abstract static class FogProtectionEnchantmentMixin {
        @Inject(method = "getDamageProtection", at = @At("HEAD"), cancellable = true)
        private void mftfbugfix$ignoreBypassesInvulnerability(int level, DamageSource source, CallbackInfoReturnable<Integer> cir) {
            if (MftfBugFixConfig.isCombatEnabled()
                    && source != null
                    && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                cir.setReturnValue(0);
            }
        }
    }

    @Mixin(TearofthemanItem.class)
    public abstract static class TearofthemanItemMixin extends Item {
        protected TearofthemanItemMixin(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents, TooltipFlag isAdvanced) {
            super.appendHoverText(stack, level, tooltipComponents, isAdvanced);
            if (MftfBugFixConfig.isShowTearUsageTooltipEnabled()) {
                tooltipComponents.add(
                        Component.translatable("tooltip.man.tearoftheman.ritual")
                                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
                );
            }
        }
    }
}
