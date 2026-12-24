package com.undeadrealm.ballistics;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Persists Saturday Blood Moon siege progress cleanly in overworld SavedData.
 */
public final class BloodMoonSavedData extends SavedData {
    private static final String DATA_NAME = "undead_realm_bloodmoon";
    private static final String KEY_LAST_DAY = "lastRaidDay";
    private static final String KEY_RAID_NIGHT = "raidNight";

    private long lastRaidDay = -1L;
    private int raidNight = 0;

    public static final Factory<BloodMoonSavedData> FACTORY = new Factory<>(
            BloodMoonSavedData::new,
            BloodMoonSavedData::load,
            null
    );

    public BloodMoonSavedData() {
    }

    public static BloodMoonSavedData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private static BloodMoonSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        BloodMoonSavedData data = new BloodMoonSavedData();
        data.lastRaidDay = tag.contains(KEY_LAST_DAY) ? tag.getLong(KEY_LAST_DAY) : -1L;
        data.raidNight = tag.getInt(KEY_RAID_NIGHT);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong(KEY_LAST_DAY, lastRaidDay);
        tag.putInt(KEY_RAID_NIGHT, raidNight);
        return tag;
    }

    public long getLastRaidDay() {
        return lastRaidDay;
    }

    public void setLastRaidDay(long lastRaidDay) {
        this.lastRaidDay = lastRaidDay;
        setDirty();
    }

    public int getRaidNight() {
        return raidNight;
    }

    public void setRaidNight(int raidNight) {
        this.raidNight = raidNight;
        setDirty();
    }

    public void reset() {
        this.lastRaidDay = -1L;
        this.raidNight = 0;
        setDirty();
    }
}
