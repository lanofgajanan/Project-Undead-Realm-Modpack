package com.undeadrealm.ballistics;

import java.time.*;
import java.util.*;

/** Mutated only on the server thread. Holds and the associated operation are saved together. */
final class Treasury {
    record Hold(int price, boolean automatic) {}
    long balance, reserve, cap, spent;
    long day;
    final Map<UUID, Hold> pending = new LinkedHashMap<>();
    final List<UUID> closed = new ArrayList<>();
    final List<String> history = new ArrayList<>();

    long available() {
        return Math.max(0,balance-reserve-pending.values().stream().mapToLong(Hold::price).sum());
    }

    boolean hold(UUID id, int price, boolean automatic) {
        if (price<=0 || price>available() || pending.containsKey(id) || closed.contains(id)) return false;
        long today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toEpochDay();
        if (day!=today) { day=today; spent=0; }
        if (automatic && spent+price+pending.values().stream().filter(Hold::automatic).mapToLong(Hold::price).sum()>cap) return false;
        pending.put(id,new Hold(price,automatic));
        return true;
    }

    boolean finish(UUID id, boolean success) {
        var held=pending.remove(id);
        if (held==null) return false;
        if (success) {
            balance-=held.price();
            if (held.automatic()) spent+=held.price();
        }
        closed.add(id);
        if (closed.size()>128) closed.removeFirst();
        return true;
    }

    void log(UUID id, UUID actor, String purpose, long delta) {
        history.add(Instant.now()+" "+actor+" "+purpose+" "+delta+" RC "+id);
        if (history.size()>64) history.removeFirst();
    }
}
