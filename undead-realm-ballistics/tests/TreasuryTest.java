package com.undeadrealm.ballistics;

import java.util.UUID;

public final class TreasuryTest {
    public static void main(String[] args) {
        testManualHolds();
        testAutomaticCap();
        testExactBalanceAndNegativePrice();
    }

    private static void testManualHolds() {
        Treasury treasury = treasury();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();

        assert treasury.available() == 90;
        assert treasury.hold(first, 45, false);
        assert !treasury.hold(first, 45, false);
        assert treasury.hold(second, 45, false);
        assert treasury.available() == 0;
        assert !treasury.hold(third, 1, false);

        assert treasury.finish(first, false);
        assert treasury.balance == 100;
        assert treasury.available() == 45;
        assert !treasury.finish(first, false);

        assert treasury.finish(second, true);
        assert treasury.balance == 55;
        assert treasury.available() == 45;
        assert !treasury.finish(second, true);
    }

    private static void testAutomaticCap() {
        Treasury treasury = treasury();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assert treasury.hold(first, 30, true);
        assert treasury.hold(second, 15, true);
        assert treasury.available() == 45;
        assert !treasury.hold(UUID.randomUUID(), 1, true);

        assert treasury.finish(first, true);
        assert treasury.balance == 70;
        assert !treasury.hold(UUID.randomUUID(), 1, true);
        assert treasury.finish(second, true);
        assert treasury.spent == 45;
        assert !treasury.hold(UUID.randomUUID(), 1, true);
    }

    private static void testExactBalanceAndNegativePrice() {
        Treasury treasury = treasury();
        treasury.balance = 55;
        UUID exactBalance = UUID.randomUUID();

        assert !treasury.hold(UUID.randomUUID(), -1, false);
        assert !treasury.hold(UUID.randomUUID(), -1, true);
        assert treasury.hold(exactBalance, 45, true);
        assert treasury.finish(exactBalance, true);
        assert treasury.balance == 10;
        assert treasury.available() == 0;
    }

    private static Treasury treasury() {
        Treasury treasury = new Treasury();
        treasury.balance = 100;
        treasury.reserve = 10;
        treasury.cap = 45;
        treasury.spent = 0;
        return treasury;
    }
}
