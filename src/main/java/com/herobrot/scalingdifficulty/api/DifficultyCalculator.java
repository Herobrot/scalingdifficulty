package com.herobrot.scalingdifficulty.api;

import com.herobrot.scalingdifficulty.ScalingDifficulty;
import com.herobrot.scalingdifficulty.compat.HerosLevelsCompat;
import com.herobrot.scalingdifficulty.compat.LevelplateCompat;
import com.herobrot.scalingdifficulty.config.ScalingDifficultyConfig;
import com.herobrot.scalingdifficulty.data.DimensionDifficultyLoader;
import com.herobrot.scalingdifficulty.data.DimensionSettings;
import com.herobrot.scalingdifficulty.data.ModAttachments;
import com.herobrot.scalingdifficulty.util.EntityTags;
import com.herobrot.scalingdifficulty.zone.DifficultyZone;
import com.herobrot.scalingdifficulty.zone.DifficultyZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;

public class DifficultyCalculator {

    public static final long TICKS_PER_MINUTE = 1200L;

    public static float calculateRawMultiplier(ServerLevel level, BlockPos pos, boolean isBoss) {
        ScalingDifficultyConfig config = ScalingDifficulty.CONFIG;
        String dimensionKey = level.dimension().identifier().toString();
        DimensionSettings settings = DimensionDifficultyLoader.getSettings(dimensionKey);
        double factor = settings.getStartingFactor();
        BlockPos spawnPos = level.getRespawnData().pos();
        int spawnX = settings.getDistanceCoordinatesX() != null ? settings.getDistanceCoordinatesX() : spawnPos.getX();
        int spawnZ = settings.getDistanceCoordinatesZ() != null ? settings.getDistanceCoordinatesZ() : spawnPos.getZ();
        float worldSpawnDistance = Mth.sqrt((float) pos.distToCenterSqr(spawnX, pos.getY(), spawnZ));
        long worldTime = level.getDayTime();
        int spawnHeight = pos.getY();
        if (settings.getIncreasingDistance() != 0) {
            float distance = worldSpawnDistance - settings.getStartingDistance();
            if (distance > 0) {
                if (!isBoss && config.excludeDistanceInOtherDimension && level.dimension() != Level.OVERWORLD)
                    distance = 0;
                factor += ((double) (int) distance / settings.getIncreasingDistance()) * (isBoss ? settings.getBossDistanceFactor() : settings.getDistanceFactor());
            }
        }
        if (settings.getIncreasingTime() != 0) {
            long time = worldTime - (settings.getStartingTime() * TICKS_PER_MINUTE);
            if (time > 0) {
                if (!isBoss && config.excludeTimeInOtherDimension && level.dimension() != Level.OVERWORLD) time = 0;
                factor += ((int) (time / (settings.getIncreasingTime() * TICKS_PER_MINUTE))) * (isBoss ? settings.getBossTimeFactor() : settings.getTimeFactor());
            }
        }
        if (!isBoss && settings.getHeightDistance() != 0) {
            int spawnHeightDivided = (spawnHeight - settings.getStartingHeight()) / settings.getHeightDistance();
            if (!settings.isPositiveHeightIncrement() && spawnHeightDivided > 0) spawnHeightDivided = 0;
            if (!settings.isNegativeHeightIncrement() && spawnHeightDivided < 0) spawnHeightDivided = 0;
            if (config.excludeHeightInOtherDimension && level.dimension() != Level.OVERWORLD) spawnHeightDivided = 0;
            factor += Math.abs(spawnHeightDivided) * settings.getHeightFactor();
        }
        if (!isBoss && HerosLevelsCompat.shouldApplyLevelFactor(settings)) factor += HerosLevelsCompat.getAveragePlayerLevel(level, pos.getX(), pos.getY(), pos.getZ(), settings.getPlayerRadius()) * settings.getLevelFactor();
        return (float) factor;
    }

