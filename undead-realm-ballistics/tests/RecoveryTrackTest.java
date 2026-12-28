import com.undeadrealm.ballistics.RecoveryTrack;
import com.undeadrealm.ballistics.RecoveryTrack.Config;
import com.undeadrealm.ballistics.RecoveryTrack.Step;

/**
 * Standalone assertion tests for {@link RecoveryTrack}.
 *
 * <p>Compile and run with:
 * <pre>
 * javac -d out src/main/java/com/undeadrealm/ballistics/RecoveryTrack.java tests/RecoveryTrackTest.java
 * java -cp out RecoveryTrackTest
 * </pre>
 */
public final class RecoveryTrackTest {

    public static void main(String[] args) {
        testMeaningfulProgressResetsEscalation();
        testOscillationWithinThresholdDoesNotReset();
        testLandEscalationAndFobOnceThenAlert();
        testWaterEscalationUsesShoreOnce();
        testDuplicatesOutOfOrderSubIntervalAndNonFinite();
        testActionAndRepeatCooldowns();
        testCombatAndRecentCombatBlockTeleports();
        testClearProgressResetAndConfigValidation();
        System.out.println("All RecoveryTrack tests passed.");
    }

    private static void testMeaningfulProgressResetsEscalation() {
        RecoveryTrack track = new RecoveryTrack();
        assertEquals(Step.WAIT, track.sample(0L, 0.0, 64.0, 0.0, false, false), "initial sample");
        assertEquals(Step.RETRY, track.sample(200L, 0.5, 64.0, 0.5, false, false), "first stall -> RETRY");
        assertEquals(Step.DETOUR, track.sample(400L, 1.0, 64.0, 1.0, false, false), "second stall -> DETOUR");

        // Move >= 3.0 blocks from pinned anchor (0, 64, 0)
        assertEquals(Step.WAIT, track.sample(600L, 3.5, 64.0, 0.0, false, false), "horizontal progress resets");
        assertEquals(Step.WAIT, track.lastAction(), "lastAction cleared on progress");
        assertFalse(track.fobUsed(), "fobUsed cleared on progress");

        // Next stall restarts from RETRY
        assertEquals(Step.RETRY, track.sample(800L, 3.5, 64.0, 0.0, false, false), "restarts at RETRY");

        // Vertical progress (climbing ladder/stairs >= 3.0 blocks) also resets
        assertEquals(Step.WAIT, track.sample(1000L, 3.5, 67.5, 0.0, false, false), "vertical progress resets");
        assertEquals(Step.RETRY, track.sample(1200L, 3.5, 67.5, 0.0, false, false), "restarts at RETRY after climb");
    }

    private static void testOscillationWithinThresholdDoesNotReset() {
        RecoveryTrack track = new RecoveryTrack();
        assertEquals(Step.WAIT, track.sample(0L, 0.0, 64.0, 0.0, false, false), "init");
        assertEquals(Step.RETRY, track.sample(200L, 2.0, 64.0, 0.0, false, false), "oscillate +2");
        assertEquals(Step.DETOUR, track.sample(400L, 0.0, 64.0, 0.0, false, false), "oscillate back");
        assertEquals(Step.REGROUP, track.sample(600L, -2.0, 64.0, 0.0, false, false), "oscillate -2");
        assertEquals(Step.FOB, track.sample(800L, 0.0, 64.0, 2.0, false, false), "oscillate +2z");
        assertEquals(Step.ALERT, track.sample(1000L, 0.0, 64.0, -2.0, false, false), "oscillate -2z -> ALERT");
    }

    private static void testLandEscalationAndFobOnceThenAlert() {
        RecoveryTrack track = new RecoveryTrack();
        assertEquals(Step.WAIT, track.sample(100L, 10.0, 64.0, 10.0, false, false), "init");
        assertEquals(Step.RETRY, track.sample(300L, 10.0, 64.0, 10.0, false, false), "RETRY");
        assertEquals(Step.DETOUR, track.sample(500L, 10.0, 64.0, 10.0, false, false), "DETOUR");
        assertEquals(Step.REGROUP, track.sample(700L, 10.0, 64.0, 10.0, false, false), "REGROUP skips SHORE");
        assertFalse(track.fobUsed(), "fobUsed false before FOB");

        assertEquals(Step.FOB, track.sample(900L, 10.0, 64.0, 10.0, false, false), "FOB once");
        assertTrue(track.fobUsed(), "fobUsed true after FOB");

        assertEquals(Step.ALERT, track.sample(1100L, 10.0, 64.0, 10.0, false, false), "ALERT after FOB");
        assertEquals(Step.WAIT, track.sample(1300L, 10.0, 64.0, 10.0, false, false), "ALERT throttled");
        assertEquals(Step.WAIT, track.sample(1500L, 10.0, 64.0, 10.0, false, false), "ALERT still throttled");
        assertEquals(Step.ALERT, track.sample(1700L, 10.0, 64.0, 10.0, false, false), "ALERT repeats after cooldown");

        // Even well past fobCooldownTicks (1200), never emits FOB again in the same persistent stall
        assertEquals(Step.ALERT, track.sample(3500L, 10.0, 64.0, 10.0, false, false), "still ALERT, never second FOB");
    }

