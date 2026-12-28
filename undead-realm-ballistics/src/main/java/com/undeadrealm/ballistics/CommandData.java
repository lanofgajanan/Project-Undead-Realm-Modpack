package com.undeadrealm.ballistics;

import com.google.gson.Gson;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** One server-thread authority across dimensions. UUIDs never confer membership by proximity. */
final class CommandData extends SavedData {
    private static final Gson JSON=new Gson();
    private static final Factory<CommandData> FACTORY=new Factory<>(CommandData::new,CommandData::load,null);
    static CommandData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY,"urb_command");
    }

    enum Rank { RECRUIT, MEMBER, OFFICER, COMMANDER }
    static final class Asset {
        UUID owner, vehicle;
        String callsign="";
        String label(){return callsign==null||callsign.isBlank()?name:callsign+" · "+name;}
        String name="", squad="", role="", task="", equipment="", dimension="", medical="Ready";
        int x,y,z, seats, fuel, ammo;
        long seen;
        float health;
        boolean hull;
        void update(Entity e) {
            dimension=e.level().dimension().location().toString();
            x=e.getBlockX(); y=e.getBlockY(); z=e.getBlockZ();
            name=e.getName().getString(); seen=System.currentTimeMillis();
        }
    }

    static final class Company {
        UUID id=UUID.randomUUID();
        String name;
        Map<UUID,Rank> members=new LinkedHashMap<>();
        Set<UUID> invites=new HashSet<>();
        Map<UUID,Asset> assets=new LinkedHashMap<>();
        Treasury bank=new Treasury();
        boolean supply;
        String outcome="Standing by";
        int homeX,homeZ;
        boolean hasHome;
        boolean permits(UUID who, Rank minimum) {
            Rank rank=members.get(who);
            return rank!=null && rank.ordinal()>=minimum.ordinal();
        }
        boolean manages(UUID who) { return permits(who,Rank.COMMANDER); }
        void removeAsset(UUID id) {
            assets.remove(id);
            for (Asset a:assets.values()) if (id.equals(a.vehicle)) { a.vehicle=null; a.role=""; }
        }
        void removeMember(UUID who) {
            if (manages(who) && Collections.frequency(members.values(),Rank.COMMANDER)==1)
                throw new IllegalArgumentException("Hand over command first.");
            members.remove(who);
            for (UUID id:List.copyOf(assets.keySet())) if (who.equals(assets.get(id).owner)) removeAsset(id);
        }
    }
    static final class State {
        Map<UUID,Company> companies=new LinkedHashMap<>();
        Map<UUID,String> names=new HashMap<>();
        Map<UUID,Mission> missions=new LinkedHashMap<>();
        Map<UUID,Long> cooldowns=new HashMap<>();
        long failures;
    }
    State state=new State();
    Company member(UUID id) {
        if (id!=null) for (Company c:state.companies.values()) if (c.members.containsKey(id)) return c;
        return null;
    }
    Company asset(UUID id) {
        for (Company c:state.companies.values()) if (c.assets.containsKey(id)) return c;
        return null;
    }
    Company create(UUID founder,String name) {
        if (member(founder)!=null || !name.matches("[A-Za-z0-9_-]{2,24}")) throw new IllegalArgumentException("Choose a unique 2–24 character name.");
        for (Company c:state.companies.values()) if (c.name.equalsIgnoreCase(name)) throw new IllegalArgumentException("Name taken.");
        Company c=new Company();
        c.members.put(founder,Rank.COMMANDER);
        c.name=name;
        state.companies.put(c.id,c);
        setDirty();
        return c;
    }
    boolean busy(Company c) { return state.missions.values().stream().anyMatch(m->c.id.equals(m.company)); }
    private static CommandData load(CompoundTag tag,HolderLookup.Provider provider) {
        if (tag.getInt("schema")!=1) throw new IllegalStateException("Unsupported command data");
        var data=new CommandData();
        data.state=Objects.requireNonNull(JSON.fromJson(tag.contains("payload") ? new String(tag.getByteArray("payload"),java.nio.charset.StandardCharsets.UTF_8) : tag.getString("state"),State.class));
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider) {
        tag.putInt("schema",1);
        tag.putByteArray("payload",JSON.toJson(state).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return tag;
    }
}
