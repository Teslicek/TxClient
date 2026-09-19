package com.teslicek.txmods.weapon;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.ConditionalEffect;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.effects.EnchantmentValueEffect;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.jspecify.annotations.Nullable;

public record WeaponMeleeDamageComputation(float base, float total) {

    public static WeaponMeleeDamageComputation compute(
        ItemStack stack,
        Item.TooltipContext context,
        @Nullable Player player
    ) {
        AttributeSupplier supplier = DefaultAttributes.getSupplier(EntityTypes.PLAYER);
        AttributeInstance attackDamage = supplier.createInstance(instance -> {
        }, Attributes.ATTACK_DAMAGE);

        if (attackDamage == null) {
            throw new IllegalStateException("Missing default player ATTACK_DAMAGE attribute.");
        }

        if (player != null) {
            attackDamage.setBaseValue(player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
        }

        stack.forEachModifier(EquipmentSlotGroup.MAINHAND, (attribute, modifier, display) -> {
            if (attribute.value() != Attributes.ATTACK_DAMAGE.value())
                return;

            if (display.type() == ItemAttributeModifiers.Display.Type.HIDDEN)
                return;

            attackDamage.addTransientModifier(modifier);
        });

        MutableFloat aggregate = new MutableFloat((float) attackDamage.getValue());
        RandomSource random = player != null ? player.getRandom() : RandomSource.create();

        applyUnconditionalEnchantmentDamage(stack, context, random, aggregate);

        return new WeaponMeleeDamageComputation((float) attackDamage.getValue(), aggregate.floatValue());
    }

    public static Item.TooltipContext resolveTooltipContext(@Nullable Player player) {
        if (player != null && player.level() != null)
            return Item.TooltipContext.of(player.level());

        Minecraft mc = Minecraft.getInstance();

        if (mc.level != null)
            return Item.TooltipContext.of(mc.level);

        return Item.TooltipContext.EMPTY;
    }

    private static void applyUnconditionalEnchantmentDamage(
        ItemStack stack,
        Item.TooltipContext context,
        RandomSource random,
        MutableFloat total
    ) {
        ItemEnchantments enchantments = stack.getEnchantments();

        if (enchantments.isEmpty())
            return;

        Set<Holder<Enchantment>> ordered = new HashSet<>();
        HolderLookup.Provider registries = context.registries();

        if (registries != null) {
            Optional<HolderSet.Named<Enchantment>> order = registries.lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.TOOLTIP_ORDER);

            if (order.isPresent()) {
                for (Holder<Enchantment> enchantment : order.get()) {
                    int level = enchantments.getLevel(enchantment);

                    if (level <= 0)
                        continue;

                    ordered.add(enchantment);
                    applyUnconditionalDamageForEnchantment(enchantment, level, random, total);
                }
            }
        }

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            Holder<Enchantment> enchantment = entry.getKey();

            if (ordered.contains(enchantment))
                continue;

            applyUnconditionalDamageForEnchantment(enchantment, entry.getIntValue(), random, total);
        }
    }

    private static void applyUnconditionalDamageForEnchantment(
        Holder<Enchantment> enchantment,
        int level,
        RandomSource random,
        MutableFloat total
    ) {
        for (ConditionalEffect<EnchantmentValueEffect> effect : enchantment.value().getEffects(EnchantmentEffectComponents.DAMAGE)) {
            if (!effect.requirements().isEmpty())
                continue;

            total.setValue(effect.effect().process(level, random, total.floatValue()));
        }
    }

    public static boolean isWeaponMeleeStack(ItemStack stack) {
        if (stack.isEmpty())
            return false;

        return stack.is(ItemTags.WEAPON_ENCHANTABLE)
            || stack.is(ItemTags.TRIDENT_ENCHANTABLE)
            || stack.is(ItemTags.MINING_ENCHANTABLE);
    }
}