    private static void testWaterEscalationUsesShoreOnce() {
        RecoveryTrack track = new RecoveryTrack();
        assertEquals(Step.WAIT, track.sample(0L, 0.0, 62.0, 0.0, true, false), "init in water");
        assertEquals(Step.RETRY, track.sample(200L, 0.0, 62.0, 0.0, true, false), "RETRY");
        assertEquals(Step.DETOUR, track.sample(400L, 0.0, 62.0, 0.0, true, false), "DETOUR");
        assertEquals(Step.SHORE, track.sample(600L, 0.0, 62.0, 0.0, true, false), "SHORE in water");
        assertEquals(Step.REGROUP, track.sample(800L, 0.0, 62.0, 0.0, true, false), "REGROUP after single SHORE");
        assertEquals(Step.FOB, track.sample(1000L, 0.0, 62.0, 0.0, true, false), "FOB");
        assertEquals(Step.ALERT, track.sample(1200L, 0.0, 62.0, 0.0, true, false), "ALERT");

        // Entering water mid-stall (after DETOUR) also inserts SHORE before REGROUP
        RecoveryTrack landToWater = new RecoveryTrack();
        assertEquals(Step.WAIT, landToWater.sample(0L, 0.0, 64.0, 0.0, false, false), "init on land");
        assertEquals(Step.RETRY, landToWater.sample(200L, 0.0, 64.0, 0.0, false, false), "RETRY on land");
        assertEquals(Step.DETOUR, landToWater.sample(400L, 0.0, 64.0, 0.0, false, false), "DETOUR on land");
        assertEquals(Step.SHORE, landToWater.sample(600L, 0.0, 62.0, 0.0, true, false), "SHORE after falling in water");
        assertEquals(Step.REGROUP, landToWater.sample(800L, 0.0, 62.0, 0.0, true, false), "REGROUP next");
    }

    private static void testDuplicatesOutOfOrderSubIntervalAndNonFinite() {
        RecoveryTrack track = new RecoveryTrack();
        assertEquals(Step.WAIT, track.sample(100L, 0.0, 64.0, 0.0, false, false), "init");
        assertEquals(Step.WAIT, track.sample(100L, 0.0, 64.0, 0.0, false, false), "exact duplicate ignored");
        assertEquals(Step.WAIT, track.sample(50L, 0.0, 64.0, 0.0, false, false), "out-of-order ignored");

        // Sub-interval call (< 100 ticks) is ignored and must not starve tick 200
        assertEquals(Step.WAIT, track.sample(150L, 0.0, 64.0, 0.0, false, false), "sub-interval ignored");
        assertEquals(100L, track.lastSampleTick(), "lastSampleTick unchanged by ignored calls");
        assertEquals(Step.RETRY, track.sample(200L, 0.0, 64.0, 0.0, false, false), "tick 200 accepted -> RETRY");
        assertEquals(Step.WAIT, track.sample(200L, 0.0, 64.0, 0.0, false, false), "duplicate after action ignored");

        // Non-finite coordinates do not corrupt anchor or state
        assertEquals(Step.WAIT, track.sample(400L, Double.NaN, 64.0, 0.0, false, false), "NaN ignored");
        assertEquals(Step.WAIT, track.sample(400L, 0.0, Double.POSITIVE_INFINITY, 0.0, false, false), "Inf ignored");
        assertEquals(Step.DETOUR, track.sample(400L, 0.0, 64.0, 0.0, false, false), "normal tick 400 still works");
    }

