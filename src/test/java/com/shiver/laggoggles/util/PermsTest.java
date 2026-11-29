package com.shiver.laggoggles.util;

import com.shiver.laggoggles.util.Perms.Permission;

import org.junit.jupiter.api.Test;

import static com.shiver.laggoggles.util.Perms.Permission.*;
import static org.junit.jupiter.api.Assertions.*;

class PermsTest {
    @Test
    void fourPermissionLevelsKeepTheirWireOrderAndPrivileges() {
        assertArrayEquals(new Permission[]{NONE, GET, START, FULL}, Permission.values());
        assertFalse(NONE.allows(GET));
        assertTrue(GET.allows(GET));
        assertFalse(GET.allows(START));
        assertTrue(START.allows(GET));
        assertTrue(START.allows(START));
        assertFalse(START.allows(FULL));
        assertTrue(FULL.allows(FULL));
    }

    @Test
    void undergroundRangeUsesIndependentHorizontalAndVerticalLimits() {
        assertTrue(Perms.checkRange(30, 40, 50, 30, 50, 20, 64));
        assertFalse(Perms.checkRange(30, 41, 50, 30, 50, 20, 64));
        assertFalse(Perms.checkRange(30, 40, 50, 29, 50, 20, 64));
    }

    @Test
    void aboveWhitelistHeightOnlyTheHorizontalLimitApplies() {
        assertFalse(Perms.checkRange(0, 0, 10, 64, 50, 20, 64));
        assertTrue(Perms.checkRange(0, 0, 10, 65, 50, 20, 64));
        assertFalse(Perms.checkRange(51, 0, 10, 65, 50, 20, 64));
    }
}
