package com.undeadrealm.ballistics;

import java.util.*;

final class Mission {
    enum Stage { QUEUED, WAKE, APPROACH, BOARD, TRANSIT, UNLOAD, RETURN, SUSPENDED }
    UUID id=UUID.randomUUID(), company, payer, craft, pilot;
    Stage stage=Stage.QUEUED;
    int pickupX,pickupZ,x,z,price,homeX,homeZ;
    long deadline,created,progress;
    int beaconSlot=-1;
    boolean contractor, emergency, prepaid, paid, extended, cancelled;
    boolean issued, launched, pickup;
    long departTick;
    boolean warned;
    int lastX,lastZ,launchY,originX,originZ;
    String squad="";
    Set<UUID> team=new LinkedHashSet<>();
    long ropeTick;
    boolean landingOnly;
    String reason="Queued";
    Set<UUID> passengers=new LinkedHashSet<>();
}