    private static void testActionAndRepeatCooldowns() {
        // 100-tick sampling with default 200-tick actionCooldownTicks
        RecoveryTrack track = new RecoveryTrack();
        assertEquals(Step.WAIT, track.sample(0L, 0.0, 64.0, 0.0, false, false), "init");
        assertEquals(Step.RETRY, track.sample(100L, 0.0, 64.0, 0.0, false, false), "t=100 -> RETRY");
        assertEquals(Step.WAIT, track.sample(200L, 0.0, 64.0, 0.0, false, false), "t=200 -> action cooldown");
        assertEquals(Step.DETOUR, track.sample(300L, 0.0, 64.0, 0.0, false, false), "t=300 -> DETOUR");
        assertEquals(Step.WAIT, track.sample(400L, 0.0, 64.0, 0.0, false, false), "t=400 -> action cooldown");
        assertEquals(Step.REGROUP, track.sample(500L, 0.0, 64.0, 0.0, false, false), "t=500 -> REGROUP");

        // Make progress right after REGROUP; repeat REGROUP cooldown (600 ticks) persists
        assertEquals(Step.WAIT, track.sample(600L, 20.0, 64.0, 0.0, false, false), "progress resets stall");
        assertEquals(Step.RETRY, track.sample(700L, 20.0, 64.0, 0.0, false, false), "new stall RETRY");
        assertEquals(Step.DETOUR, track.sample(900L, 20.0, 64.0, 0.0, false, false), "new stall DETOUR");
        assertEquals(Step.WAIT, track.sample(1050L, 20.0, 64.0, 0.0, false, false), "action cooldown before REGROUP");
        // At t=1099: action cooldown elapsed? 1099-900=199 < 200; test exact regroupCooldown at t=1100 vs custom config
        Config longTeleportCd = new Config(100L, 3.0, 200L, 1000L, 1500L, 600L, 300L);
        RecoveryTrack cdTrack = new RecoveryTrack(longTeleportCd);
        assertEquals(Step.WAIT, cdTrack.sample(0L, 0.0, 64.0, 0.0, false, false), "init");
        assertEquals(Step.RETRY, cdTrack.sample(200L, 0.0, 64.0, 0.0, false, false), "RETRY");
        assertEquals(Step.DETOUR, cdTrack.sample(400L, 0.0, 64.0, 0.0, false, false), "DETOUR");
        assertEquals(Step.REGROUP, cdTrack.sample(600L, 0.0, 64.0, 0.0, false, false), "first REGROUP at 600");
        assertEquals(Step.FOB, cdTrack.sample(800L, 0.0, 64.0, 0.0, false, false), "first FOB at 800");

        // Meaningful progress after FOB resets fobUsed, but repeat cooldowns persist
        assertEquals(Step.WAIT, cdTrack.sample(900L, 100.0, 64.0, 0.0, false, false), "progress at FOB");
        assertFalse(cdTrack.fobUsed(), "fobUsed reset after progress");
        assertEquals(Step.RETRY, cdTrack.sample(1000L, 100.0, 64.0, 0.0, false, false), "new stall RETRY");
        assertEquals(Step.DETOUR, cdTrack.sample(1200L, 100.0, 64.0, 0.0, false, false), "new stall DETOUR");
        assertEquals(Step.WAIT, cdTrack.sample(1400L, 100.0, 64.0, 0.0, false, false), "REGROUP on 1000-tick cd");
        assertEquals(Step.REGROUP, cdTrack.sample(1600L, 100.0, 64.0, 0.0, false, false), "REGROUP allowed at 1600");
        assertEquals(Step.WAIT, cdTrack.sample(1800L, 100.0, 64.0, 0.0, false, false), "FOB on 1500-tick cd");
        assertEquals(Step.WAIT, cdTrack.sample(2100L, 100.0, 64.0, 0.0, false, false), "FOB still on cd at 2100");
        assertEquals(Step.FOB, cdTrack.sample(2300L, 100.0, 64.0, 0.0, false, false), "FOB allowed at 2300 (800+1500)");
    }

