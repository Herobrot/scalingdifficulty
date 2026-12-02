package com.herobrot.scalingdifficulty.data;

import com.herobrot.scalingdifficulty.ScalingDifficulty;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

public class DimensionDifficultyLoader extends SimpleJsonResourceReloadListener<DimensionSettings> {
    private static final Map<String, DimensionSettings> DIMENSIONS = new HashMap<>();
    private static final DimensionSettings FALLBACK_SETTINGS = new DimensionSettings();

    public DimensionDifficultyLoader() {
        super(DimensionSettings.CODEC, FileToIdConverter.json("difficulty"));
    }

    @Override
    protected void apply(Map<ResourceLocation, DimensionSettings> parsedMap, @NotNull ResourceManager resourceManager, @NotNull ProfilerFiller profiler) {
        DIMENSIONS.clear();
        parsedMap.forEach((location, settings) -> {
            DIMENSIONS.put(settings.getDimension(), settings);
            ScalingDifficulty.LOGGER.info("[Scaling Difficulty]: Loaded custom difficulty rules for dimension: {}", settings.getDimension());
        });
    }

    public static DimensionSettings getSettings(String dimensionId) {
        return DIMENSIONS.getOrDefault(dimensionId, FALLBACK_SETTINGS);
    }
}