    public static void applyScaling(Mob mob, ServerLevel level) {
        ScalingDifficultyConfig config = ScalingDifficulty.CONFIG;
        String entityName = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        if (config.excludedEntity.contains(entityName)) return;
        boolean isBoss = mob.getType().is(EntityTags.BOSSES);
        if (isBoss && !config.affectBosses) return;
        if (mob.isBaby() && !config.affectAnimalBabies) return;
        DimensionSettings settings = DimensionDifficultyLoader.getSettings(level.dimension().identifier().toString());
        DifficultyZone zone = DifficultyZoneSavedData.get(level.getServer())
                .findZone(level.dimension().identifier().toString(), mob.getX(), mob.getY(), mob.getZ());
        double mobHealthFactor;
        double mobDamageFactor;
        double mobProtectionFactor;
        double mobSpeedFactor = 1.0D;

        if (zone != null) {
            mobHealthFactor = zone.getFactor();
            mobDamageFactor = zone.getFactor();
            mobProtectionFactor = zone.getFactor();
        } else {
            float rawMultiplier = calculateRawMultiplier(level, mob.blockPosition(), isBoss);
            if (isBoss && settings.isDynamicBossModification()) {
                int playersNearby = 0;
                double radiusSqr = settings.getBossDistance() * settings.getBossDistance();
                for (ServerPlayer player : level.players())
                    if (!player.isSpectator() && player.distanceToSqr(mob) <= radiusSqr) playersNearby++;
                if (playersNearby > 1) rawMultiplier += (float) ((playersNearby - 1) * settings.getDynamicBossModificator());
            }
            mobHealthFactor = Math.min(rawMultiplier, isBoss ? settings.getBossMaxFactor() : settings.getMaxFactorHealth());
            mobDamageFactor = Math.min(rawMultiplier, settings.getMaxFactorDamage());
            mobProtectionFactor = Math.min(rawMultiplier, settings.getMaxFactorProtection());
            if (config.allowRandomValues && level.random.nextFloat() <= (config.randomChance / 100f)) {
                float rFactor = config.randomFactor / 100f;
                double randomModifier = 1.0 - rFactor + (level.random.nextDouble() * rFactor * 2f);
                mobHealthFactor *= randomModifier;
                mobDamageFactor *= randomModifier;
            }
        }
        mobHealthFactor = Math.round(mobHealthFactor * 100.0) / 100.0;
        mobDamageFactor = Math.round(mobDamageFactor * 100.0) / 100.0;
        mobProtectionFactor = Math.round(mobProtectionFactor * 100.0) / 100.0;

        mob.setData(ModAttachments.DIFFICULTY_MULTIPLIER, (float) mobHealthFactor);
        mob.setData(ModAttachments.IN_ZONE, zone != null);

        if (zone == null && settings.isAllowSpecialZombie() && !mob.isBaby() && mob instanceof Zombie) {
            double baseHealth = mob.getAttributeBaseValue(Attributes.MAX_HEALTH);
            if (baseHealth > 0) {
                if (level.random.nextFloat() < (settings.getSpeedZombieChance() / 100f)) {
                    mobHealthFactor -= (settings.getSpeedZombieMalusLifePoints() / baseHealth);
                    mobSpeedFactor *= settings.getSpeedZombieSpeedFactor();
                    mobSpeedFactor = Math.min(mobSpeedFactor, settings.getMaxFactorSpeed());
                    mob.setData(ModAttachments.SPEEDY_ZOMBIE, true);
                    AttributeHandler.applyModifier(mob, Attributes.SCALE, AttributeHandler.SCALE_MOD_ID, 0.85);
                } else if (level.random.nextFloat() < (settings.getBigZombieChance() / 100f)) {
                    mobSpeedFactor *= settings.getBigZombieSlownessFactor();
                    double healthBonusFactor = settings.getBigZombieBonusLifePoints() / baseHealth;
                    double baseDamage = mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
                    double damageBonusFactor = baseDamage > 0 ? (settings.getBigZombieBonusDamage() / baseDamage) : 0.0;
                    mobHealthFactor += healthBonusFactor;
                    mobDamageFactor += damageBonusFactor;
                    mob.setData(ModAttachments.BIG_ZOMBIE, true);
                    AttributeHandler.applyModifier(mob, Attributes.SCALE, AttributeHandler.SCALE_MOD_ID, settings.getBigZombieSize());
                }
            }
        }
        AttributeHandler.applyModifier(mob, Attributes.MAX_HEALTH, AttributeHandler.HEALTH_MOD_ID, mobHealthFactor);
        AttributeHandler.applyModifier(mob, Attributes.ATTACK_DAMAGE, AttributeHandler.DAMAGE_MOD_ID, mobDamageFactor);
        AttributeHandler.applyModifier(mob, Attributes.ARMOR, AttributeHandler.ARMOR_MOD_ID, mobProtectionFactor);
        AttributeHandler.applyModifier(mob, Attributes.MOVEMENT_SPEED, AttributeHandler.SPEED_MOD_ID, mobSpeedFactor);
    }

