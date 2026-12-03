package com.herobrot.scalingdifficulty.mixin;

import com.herobrot.scalingdifficulty.api.DifficultyCalculator;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;ZLnet/minecraft/resources/ResourceKey;Ljava/util/function/Consumer;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V",
                    shift = At.Shift.AFTER
    ))
    private void heroslib$dropMoreLoot(ServerLevel level, DamageSource damageSource, boolean playerKill, ResourceKey<LootTable> lootTableKey, Consumer<ItemStack> dropConsumer, CallbackInfo ci, @Local LootTable lootTable, @Local LootParams lootParams) {
        if ((Object) this instanceof Mob mob) DifficultyCalculator.dropMoreLoot(level, mob, lootTable, lootParams);
    }
}