    private static void testCombatAndRecentCombatBlockTeleports() {
        RecoveryTrack track = new RecoveryTrack();
        assertEquals(Step.WAIT, track.sample(0L, 0.0, 64.0, 0.0, false, false), "init");
        // Local recovery allowed while moving in combat
        assertEquals(Step.RETRY, track.sample(200L, 0.0, 64.0, 0.0, false, true), "RETRY allowed in combat");
        assertEquals(Step.DETOUR, track.sample(400L, 0.0, 64.0, 0.0, false, true), "DETOUR allowed in combat");
        assertEquals(Step.SHORE, track.sample(600L, 0.0, 62.0, 0.0, true, true), "SHORE allowed in combat");

        // REGROUP blocked in active combat and recent combat (< 300 ticks)
        assertEquals(Step.WAIT, track.sample(800L, 0.0, 62.0, 0.0, true, true), "REGROUP blocked in combat");
        assertTrue(track.inCombatGrace(950L), "in combat grace at +150");
        assertEquals(Step.WAIT, track.sample(950L, 0.0, 62.0, 0.0, true, false), "REGROUP blocked in recent combat");
        assertEquals(Step.WAIT, track.sample(1099L, 0.0, 62.0, 0.0, true, false), "REGROUP blocked at +299");
        assertFalse(track.inCombatGrace(1100L), "combat grace expired at +300");

        // Wait >= minSampleTicks (100) after 1099 -> 1200 -> REGROUP fires
        assertEquals(Step.REGROUP, track.sample(1200L, 0.0, 62.0, 0.0, true, false), "REGROUP allowed after grace");

        // Sub-interval combat report at 1250 refreshes recent combat grace for FOB
        assertEquals(Step.WAIT, track.sample(1250L, 0.0, 62.0, 0.0, true, true), "sub-interval records combat");
        assertEquals(Step.WAIT, track.sample(1400L, 0.0, 62.0, 0.0, true, false), "FOB blocked by recent combat");
        assertFalse(track.fobUsed(), "blocked FOB does not set fobUsed");
        assertEquals(Step.FOB, track.sample(1550L, 0.0, 62.0, 0.0, true, false), "FOB allowed at 1250+300");
        assertTrue(track.fobUsed(), "fobUsed set when FOB emitted");

        // Zero combatGraceTicks still blocks teleports during active combat=true
        RecoveryTrack zeroGrace = new RecoveryTrack(new Config(100L, 3.0, 100L, 0L, 0L, 0L, 0L));
        assertEquals(Step.WAIT, zeroGrace.sample(0L, 0.0, 64.0, 0.0, false, false), "init");
        assertEquals(Step.RETRY, zeroGrace.sample(100L, 0.0, 64.0, 0.0, false, false), "RETRY");
        assertEquals(Step.DETOUR, zeroGrace.sample(200L, 0.0, 64.0, 0.0, false, false), "DETOUR");
        assertEquals(Step.WAIT, zeroGrace.sample(300L, 0.0, 64.0, 0.0, false, true), "active combat blocks REGROUP");
        assertEquals(Step.REGROUP, zeroGrace.sample(400L, 0.0, 64.0, 0.0, false, false), "immediate recovery if grace=0");
    }

    private static void testClearProgressResetAndConfigValidation() {
        assertFalse(Step.WAIT.isTeleport(), "WAIT not teleport");
        assertFalse(Step.RETRY.isTeleport(), "RETRY not teleport");
        assertFalse(Step.DETOUR.isTeleport(), "DETOUR not teleport");
        assertFalse(Step.SHORE.isTeleport(), "SHORE not teleport");
        assertTrue(Step.REGROUP.isTeleport(), "REGROUP is teleport");
        assertTrue(Step.FOB.isTeleport(), "FOB is teleport");
        assertFalse(Step.ALERT.isTeleport(), "ALERT not teleport");

        RecoveryTrack track = new RecoveryTrack();
        assertEquals(Step.WAIT, track.sample(0L, 0.0, 64.0, 0.0, false, true), "init with combat");
        assertEquals(Step.RETRY, track.sample(200L, 0.0, 64.0, 0.0, false, true), "RETRY with combat");

        // Soldier stops moving: clearProgress resets anchor & escalation, keeps combat grace
        track.clearProgress();
        assertTrue(track.inCombatGrace(350L), "clearProgress preserves combat grace");
        assertEquals(Step.WAIT, track.sample(350L, 0.0, 64.0, 0.0, false, false), "fresh anchor after idle");
        assertEquals(Step.RETRY, track.sample(550L, 0.0, 64.0, 0.0, false, false), "restarts at RETRY");

        // Full reset clears combat grace and history
        track.sample(650L, 0.0, 64.0, 0.0, false, true);
        track.reset();
        assertFalse(track.inCombatGrace(700L), "reset clears combat grace");
        assertEquals(RecoveryTrack.NO_TICK, track.lastSampleTick(), "reset clears lastSampleTick");

        assertThrows(() -> new RecoveryTrack(null), NullPointerException.class, "null config");
        assertThrows(() -> new Config(0L, 3.0, 200L, 600L, 1200L, 600L, 300L),
                IllegalArgumentException.class, "minSampleTicks < 1");
        assertThrows(() -> new Config(100L, 0.0, 200L, 600L, 1200L, 600L, 300L),
                IllegalArgumentException.class, "minProgressBlocks <= 0");
        assertThrows(() -> new Config(100L, Double.NaN, 200L, 600L, 1200L, 600L, 300L),
                IllegalArgumentException.class, "minProgressBlocks NaN");
        assertThrows(() -> new Config(100L, 3.0, -1L, 600L, 1200L, 600L, 300L),
                IllegalArgumentException.class, "negative cooldown");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected=" + expected + ", actual=" + actual);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message + ": expected true");
        }
    }

    private static void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError(message + ": expected false");
        }
    }

    private static void assertThrows(Runnable action, Class<? extends Throwable> expected, String message) {
        try {
            action.run();
        } catch (Throwable t) {
            if (expected.isInstance(t)) {
                return;
            }
            throw new AssertionError(message + ": expected " + expected.getName() + " but got " + t.getClass().getName(), t);
        }
        throw new AssertionError(message + ": expected " + expected.getName() + " to be thrown");
    }
}
