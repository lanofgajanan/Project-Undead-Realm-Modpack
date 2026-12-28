package com.undeadrealm.ballistics;

import java.util.Objects;

/**
 * Pure per-PMC movement progress and stall recovery tracker.
 *
 * <p>Callers should invoke {@link #sample(long, double, double, double, boolean, boolean)}
 * every 100-200 ticks only while a soldier is actively moving, and call {@link #clearProgress()}
 * when the soldier stops moving or completes an order.
 */
public final class RecoveryTrack {

    public static final long NO_TICK = Long.MIN_VALUE;

    public enum Step {
        WAIT,
        RETRY,
        DETOUR,
        SHORE,
        REGROUP,
        FOB,
        ALERT;

        public boolean isTeleport() {
            return this == REGROUP || this == FOB;
        }
    }

    public record Config(
            long minSampleTicks,
            double minProgressBlocks,
            long actionCooldownTicks,
            long regroupCooldownTicks,
            long fobCooldownTicks,
            long alertCooldownTicks,
            long combatGraceTicks
    ) {
        public static final Config DEFAULT = new Config(
                100L,   // min sample spacing (matches 100-200 tick sampling)
                3.0,    // net displacement from anchor to count as meaningful progress
                200L,   // minimum settle window between consecutive recovery steps
                600L,   // repeat cooldown for REGROUP teleports across separate stalls
                1200L,  // repeat cooldown for FOB teleports across separate stalls
                600L,   // throttle between repeated ALERT emissions
                300L    // recent-combat grace window blocking teleports
        );

        public Config {
            if (minSampleTicks < 1L) {
                throw new IllegalArgumentException("minSampleTicks must be >= 1");
            }
            if (!Double.isFinite(minProgressBlocks) || minProgressBlocks <= 0.0) {
                throw new IllegalArgumentException("minProgressBlocks must be finite and > 0");
            }
            if (actionCooldownTicks < 0L
                    || regroupCooldownTicks < 0L
                    || fobCooldownTicks < 0L
                    || alertCooldownTicks < 0L
                    || combatGraceTicks < 0L) {
                throw new IllegalArgumentException("cooldown and grace durations must be >= 0");
            }
        }
    }

    private final Config config;
    private final double minProgressSq;

    private boolean initialized;
    private double anchorX;
    private double anchorY;
    private double anchorZ;

    private int stage;
    private boolean shoreTried;
    private boolean fobUsed;
    private Step lastAction = Step.WAIT;

    private long lastSampleTick = NO_TICK;
    private long lastActionTick = NO_TICK;
    private long lastRegroupTick = NO_TICK;
    private long lastFobTick = NO_TICK;
    private long lastAlertTick = NO_TICK;
    private long lastCombatTick = NO_TICK;

    public RecoveryTrack() {
        this(Config.DEFAULT);
    }

    public RecoveryTrack(Config config) {
        this.config = Objects.requireNonNull(config, "config");
        this.minProgressSq = config.minProgressBlocks() * config.minProgressBlocks();
    }

    /**
     * Records a movement sample for an actively moving soldier and returns the recovery step.
     */
    public Step sample(long tick, double x, double y, double z, boolean water, boolean combat) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            return Step.WAIT;
        }

        if (initialized) {
            if (tick <= lastSampleTick) {
                return Step.WAIT;
            }
            if (tick - lastSampleTick < config.minSampleTicks()) {
                if (combat) {
                    recordCombat(tick);
                }
                return Step.WAIT;
            }
        }

        lastSampleTick = tick;
        if (combat) {
            recordCombat(tick);
        }

        if (!initialized) {
            setAnchor(x, y, z);
            initialized = true;
            return Step.WAIT;
        }

        if (distanceSqFromAnchor(x, y, z) >= minProgressSq) {
            setAnchor(x, y, z);
            resetStallState();
            return Step.WAIT;
        }

        if (withinWindow(tick, lastActionTick, config.actionCooldownTicks())) {
            return Step.WAIT;
        }

        Step candidate = candidateStep(water);
        if (candidate.isTeleport() && (combat || inCombatGrace(tick))) {
            return Step.WAIT;
        }
        if (isStepOnCooldown(candidate, tick)) {
            return Step.WAIT;
        }

        applyStep(candidate, tick);
        return candidate;
    }

    /**
     * Clears anchor and stall escalation when the soldier stops moving or changes goal,
     * while preserving recent-combat grace and repeat cooldown timestamps.
     */
    public void clearProgress() {
        initialized = false;
        resetStallState();
    }

    /**
     * Fully resets all tracker state, including combat grace and cooldown history.
     */
    public void reset() {
        clearProgress();
        lastSampleTick = NO_TICK;
        lastRegroupTick = NO_TICK;
        lastFobTick = NO_TICK;
        lastAlertTick = NO_TICK;
        lastCombatTick = NO_TICK;
    }

    public Config config() {
        return config;
    }

    public Step lastAction() {
        return lastAction;
    }

    public boolean fobUsed() {
        return fobUsed;
    }

    public long lastSampleTick() {
        return lastSampleTick;
    }

    public boolean inCombatGrace(long tick) {
        return withinWindow(tick, lastCombatTick, config.combatGraceTicks());
    }

    private Step candidateStep(boolean water) {
        return switch (stage) {
            case 0 -> Step.RETRY;
            case 1 -> Step.DETOUR;
            case 2 -> (water && !shoreTried) ? Step.SHORE : Step.REGROUP;
            case 3 -> fobUsed ? Step.ALERT : Step.FOB;
            default -> Step.ALERT;
        };
    }

    private boolean isStepOnCooldown(Step step, long tick) {
        return switch (step) {
            case REGROUP -> withinWindow(tick, lastRegroupTick, config.regroupCooldownTicks());
            case FOB -> withinWindow(tick, lastFobTick, config.fobCooldownTicks());
            case ALERT -> withinWindow(tick, lastAlertTick, config.alertCooldownTicks());
            default -> false;
        };
    }

    private void applyStep(Step step, long tick) {
        switch (step) {
            case RETRY -> stage = 1;
            case DETOUR -> stage = 2;
            case SHORE -> shoreTried = true;
            case REGROUP -> {
                stage = 3;
                lastRegroupTick = tick;
            }
            case FOB -> {
                stage = 4;
                fobUsed = true;
                lastFobTick = tick;
            }
            case ALERT -> lastAlertTick = tick;
            case WAIT -> {
                return;
            }
        }
        lastActionTick = tick;
        lastAction = step;
    }

    private void setAnchor(double x, double y, double z) {
        anchorX = x;
        anchorY = y;
        anchorZ = z;
    }

    private void resetStallState() {
        stage = 0;
        shoreTried = false;
        fobUsed = false;
        lastActionTick = NO_TICK;
        lastAction = Step.WAIT;
    }

    private void recordCombat(long tick) {
        if (lastCombatTick == NO_TICK || tick > lastCombatTick) {
            lastCombatTick = tick;
        }
    }

    private double distanceSqFromAnchor(double x, double y, double z) {
        double dx = x - anchorX;
        double dy = y - anchorY;
        double dz = z - anchorZ;
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean withinWindow(long now, long since, long window) {
        if (since == NO_TICK || window <= 0L) {
            return false;
        }
        long delta = now - since;
        return delta >= 0L && delta < window;
    }
}
