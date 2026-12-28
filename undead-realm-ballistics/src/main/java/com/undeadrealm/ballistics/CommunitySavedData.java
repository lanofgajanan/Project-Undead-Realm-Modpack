package com.undeadrealm.ballistics;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Persists server-wide community progression in Overworld SavedData:
 * - Server Chapters (1: Outbreak, 2: Escalation, 3: Total War)
 * - Rotating Weekly Shared Community Goals & contributions
 * - 24h Supply Radio community discount window & offline reward queue
 * - Calamity First-Kill Hall of Fame & Blood Moon survival leaderboard
 * - Orbital Bio-Satellite community mega-project & last hourly sweep snapshot
 * - Black Market Orbital Relay mega-project & per-player /resupply cooldowns
 * - Co-op Outpost Communication Towers (with fuel timers & warning flags)
 * - Survivor Service Records, daily contracts, last death coords & mute prefs
 */
public final class CommunitySavedData extends SavedData {
    private static final String DATA_NAME = "undead_realm_community";

    private int chapter = 0; // 0 = uninitialized -> reads STARTING_CHAPTER from config
    private int goalIndex = 0;
    private int goalProgress = 0;
    private int goalsCompleted = 0;
    private long radioDiscountUntilMs = 0L;

    private final Map<String, Integer> goalContributions = new LinkedHashMap<>();
    private final Map<String, String> contributorUuids = new LinkedHashMap<>();
    private final Map<String, Integer> pendingGoalRewards = new LinkedHashMap<>();
    private final Map<String, String> firstCalamityKills = new LinkedHashMap<>();
    private final Map<String, Integer> bloodMoonsSurvived = new LinkedHashMap<>();
    private final Map<String, Integer> totalGoalContributions = new LinkedHashMap<>();

    // Orbital Bio-Satellite
    private boolean satelliteUnlocked = false;
    private int satHull = 0;
    private int satAvionics = 0;
    private int satFuel = 0;
    private int satBioSamples = 0;
    private int satCashStacks = 0;
    private final Map<String, Integer> satContributors = new LinkedHashMap<>();
    private int lastSweepInfected = -1;
    private int lastSweepMounds = -1;
    private int lastSweepHiveminds = -1;

    // Black Market Orbital Relay
    private boolean relayUnlocked = false;
    private int relayHull = 0;
    private int relayElectronics = 0;
    private int relayFuel = 0;
    private int relayCashStacks = 0;
    private final Map<String, Integer> relayContributors = new LinkedHashMap<>();
    private final Map<String, Long> lastResupplyMs = new LinkedHashMap<>();

    // Communication Towers (key = lowercase name)
    private final Map<String, TowerData> towers = new LinkedHashMap<>();

    // Survivor Records (key = UUID string)
    private final Map<String, PlayerRecord> playerRecords = new LinkedHashMap<>();

    public static final class TowerData {
        public String name;
        public String ownerUuid;
        public String ownerName;
        public String dimension;
        public int x;
        public int y;
        public int z;
        public long fuelUntilMs;
        public boolean lowFuelWarned;
        public boolean outOfFuelWarned;

        public TowerData() {
        }

        public TowerData(String name, String ownerUuid, String ownerName, String dimension,
                         int x, int y, int z, long fuelUntilMs) {
            this.name = name;
            this.ownerUuid = ownerUuid;
            this.ownerName = ownerName;
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.fuelUntilMs = fuelUntilMs;
        }

        public boolean isOnline(long nowMs) {
            return fuelUntilMs > nowMs;
        }

        public long remainingMs(long nowMs) {
            return Math.max(0L, fuelUntilMs - nowMs);
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("name", name != null ? name : "");
            t.putString("ownerUuid", ownerUuid != null ? ownerUuid : "");
            t.putString("ownerName", ownerName != null ? ownerName : "");
            t.putString("dimension", dimension != null ? dimension : "minecraft:overworld");
            t.putInt("x", x);
            t.putInt("y", y);
            t.putInt("z", z);
            t.putLong("fuelUntilMs", fuelUntilMs);
            t.putBoolean("lowFuelWarned", lowFuelWarned);
            t.putBoolean("outOfFuelWarned", outOfFuelWarned);
            return t;
        }

