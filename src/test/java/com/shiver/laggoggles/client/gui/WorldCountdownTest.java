package com.shiver.laggoggles.client.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldCountdownTest {
    @Test void followsTheServerDeadlineAndStopsOnEitherExpiryOrStop() {
        try {
            GuiProfile.PROFILING_PLAYER = "player";
            GuiProfile.PROFILE_END_TIME = 12000;
            assertEquals(5, GuiProfile.worldSecondsLeft(7001));
            assertEquals(1, GuiProfile.worldSecondsLeft(11999));
            assertEquals(-1, GuiProfile.worldSecondsLeft(12000));
            GuiProfile.PROFILING_PLAYER = null;
            assertEquals(-1, GuiProfile.worldSecondsLeft(8000));
        } finally {
            GuiProfile.reset();
        }
    }
}
