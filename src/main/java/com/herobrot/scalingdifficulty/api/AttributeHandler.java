package com.herobrot.scalingdifficulty.api;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.herobrot.scalingdifficulty.ScalingDifficulty;

public class AttributeHandler {
    public static final Identifier HEALTH_MOD_ID = Identifier.fromNamespaceAndPath(ScalingDifficulty.MOD_ID, "health_scaling");
    public static final Identifier DAMAGE_MOD_ID = Identifier.fromNamespaceAndPath(ScalingDifficulty.MOD_ID, "damage_scaling");
    public static final Identifier ARMOR_MOD_ID = Identifier.fromNamespaceAndPath(ScalingDifficulty.MOD_ID, "armor_scaling");
    public static final Identifier SPEED_MOD_ID = Identifier.fromNamespaceAndPath(ScalingDifficulty.MOD_ID, "speed_scaling");
    public static final Identifier SCALE_MOD_ID = Identifier.fromNamespaceAndPath(ScalingDifficulty.MOD_ID, "size_scaling");

    public static void applyModifier(Mob mob, Holder<Attribute> attribute, Identifier id, double factor) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            double amount = factor - 1.0D;
            if (Math.abs(amount) < 0.001D) return;
            instance.removeModifier(id);
            instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            if (attribute.equals(Attributes.MAX_HEALTH)) mob.setHealth(mob.getMaxHealth());
        }
    }
}