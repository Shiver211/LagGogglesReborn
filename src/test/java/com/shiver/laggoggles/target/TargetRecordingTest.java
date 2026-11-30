package com.shiver.laggoggles.target;

import org.junit.jupiter.api.Test;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class TargetRecordingTest {
    private final StackTraceElement[] trace = { new StackTraceElement("Machine", "tick", "Machine.java", 42) };

    @Test void exactTimesSurviveMissedSamplesAndAnEarlyStop() {
        TargetRecording r = new TargetRecording(100, 1000);
        assertSame(r, r.enter(false, 110));
        assertNull(r.enter(false, 115)); // Nested direct dispatch, already charged to the outer target.
        r.leave(130);
        r.period(false, 140);
        r.enter(true, 150); r.leave(160); r.period(true, 180);
        TargetReport result = r.finish("replaced", 200);
        assertEquals(100, result.elapsed);
        assertEquals("replaced", result.reason);
        assertEquals(20, result.tick.total);
        assertEquals(1, result.tick.periods);
        assertEquals(1, result.tick.calls);
        assertTrue(result.tick.stacks.isEmpty());
        assertEquals(10, result.render.peak);
        assertEquals(1, result.render.periods);
        assertNull(r.enter(false, 210));
    }

    @Test void stackMustBelongToTheSameLiveInvocation() {
        TargetRecording r = new TargetRecording(100, 100);
        r.enter(false, 110); r.leave(120);
        r.enter(true, 150);
        r.sample(1, false, trace); // Late sample from the first invocation.
        r.sample(3, true, trace); r.sample(3, true, trace);
        r.leave(250); // Clip the call at the deadline.
        assertNull(r.enter(false, 251));
        TargetReport result = r.finish("done", 260);
        assertEquals(100, result.elapsed);
        assertEquals(0, result.tick.samples);
        assertEquals(2, result.render.samples);
        assertEquals(2L, result.render.stacks.get(trace[0].toString()).longValue());
        assertEquals(50, result.render.total);
    }

    @Test void backgroundSamplerSeesInsideTheCallback() throws Exception {
        TargetRecording r = new TargetRecording(System.nanoTime(), TimeUnit.SECONDS.toNanos(10));
        r.startSampling();
        TargetReport result;
        try {
            assertSame(r, r.enter(false, System.nanoTime()));
            Thread.sleep(150);
            TargetRecording.end(r);
        } finally { result = r.finish("done", System.nanoTime()); }
        assertEquals(1, result.tick.calls);
        assertTrue(result.tick.stacks.keySet().stream().anyMatch(s -> s.contains("backgroundSamplerSeesInsideTheCallback")));
    }
}