    @SuppressWarnings("resource")
    public static void dropMoreLoot(ServerLevel level, Mob mob, LootTable lootTable, LootParams lootParams) {
        if (!ScalingDifficulty.CONFIG.dropMoreLoot) return;
        float multiplier;
        if (mob.getData(ModAttachments.IN_ZONE)) {
            multiplier = mob.getData(ModAttachments.DIFFICULTY_MULTIPLIER);
            if (multiplier <= 1.0f) return;
        } else if (ScalingDifficulty.isLevelplateLoaded) {
            int mobLevel = LevelplateCompat.getMobLevel(mob);
            if (mobLevel <= 1) return;
            multiplier = mobLevel;
        } else {
            multiplier = mob.getData(ModAttachments.DIFFICULTY_MULTIPLIER);
            if (multiplier <= 1.0f) return;
        }
        float targetRolls = (multiplier - 1.0f) * ScalingDifficulty.CONFIG.lootRollsFactor;
        float effectiveRolls = Math.min(targetRolls, ScalingDifficulty.CONFIG.maxRollsPerDeath);
        int guaranteedRolls = (int) Math.floor(effectiveRolls);
        float fractionalRoll = effectiveRolls - guaranteedRolls;
        int totalExtraRolls = guaranteedRolls;
        if (fractionalRoll > 0 && mob.level().random.nextFloat() < fractionalRoll) totalExtraRolls++;
        for (int i = 0; i < totalExtraRolls; i++)
            lootTable.getRandomItems(lootParams, mob.getLootTableSeed(), stack -> {
                if (!stack.isEmpty()) mob.spawnAtLocation(level, stack);
            });
    }

    public static float calculateExtraRolls(Mob mob) {
        float multiplier;
        if (mob.getData(ModAttachments.IN_ZONE)) {
            multiplier = mob.getData(ModAttachments.DIFFICULTY_MULTIPLIER);
            if (multiplier <= 1.0f) return 0.0f;
        } else if (ScalingDifficulty.isLevelplateLoaded) {
            int mobLevel = LevelplateCompat.getMobLevel(mob);
            if (mobLevel <= 1) return 0.0f;
            multiplier = mobLevel;
        } else {
            multiplier = mob.getData(ModAttachments.DIFFICULTY_MULTIPLIER);
            if (multiplier <= 1.0f) return 0.0f;
        }
        float targetRolls = (multiplier - 1.0f) * ScalingDifficulty.CONFIG.lootRollsFactor;
        return Math.min(targetRolls, ScalingDifficulty.CONFIG.maxRollsPerDeath);
    }

    public static int scaleExperience(Mob mob, int originalXp) {
        if (!ScalingDifficulty.CONFIG.extraXp) return originalXp;
        float multiplier = mob.getData(ModAttachments.DIFFICULTY_MULTIPLIER);
        if (multiplier > 1.0f) {
            if (mob.getData(ModAttachments.IN_ZONE)) return (int) (originalXp * multiplier);
            float cappedMultiplier = Math.min(multiplier, ScalingDifficulty.CONFIG.maxXPFactor);
            return (int) (originalXp * cappedMultiplier);
        }
        return originalXp;
    }

    public static float scaleDamage(Mob mob, float originalDamage, DamageSource source) {
        Entity directEntity = source.getDirectEntity();
        boolean isIndirectOrSpecial = directEntity != mob || source.is(DamageTypeTags.IS_PROJECTILE) ||
                source.is(DamageTypeTags.IS_EXPLOSION) || mob instanceof EnderDragon ||
                mob instanceof Guardian;

        if (!isIndirectOrSpecial) return originalDamage;
        float damageFactor = mob.getData(ModAttachments.DIFFICULTY_MULTIPLIER);
        if (!mob.getData(ModAttachments.IN_ZONE) && mob instanceof Creeper)
            damageFactor *= (float) ScalingDifficulty.CONFIG.creeperExplosionFactor;
        if (damageFactor > 1.0f) return originalDamage * damageFactor;

        return originalDamage;
    }
}