        static TowerData load(CompoundTag t) {
            TowerData d = new TowerData(
                    t.getString("name"),
                    t.getString("ownerUuid"),
                    t.getString("ownerName"),
                    t.getString("dimension"),
                    t.getInt("x"),
                    t.getInt("y"),
                    t.getInt("z"),
                    t.getLong("fuelUntilMs")
            );
            d.lowFuelWarned = t.getBoolean("lowFuelWarned");
            d.outOfFuelWarned = t.getBoolean("outOfFuelWarned");
            return d;
        }
    }

    public static final class PlayerRecord {
        public String name = "";
        public int sporeKills = 0;
        public int calamityAssists = 0;
        public int pillagerKills = 0;
        public int meleeKills = 0;
        public int projectDonations = 0;
        public int contractsCompleted = 0;

        public boolean hasLastDeath = false;
        public long lastDeathMs = 0L;
        public String lastDeathDim = "minecraft:overworld";
        public int lastDeathX = 0;
        public int lastDeathY = 0;
        public int lastDeathZ = 0;

        public boolean towerMuted = false;

        public String contractDay = "";
        public String contractCompany = "";
        public int contractX = 0;
        public int contractY = 0;
        public int contractZ = 0;
        public int contractsDoneToday = 0;
        public String activeContractType = "";
        public int activeContractProgress = 0;
        public int activeContractTarget = 0;
        public boolean activeContractAwarded = false;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("name", name != null ? name : "");
            t.putInt("sporeKills", sporeKills);
            t.putInt("calamityAssists", calamityAssists);
            t.putInt("pillagerKills", pillagerKills);
            t.putInt("meleeKills", meleeKills);
            t.putInt("projectDonations", projectDonations);
            t.putInt("contractsCompleted", contractsCompleted);
            t.putBoolean("hasLastDeath", hasLastDeath);
            t.putLong("lastDeathMs", lastDeathMs);
            t.putString("lastDeathDim", lastDeathDim != null ? lastDeathDim : "minecraft:overworld");
            t.putInt("lastDeathX", lastDeathX);
            t.putInt("lastDeathY", lastDeathY);
            t.putInt("lastDeathZ", lastDeathZ);
            t.putBoolean("towerMuted", towerMuted);
            t.putString("contractDay", contractDay != null ? contractDay : "");
            t.putString("contractCompany", contractCompany != null ? contractCompany : "");
            t.putInt("contractX", contractX);
            t.putInt("contractY", contractY);
            t.putInt("contractZ", contractZ);
            t.putInt("contractsDoneToday", contractsDoneToday);
            t.putString("activeContractType", activeContractType != null ? activeContractType : "");
            t.putInt("activeContractProgress", activeContractProgress);
            t.putInt("activeContractTarget", activeContractTarget);
            t.putBoolean("activeContractAwarded", activeContractAwarded);
            return t;
        }

