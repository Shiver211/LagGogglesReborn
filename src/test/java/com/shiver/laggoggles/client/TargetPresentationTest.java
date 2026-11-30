package com.shiver.laggoggles.client;

import com.shiver.laggoggles.client.gui.GuiTargetResult;
import com.shiver.laggoggles.target.TargetReport;
import net.minecraft.client.gui.GuiScreen;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class TargetPresentationTest {
    private final long end = TimeUnit.SECONDS.toNanos(30);
    private final TargetClient.Session session = new TargetClient.Session("Target", true, end);

    @Test void countdownRoundsUpAndStopsAtZero() {
        assertEquals(30, session.secondsLeft(1));
        assertEquals(1, session.secondsLeft(end - 1));
        assertEquals(0, session.secondsLeft(end));
        assertEquals(0, session.secondsLeft(end + 1));
    }

    @Test void waitForBothSidesOrAnExplicitServerFailure() {
        session.server = new TargetReport();
        assertTrue(session.running());
        session.client = new TargetReport();
        assertFalse(session.running());
        session.server = null;
        assertTrue(session.running());
        session.serverError = "laggoggles.target.timeout";
        assertFalse(session.running());
    }

    @Test void openFromGameWithoutReplacingAnotherScreenOrReopeningTheSameReport() {
        List<GuiScreen> shown = new ArrayList<>();
        assertFalse(GuiTargetResult.showCompleted(new GuiScreen() {}, session, shown::add));
        assertTrue(shown.isEmpty());
        assertTrue(GuiTargetResult.showCompleted(null, session, shown::add));
        assertTrue(shown.get(0) instanceof GuiTargetResult);
        assertTrue(GuiTargetResult.showCompleted(shown.get(0), session, shown::add));
        assertEquals(1, shown.size());
    }
}
