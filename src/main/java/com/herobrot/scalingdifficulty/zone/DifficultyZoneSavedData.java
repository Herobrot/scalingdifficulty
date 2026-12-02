package com.herobrot.scalingdifficulty.zone;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.*;

public class DifficultyZoneSavedData extends SavedData {

    private static final String DATA_NAME = "scalingdifficulty_zones";
    private static final int MAX_INDEXED_CHUNKS = 4096;

    private final List<DifficultyZone> zones = new ArrayList<>();
    private final Long2ObjectMap<List<DifficultyZone>> chunkIndex = new Long2ObjectOpenHashMap<>();
    private final Map<String, List<DifficultyZone>> oversizedZones = new HashMap<>();

    public static final Codec<DifficultyZoneSavedData> CODEC = CompoundTag.CODEC.xmap(
            DifficultyZoneSavedData::fromCompoundTag,
            DifficultyZoneSavedData::toCompoundTag
    );

    public static final SavedDataType<DifficultyZoneSavedData> TYPE = new SavedDataType<>(
            DATA_NAME,
            DifficultyZoneSavedData::new,
            CODEC,
            null
    );


    public DifficultyZoneSavedData() {}

    private DifficultyZoneSavedData(List<DifficultyZone> loadedZones) {
        this.zones.addAll(loadedZones);
        rebuildIndex();
    }

    private CompoundTag toCompoundTag() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (DifficultyZone zone : zones) list.add(zone.toNbt());
        tag.put("Zones", list);
        return tag;
    }

    private static DifficultyZoneSavedData fromCompoundTag(CompoundTag nbt) {
        List<DifficultyZone> loaded = new ArrayList<>();
        ListTag list = nbt.getListOrEmpty("Zones");
        for (int i = 0; i < list.size(); i++) loaded.add(DifficultyZone.fromNbt(list.getCompoundOrEmpty(i)));
        return new DifficultyZoneSavedData(loaded);
    }

    public List<DifficultyZone> getZones() { return zones; }

    public void addZone(DifficultyZone zone) {
        zones.add(zone);
        rebuildIndex();
        setDirty();
    }

    public void removeZone(UUID id) {
        boolean removed = zones.removeIf(zone -> zone.getId().equals(id));
        if (removed) {
            rebuildIndex();
            setDirty();
        }
    }

    public DifficultyZone findZone(String dimensionKey, double x, double y, double z) {
        List<DifficultyZone> bucket = chunkIndex.get(ChunkPos.asLong(Mth.floor(x) >> 4, Mth.floor(z) >> 4));
        if (bucket != null) for (DifficultyZone zone : bucket) if (zone.contains(dimensionKey, x, y, z)) return zone;
        List<DifficultyZone> oversized = oversizedZones.get(dimensionKey);
        if (oversized != null) for (DifficultyZone zone : oversized) if (zone.contains(dimensionKey, x, y, z)) return zone;
        return null;
    }

    private void rebuildIndex() {
        chunkIndex.clear();
        oversizedZones.clear();
        for (DifficultyZone zone : zones) indexZone(zone);
    }

    private void indexZone(DifficultyZone zone) {
        int minChunkX;
        int minChunkZ;
        int maxChunkX;
        int maxChunkZ;

        if (zone.getShape() == DifficultyZone.Shape.BOX) {
            minChunkX = zone.getBoxMin().getX() >> 4;
            minChunkZ = zone.getBoxMin().getZ() >> 4;
            maxChunkX = (zone.getBoxMax().getX() + 1) >> 4;
            maxChunkZ = (zone.getBoxMax().getZ() + 1) >> 4;
        } else {
            int chunkRadius = Mth.ceil(zone.getRadius() / 16.0);
            int centerChunkX = zone.getCenter().getX() >> 4;
            int centerChunkZ = zone.getCenter().getZ() >> 4;
            minChunkX = centerChunkX - chunkRadius;
            minChunkZ = centerChunkZ - chunkRadius;
            maxChunkX = centerChunkX + chunkRadius;
            maxChunkZ = centerChunkZ + chunkRadius;
        }

        long coverage = (long) (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1);
        if (coverage > MAX_INDEXED_CHUNKS) {
            oversizedZones.computeIfAbsent(zone.getDimension(), key -> new ArrayList<>()).add(zone);
            return;
        }

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++)
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++)
                chunkIndex.computeIfAbsent(ChunkPos.asLong(chunkX, chunkZ), key -> new ArrayList<>()).add(zone);
    }

    public static DifficultyZoneSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }
}