        static PlayerRecord load(CompoundTag t) {
            PlayerRecord r = new PlayerRecord();
            r.name = t.getString("name");
            r.sporeKills = t.getInt("sporeKills");
            r.calamityAssists = t.getInt("calamityAssists");
            r.pillagerKills = t.getInt("pillagerKills");
            r.meleeKills = t.getInt("meleeKills");
            r.projectDonations = t.getInt("projectDonations");
            r.contractsCompleted = t.getInt("contractsCompleted");
            r.hasLastDeath = t.getBoolean("hasLastDeath");
            r.lastDeathMs = t.getLong("lastDeathMs");
            r.lastDeathDim = t.getString("lastDeathDim");
            r.lastDeathX = t.getInt("lastDeathX");
            r.lastDeathY = t.getInt("lastDeathY");
            r.lastDeathZ = t.getInt("lastDeathZ");
            r.towerMuted = t.getBoolean("towerMuted");
            r.contractDay = t.getString("contractDay");
            r.contractCompany = t.getString("contractCompany");
            r.contractX = t.getInt("contractX");
            r.contractY = t.getInt("contractY");
            r.contractZ = t.getInt("contractZ");
            r.contractsDoneToday = t.getInt("contractsDoneToday");
            r.activeContractType = t.getString("activeContractType");
            r.activeContractProgress = t.getInt("activeContractProgress");
            r.activeContractTarget = t.getInt("activeContractTarget");
            r.activeContractAwarded = t.getBoolean("activeContractAwarded");
            return r;
        }
    }

    public static final Factory<CommunitySavedData> FACTORY = new Factory<>(
            CommunitySavedData::new,
            CommunitySavedData::load,
            null
    );

    public CommunitySavedData() {
    }

    public static CommunitySavedData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static CommunitySavedData getIfPresent(ServerLevel overworld) {
        return overworld.getDataStorage().get(FACTORY, DATA_NAME);
    }

    private static CommunitySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CommunitySavedData data = new CommunitySavedData();
        data.chapter = tag.getInt("chapter");
        data.goalIndex = Math.max(0, tag.getInt("goalIndex"));
        data.goalProgress = Math.max(0, tag.getInt("goalProgress"));
        data.goalsCompleted = Math.max(0, tag.getInt("goalsCompleted"));
        data.radioDiscountUntilMs = tag.getLong("radioDiscountUntilMs");
        readIntMap(tag.getCompound("goalContributions"), data.goalContributions);
        readStringMap(tag.getCompound("contributorUuids"), data.contributorUuids);
        readIntMap(tag.getCompound("pendingGoalRewards"), data.pendingGoalRewards);
        readStringMap(tag.getCompound("firstCalamityKills"), data.firstCalamityKills);
        readIntMap(tag.getCompound("bloodMoonsSurvived"), data.bloodMoonsSurvived);
        readIntMap(tag.getCompound("totalGoalContributions"), data.totalGoalContributions);

        // Bio-Satellite
        data.satelliteUnlocked = tag.getBoolean("satelliteUnlocked");
        data.satHull = Math.max(0, tag.getInt("satHull"));
        data.satAvionics = Math.max(0, tag.getInt("satAvionics"));
        data.satFuel = Math.max(0, tag.getInt("satFuel"));
        data.satBioSamples = Math.max(0, tag.getInt("satBioSamples"));
        data.satCashStacks = Math.max(0, tag.getInt("satCashStacks"));
        readIntMap(tag.getCompound("satContributors"), data.satContributors);
        data.lastSweepInfected = tag.contains("lastSweepInfected") ? tag.getInt("lastSweepInfected") : -1;
        data.lastSweepMounds = tag.contains("lastSweepMounds") ? tag.getInt("lastSweepMounds") : -1;
        data.lastSweepHiveminds = tag.contains("lastSweepHiveminds") ? tag.getInt("lastSweepHiveminds") : -1;

        // Orbital Relay
        data.relayUnlocked = tag.getBoolean("relayUnlocked");
        data.relayHull = Math.max(0, tag.getInt("relayHull"));
        data.relayElectronics = Math.max(0, tag.getInt("relayElectronics"));
        data.relayFuel = Math.max(0, tag.getInt("relayFuel"));
        data.relayCashStacks = Math.max(0, tag.getInt("relayCashStacks"));
        readIntMap(tag.getCompound("relayContributors"), data.relayContributors);
        readLongMap(tag.getCompound("lastResupplyMs"), data.lastResupplyMs);

        // Towers
        CompoundTag towersTag = tag.getCompound("towers");
        for (String key : towersTag.getAllKeys()) {
            TowerData td = TowerData.load(towersTag.getCompound(key));
            data.towers.put(key.toLowerCase(Locale.ROOT), td);
        }

        // Player records
        CompoundTag recTag = tag.getCompound("playerRecords");
        for (String uuid : recTag.getAllKeys()) {
            data.playerRecords.put(uuid, PlayerRecord.load(recTag.getCompound(uuid)));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("chapter", chapter);
        tag.putInt("goalIndex", goalIndex);
        tag.putInt("goalProgress", goalProgress);
        tag.putInt("goalsCompleted", goalsCompleted);
        tag.putLong("radioDiscountUntilMs", radioDiscountUntilMs);
        tag.put("goalContributions", writeIntMap(goalContributions));
        tag.put("contributorUuids", writeStringMap(contributorUuids));
        tag.put("pendingGoalRewards", writeIntMap(pendingGoalRewards));
        tag.put("firstCalamityKills", writeStringMap(firstCalamityKills));
        tag.put("bloodMoonsSurvived", writeIntMap(bloodMoonsSurvived));
        tag.put("totalGoalContributions", writeIntMap(totalGoalContributions));

        // Bio-Satellite
        tag.putBoolean("satelliteUnlocked", satelliteUnlocked);
        tag.putInt("satHull", satHull);
        tag.putInt("satAvionics", satAvionics);
        tag.putInt("satFuel", satFuel);
        tag.putInt("satBioSamples", satBioSamples);
        tag.putInt("satCashStacks", satCashStacks);
        tag.put("satContributors", writeIntMap(satContributors));
        tag.putInt("lastSweepInfected", lastSweepInfected);
        tag.putInt("lastSweepMounds", lastSweepMounds);
        tag.putInt("lastSweepHiveminds", lastSweepHiveminds);

        // Orbital Relay
        tag.putBoolean("relayUnlocked", relayUnlocked);
        tag.putInt("relayHull", relayHull);
        tag.putInt("relayElectronics", relayElectronics);
        tag.putInt("relayFuel", relayFuel);
        tag.putInt("relayCashStacks", relayCashStacks);
        tag.put("relayContributors", writeIntMap(relayContributors));
        tag.put("lastResupplyMs", writeLongMap(lastResupplyMs));

        // Towers
        CompoundTag towersTag = new CompoundTag();
        for (var e : towers.entrySet()) {
            towersTag.put(e.getKey(), e.getValue().save());
        }
        tag.put("towers", towersTag);

        // Player records
        CompoundTag recTag = new CompoundTag();
        for (var e : playerRecords.entrySet()) {
            recTag.put(e.getKey(), e.getValue().save());
        }
        tag.put("playerRecords", recTag);
        return tag;
    }

    // --- Full Progression Reset ---
    public void resetProgression() {
        this.chapter = 1;
        this.goalIndex = 0;
        this.goalProgress = 0;
        this.goalsCompleted = 0;
        this.radioDiscountUntilMs = 0L;
        this.goalContributions.clear();
        this.contributorUuids.clear();
        this.pendingGoalRewards.clear();
        this.totalGoalContributions.clear();
        this.firstCalamityKills.clear();
        this.bloodMoonsSurvived.clear();
        setDirty();
    }

    // --- Chapters ---
    public int getChapter() {
        if (chapter <= 0) {
            int start = 1;
            try {
                start = BallisticsConfig.STARTING_CHAPTER.get();
            } catch (IllegalStateException ignored) {
            }
            chapter = Math.max(1, Math.min(3, start));
            setDirty();
        }
        return chapter;
    }

    public void setChapter(int newChapter) {
        this.chapter = Math.max(1, Math.min(3, newChapter));
        setDirty();
    }

    // --- Community Goals ---
    public int getGoalIndex() {
        return goalIndex;
    }

    public int getGoalProgress() {
        return goalProgress;
    }

    public int getGoalsCompleted() {
        return goalsCompleted;
    }

    public void addGoalProgress(String playerName, String playerUuid, int amount) {
        if (amount <= 0) return;
        goalProgress += amount;
        if (playerName != null && !playerName.isBlank()) {
            goalContributions.merge(playerName, amount, Integer::sum);
            totalGoalContributions.merge(playerName, amount, Integer::sum);
            if (playerUuid != null && !playerUuid.isBlank()) {
                contributorUuids.put(playerName, playerUuid);
            }
        }
        setDirty();
    }

    public void advanceGoal() {
        goalIndex++;
        goalProgress = 0;
        goalsCompleted++;
        goalContributions.clear();
        contributorUuids.clear();
        setDirty();
    }

    public void skipGoalWithoutReward() {
        goalIndex++;
        goalProgress = 0;
        goalContributions.clear();
        contributorUuids.clear();
        setDirty();
    }

    public Map<String, Integer> getGoalContributions() {
        return Collections.unmodifiableMap(goalContributions);
    }

    public String getContributorUuid(String playerName) {
        return contributorUuids.get(playerName);
    }

    public Map<String, Integer> getTotalGoalContributions() {
        return Collections.unmodifiableMap(totalGoalContributions);
    }

    // --- Radio Discount ---
    public long getRadioDiscountUntilMs() {
        return radioDiscountUntilMs;
    }

    public void setRadioDiscountUntilMs(long untilMs) {
        this.radioDiscountUntilMs = untilMs;
        setDirty();
    }

    public boolean isRadioDiscountActive() {
        return System.currentTimeMillis() < radioDiscountUntilMs;
    }

    // --- Offline Goal Rewards ---
    public void queueGoalReward(String uuid, int count) {
        if (uuid == null || uuid.isBlank() || count <= 0) return;
        pendingGoalRewards.merge(uuid, count, Integer::sum);
        setDirty();
    }

    public int consumePendingGoalRewards(String uuid) {
        Integer count = pendingGoalRewards.remove(uuid);
        if (count != null && count > 0) {
            setDirty();
            return count;
        }
        return 0;
    }

    // --- Hall of Fame & Blood Moon Stats ---
    public boolean recordFirstCalamityKill(String entityId, String summary) {
        if (entityId == null || entityId.isBlank() || firstCalamityKills.containsKey(entityId)) {
            return false;
        }
        firstCalamityKills.put(entityId, summary);
        setDirty();
        return true;
    }

    public Map<String, String> getFirstCalamityKills() {
        return Collections.unmodifiableMap(firstCalamityKills);
    }

    public void recordBloodMoonSurvived(String playerName) {
        if (playerName == null || playerName.isBlank()) return;
        bloodMoonsSurvived.merge(playerName, 1, Integer::sum);
        setDirty();
    }

    public Map<String, Integer> getBloodMoonsSurvived() {
        return Collections.unmodifiableMap(bloodMoonsSurvived);
    }

    // --- Orbital Bio-Satellite ---
    public boolean isSatelliteUnlocked() {
        return satelliteUnlocked;
    }

    public void unlockSatellite() {
        this.satelliteUnlocked = true;
        this.satHull = BallisticsConfig.SAT_HULL_TARGET.get();
        this.satAvionics = BallisticsConfig.SAT_AVIONICS_TARGET.get();
        this.satFuel = BallisticsConfig.SAT_FUEL_TARGET.get();
        this.satBioSamples = BallisticsConfig.SAT_BIO_SAMPLE_TARGET.get();
        this.satCashStacks = BallisticsConfig.SAT_CASH_STACKS_TARGET.get();
        setDirty();
    }

    public void resetSatellite() {
        this.satelliteUnlocked = false;
        this.satHull = 0;
        this.satAvionics = 0;
        this.satFuel = 0;
        this.satBioSamples = 0;
        this.satCashStacks = 0;
        this.satContributors.clear();
        this.lastSweepInfected = -1;
        this.lastSweepMounds = -1;
        this.lastSweepHiveminds = -1;
        setDirty();
    }

    public int getSatHull() { return satHull; }
    public int getSatAvionics() { return satAvionics; }
    public int getSatFuel() { return satFuel; }
    public int getSatBioSamples() { return satBioSamples; }
    public int getSatCashStacks() { return satCashStacks; }

    public void addSatProgress(String pool, int amount, String playerName) {
        if (amount <= 0) return;
        switch (pool) {
            case "hull" -> satHull += amount;
            case "avionics" -> satAvionics += amount;
            case "fuel" -> satFuel += amount;
            case "bio" -> satBioSamples += amount;
            case "cash" -> satCashStacks += amount;
        }
        if (playerName != null && !playerName.isBlank()) {
            satContributors.merge(playerName, amount, Integer::sum);
        }
        setDirty();
    }

    public Map<String, Integer> getSatContributors() {
        return Collections.unmodifiableMap(satContributors);
    }

    public int getLastSweepInfected() { return lastSweepInfected; }
    public int getLastSweepMounds() { return lastSweepMounds; }
    public int getLastSweepHiveminds() { return lastSweepHiveminds; }

    public void setLastSweepSnapshot(int infected, int mounds, int hiveminds) {
        this.lastSweepInfected = infected;
        this.lastSweepMounds = mounds;
        this.lastSweepHiveminds = hiveminds;
        setDirty();
    }

    // --- Black Market Orbital Relay ---
    public boolean isRelayUnlocked() {
        return relayUnlocked;
    }

    public void unlockRelay() {
        this.relayUnlocked = true;
        this.relayHull = BallisticsConfig.RELAY_HULL_TARGET.get();
        this.relayElectronics = BallisticsConfig.RELAY_ELECTRONICS_TARGET.get();
        this.relayFuel = BallisticsConfig.RELAY_FUEL_TARGET.get();
        this.relayCashStacks = BallisticsConfig.RELAY_CASH_STACKS_TARGET.get();
        setDirty();
    }

    public void resetRelay() {
        this.relayUnlocked = false;
        this.relayHull = 0;
        this.relayElectronics = 0;
        this.relayFuel = 0;
        this.relayCashStacks = 0;
        this.relayContributors.clear();
        this.lastResupplyMs.clear();
        setDirty();
    }

    public int getRelayHull() { return relayHull; }
    public int getRelayElectronics() { return relayElectronics; }
    public int getRelayFuel() { return relayFuel; }
    public int getRelayCashStacks() { return relayCashStacks; }

    public void addRelayProgress(String pool, int amount, String playerName) {
        if (amount <= 0) return;
        switch (pool) {
            case "hull" -> relayHull += amount;
            case "electronics" -> relayElectronics += amount;
            case "fuel" -> relayFuel += amount;
            case "cash" -> relayCashStacks += amount;
        }
        if (playerName != null && !playerName.isBlank()) {
            relayContributors.merge(playerName, amount, Integer::sum);
        }
        setDirty();
    }

    public Map<String, Integer> getRelayContributors() {
        return Collections.unmodifiableMap(relayContributors);
    }

    public long getLastResupplyMs(String uuid) {
        return lastResupplyMs.getOrDefault(uuid, 0L);
    }

    public void setLastResupplyMs(String uuid, long ts) {
        lastResupplyMs.put(uuid, ts);
        setDirty();
    }

    // --- Communication Towers ---
    public Collection<TowerData> getTowers() {
        return Collections.unmodifiableCollection(towers.values());
    }

    public TowerData getTowerByName(String name) {
        if (name == null) return null;
        return towers.get(name.trim().toLowerCase(Locale.ROOT));
    }

    public void addTower(TowerData tower) {
        towers.put(tower.name.trim().toLowerCase(Locale.ROOT), tower);
        setDirty();
    }

    public TowerData removeTower(String name) {
        if (name == null) return null;
        TowerData removed = towers.remove(name.trim().toLowerCase(Locale.ROOT));
        if (removed != null) setDirty();
        return removed;
    }

    public int countTowersByOwner(String ownerUuid) {
        int c = 0;
        for (TowerData t : towers.values()) {
            if (ownerUuid != null && ownerUuid.equals(t.ownerUuid)) c++;
        }
        return c;
    }

    public int countOnlineTowers(long nowMs) {
        int c = 0;
        for (TowerData t : towers.values()) {
            if (t.isOnline(nowMs)) c++;
        }
        return c;
    }

    public void markTowerDirty() {
        setDirty();
    }

    // --- Player Records ---
    public PlayerRecord getRecord(String uuid) {
        return playerRecords.get(uuid);
    }

    public PlayerRecord getOrCreateRecord(String uuid, String name) {
        PlayerRecord rec = playerRecords.get(uuid);
        if (rec == null) {
            rec = new PlayerRecord();
            rec.name = name != null ? name : "";
            playerRecords.put(uuid, rec);
            setDirty();
        } else if (name != null && !name.isBlank() && !name.equals(rec.name)) {
            rec.name = name;
            setDirty();
        }
        return rec;
    }

    public void markRecordsDirty() {
        setDirty();
    }

    // --- NBT Helpers ---
    private static CompoundTag writeIntMap(Map<String, Integer> map) {
        CompoundTag out = new CompoundTag();
        for (var e : map.entrySet()) {
            out.putInt(e.getKey(), e.getValue());
        }
        return out;
    }

    private static void readIntMap(CompoundTag tag, Map<String, Integer> out) {
        out.clear();
        for (String key : tag.getAllKeys()) {
            out.put(key, tag.getInt(key));
        }
    }

    private static CompoundTag writeLongMap(Map<String, Long> map) {
        CompoundTag out = new CompoundTag();
        for (var e : map.entrySet()) {
            out.putLong(e.getKey(), e.getValue());
        }
        return out;
    }

    private static void readLongMap(CompoundTag tag, Map<String, Long> out) {
        out.clear();
        for (String key : tag.getAllKeys()) {
            out.put(key, tag.getLong(key));
        }
    }

    private static CompoundTag writeStringMap(Map<String, String> map) {
        CompoundTag out = new CompoundTag();
        for (var e : map.entrySet()) {
            out.putString(e.getKey(), e.getValue());
        }
        return out;
    }

    private static void readStringMap(CompoundTag tag, Map<String, String> out) {
        out.clear();
        for (String key : tag.getAllKeys()) {
            out.put(key, tag.getString(key));
        }
    }
}
