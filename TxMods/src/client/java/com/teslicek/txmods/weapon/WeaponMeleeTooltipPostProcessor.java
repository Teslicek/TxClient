package com.teslicek.txmods.weapon;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

public final class WeaponMeleeTooltipPostProcessor {

    private static final String MAINHAND_HEADER_KEY = "item.modifiers.mainhand";

    private static final String HAND_HEADER_KEY = "item.modifiers.hand";

    private static final String ATTACK_DAMAGE_NAME_KEY = "attribute.name.attack_damage";

    private WeaponMeleeTooltipPostProcessor() {
    }

    public static List<Component> process(ItemStack stack, Player player, List<Component> lines) {
        if (!WeaponMeleeDamageComputation.isWeaponMeleeStack(stack))
            return lines;

        Item.TooltipContext context         = WeaponMeleeDamageComputation.resolveTooltipContext(player);
        WeaponMeleeDamageComputation values = WeaponMeleeDamageComputation.compute(stack, context, player);
        String totalFormatted               = ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(values.total());

        Zone zone                           = Zone.NONE;
        boolean changed                     = false;
        ArrayList<Component> out            = new ArrayList<>(lines);

        for (int i = 0; i < out.size(); i++) {
            Component line = out.get(i);
            Set<String> keys                 = translationKeysDeep(line);

            if (keys.contains(MAINHAND_HEADER_KEY) || keys.contains(HAND_HEADER_KEY))
                zone = Zone.MAINHAND;
            else if (keys.stream().anyMatch(k -> k.startsWith("item.modifiers.")))
                zone = Zone.NONE;

            if (zone != Zone.MAINHAND || !isMeleeAttackDamageAttributeLine(keys))
                continue;

            Component replaced = replaceAttackDamageAmount(line, totalFormatted);

            if (replaced == line)
                continue;

            out.set(i, replaced);
            changed                          = true;
        }

        return changed ? out : lines;
    }

    private static Component replaceAttackDamageAmount(Component line, String totalFormatted) {
        if (line.getContents() instanceof TranslatableContents contents
            && contents.getKey().startsWith("attribute.modifier.")
            && isAttackDamageModifierLine(contents)) {
            return rebuildTranslatable(contents, totalFormatted, line.getStyle(), line.getSiblings());
        }

        if (line.getSiblings().isEmpty())
            return line;

        MutableComponent rebuilt = Component.empty().withStyle(line.getStyle());

        if (line.getContents() instanceof TranslatableContents contents)
            rebuilt.append(rebuildTranslatableArgs(contents, totalFormatted));
        else
            rebuilt.append(line.copy());

        for (Component sibling : line.getSiblings())
            rebuilt.append(replaceAttackDamageAmount(sibling, totalFormatted));

        return rebuilt;
    }

    private static Component rebuildTranslatable(
        TranslatableContents contents,
        String totalFormatted,
        net.minecraft.network.chat.Style style,
        List<Component> siblings
    ) {
        MutableComponent rebuilt = Component.translatable(contents.getKey(), rebuildArgs(contents, totalFormatted))
            .withStyle(style);

        for (Component sibling : siblings)
            rebuilt.append(replaceAttackDamageAmount(sibling, totalFormatted));

        return rebuilt;
    }

    private static Component rebuildTranslatableArgs(TranslatableContents contents, String totalFormatted) {
        return Component.translatable(contents.getKey(), rebuildArgs(contents, totalFormatted));
    }

    private static Object[] rebuildArgs(TranslatableContents contents, String totalFormatted) {
        Object[] args    = contents.getArgs();
        Object[] rebuilt = new Object[args.length];

        for (int i = 0; i < args.length; i++) {
            if (i == 0 && contents.getKey().startsWith("attribute.modifier.") && isAttackDamageModifierLine(contents))
                rebuilt[i] = totalFormatted;
            else if (args[i] instanceof Component component)
                rebuilt[i] = replaceAttackDamageAmount(component, totalFormatted);
            else
                rebuilt[i] = args[i];
        }

        return rebuilt;
    }

    private enum Zone {

        NONE,
        MAINHAND
    }

    private static boolean isMeleeAttackDamageAttributeLine(Set<String> keys) {
        return keys.stream().anyMatch(k -> k.startsWith("attribute.") && k.contains("attack_damage"));
    }

    private static boolean isAttackDamageModifierLine(TranslatableContents contents) {
        for (Object arg : contents.getArgs()) {
            if (!(arg instanceof Component component))
                continue;

            if (translationKeysDeep(component).contains(ATTACK_DAMAGE_NAME_KEY))
                return true;
        }

        return false;
    }

    private static Set<String> translationKeysDeep(Component root) {
        Set<String> keys                    = new HashSet<>();
        IdentityHashMap<Component, Boolean> seen = new IdentityHashMap<>();

        collectTranslationKeys(root, seen, keys);

        return keys;
    }

    private static void collectTranslationKeys(Component component, IdentityHashMap<Component, Boolean> seen, Set<String> keys) {
        if (component == null)
            return;

        if (seen.put(component, Boolean.TRUE) != null)
            return;

        if (component.getContents() instanceof TranslatableContents contents) {
            keys.add(contents.getKey());

            for (Object raw : contents.getArgs()) {
                if (raw instanceof Component sub)
                    collectTranslationKeys(sub, seen, keys);
            }
        }

        for (Component sibling : component.getSiblings())
            collectTranslationKeys(sibling, seen, keys);
    }
}
