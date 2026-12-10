package com.shiver.laggoggles.extra.asm;

import com.shiver.laggoggles.extra.DirectTickHooks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Renamed into a separate, game-free class loader; both MCP and SRG exercise the production bridges. */
public class DirectTickFixtures {
    // Shared with the test loader, not remapped.
    public static final class Probe {
        public static boolean enabled;
        public static RuntimeException tickFailure;
        public static Error metadataFailure;
        public static int snapshots;

        public static final List<Object> calls = new ArrayList<>();
        public static final List<Object> targets = new ArrayList<>();
        public static final List<Object> positions = new ArrayList<>();

        public static void reset() {
            enabled = true;
            tickFailure = null;
            metadataFailure = null;
            snapshots = 0;
            calls.clear();
            targets.clear();
            positions.clear();
        }

        public static void called(Object target) {
            calls.add(target);
            if (tickFailure != null) {
                throw tickFailure;
            }
        }

        public static void sample(Object target, Object pos) {
            targets.add(target);
            positions.add(pos);
            if (metadataFailure != null) {
                throw metadataFailure;
            }
        }
    }

    public interface Tickable {
        void update();
    }

    public interface SubTickable extends Tickable {
    }

    public static class Tile {
    }

    public static class Machine extends Tile implements SubTickable {
        public void update() {
            Probe.called(this);
        }
    }

    public static class Smeltery extends Machine {
    }

    public static class Plain implements Tickable {
        public void update() {
            Probe.called(this);
        }
    }

    public static class Entity {
        public void onUpdate() {
            Probe.called(this);
        }

        public void updateRidden() {
            Probe.called(this);
        }
    }

    public static class Riding extends Entity {
        public Entity other;

        @Override
        public void updateRidden() {
            onUpdate();
            other.onUpdate();
        }
    }

    public static class OnlySuper extends Entity {
        @Override
        public void onUpdate() {
            super.onUpdate();
        }
    }

    public static class World {
        public boolean field_72995_K;
        public Tile below;
        public Pos queried;
        public int scheduled;

        public Tile func_175625_s(Pos p) {
            queried = p;
            return below;
        }

        public void func_180497_b(Pos p, Block b, int ticks, int priority) {
            scheduled++;
        }
    }

    public static class AcceleratorConfig {
        public static int multiplier;
    }

    // Replaced by the actual jar's method in offline replay.
    public static class OriginalAccelerator extends Block {
    }

    public static class Pos {
        public int n;
        public boolean mutable;
        public boolean broken;

        public Pos(int n) {
            this.n = n;
        }

        public Pos(int x, int y, int z) {
            this(y);
        }

        public int func_177958_n() {
            return 0;
        }

        public int func_177956_o() {
            return n;
        }

        public int func_177952_p() {
            return 0;
        }

        public Pos toImmutable() {
            Probe.snapshots++;
            if (broken) {
                throw new AssertionError("bad position");
            }
            return mutable ? new Pos(n) : this;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Pos && n == ((Pos) o).n;
        }

        @Override
        public int hashCode() {
            return n;
        }
    }

    public interface State {
        Block func_177230_c();
    }

    public static class Block {
        public void updateTick(World w, Pos p, State s, Random r) {
            Probe.called(this);
        }

        public void randomTick(World w, Pos p, State s, Random r) {
            Probe.called(this);
        }
    }

    public static class ChainBlock extends Block {
        public Block next;
        public World nextWorld;
        public Pos nextPos;

        @Override
        public void randomTick(World w, Pos p, State s, Random r) {
            Probe.called(this);
            if (p.mutable) {
                p.n++; // Mutate the actual outer argument.
            }
            // Also overwrite the argument slots before the inner call.
            w = nextWorld;
            p = nextPos;
            next.updateTick(w, p, s, r);
        }
    }

    public static class SamplesStub {
        public static long beginWorld() {
            return Probe.enabled ? 123L : 0L;
        }

        public static void tile(long start, Tile target) {
            Probe.sample(target, null);
        }

        public static void entity(long start, Entity target) {
            Probe.sample(target, null);
        }

        public static void block(long start, World w, Pos pos) {
            Probe.sample(w, pos);
        }
    }

    public static class Watch {
        // Same dispatch shapes as the actual ProjectE watch and smeltery accelerator.
        public static void tiles(Tickable t, int repeats) {
            for (int i = 0; i < repeats; i++) {
                t.update();
            }
        }

        public static void sub(SubTickable t) {
            t.update();
        }

        public static void concrete(Smeltery t) {
            t.update();
        }

        public static void scheduled(Block b, World w, Pos p) {
            b.updateTick(w, p, null, null);
        }

        public static void random(Block b, World w, Pos p) {
            b.randomTick(w, p, null, null);
        }

        public static void passenger(Entity e) {
            e.updateRidden();
        }
    }

    public static class FfdHooks {
        public static void updateBlockTickWithWaterlogging(Block b, World w, Pos p, State s, Random r) {
            b.updateTick(w, p, s, r);
        }
    }

    public static class OpaqueWatch {
        public static void face(Object t) {
            ((Tickable) t).update();
        }

        public static void tile(Object t) {
            ((Smeltery) t).update();
        }

        public static void block(Object b, Object w, Object p) {
            ((Block) b).updateTick((World) w, (Pos) p, null, null);
        }
    }

    public static class Decoy {
        public void update() {
            Probe.called(this);
        }
    }

    public static class Unrelated {
        public static void run(Decoy d) {
            d.update();
        }
    }

    public static class Overload extends Machine {
        public void update(int n) {
        }
    }

    public static class WrongDesc {
        public static void run(Overload m) {
            m.update(1);
        }
    }

    public static class Quiet {
        public static void run(Runnable r) {
            r.run();
        }
    }

    // Called reflectively inside the fixture loader; not instrumented itself (acts as the test driver).
    public static class Scenarios {
        public static void ffdDispatch() {
            Probe.reset();
            Block b = new Block();
            World w = new World();
            Pos p = new Pos(7);
            // WorldServer wraps FFD's static dispatch; the transformer also sees its inner call.
            long start = DirectTickHooks.beginBlock(b, w, p);
            try {
                FfdHooks.updateBlockTickWithWaterlogging(b, w, p, null, null);
            } finally {
                DirectTickHooks.endBlock(start, false);
            }
            assertEquals(Arrays.asList(b), Probe.calls);
            assertEquals(Arrays.asList(w), Probe.targets);
            assertEquals(Arrays.asList(p), Probe.positions);
        }

        public static void targets() {
            Probe.reset();
            Smeltery tile = new Smeltery();
            Plain nonTile = new Plain();
            Watch.tiles(tile, 3);
            Watch.concrete(tile);
            Watch.sub(tile);
            Watch.tiles(nonTile, 1);
            assertEquals(Arrays.asList(tile, tile, tile, tile, tile, nonTile), Probe.calls);
            assertEquals(Arrays.asList(tile, tile, tile, tile, tile), Probe.targets);

            Probe.reset();
            Riding e = new Riding();
            e.other = new Entity();
            Watch.passenger(e);
            assertEquals(Arrays.asList(e, e.other), Probe.calls);
            assertEquals(Arrays.asList(e.other, e), Probe.targets); // Self delegation once; other entity separately.
        }

        public static void idleAndFailure() {
            Probe.reset();
            Smeltery tile = new Smeltery();
            Block block = new Block();
            World w = new World();
            Pos p = new Pos(8);
            Probe.enabled = false;
            Watch.concrete(tile);
            Watch.scheduled(block, w, p);
            assertEquals(Arrays.asList(tile, block), Probe.calls);
            assertTrue(Probe.targets.isEmpty());
            assertEquals(0, Probe.snapshots);

            Probe.reset();
            Probe.tickFailure = new IllegalStateException("original");
            Probe.metadataFailure = new AssertionError("metadata");
            assertSame(Probe.tickFailure, assertThrows(IllegalStateException.class, () -> Watch.tiles(tile, 1)));
            assertSame(
                    Probe.tickFailure,
                    assertThrows(IllegalStateException.class, () -> Watch.scheduled(block, w, p)));
            assertEquals(Arrays.asList(tile, block), Probe.calls);
            assertEquals(Arrays.asList(tile, w), Probe.targets);

            Probe.reset();
            Watch.scheduled(block, w, p);
            assertEquals(Arrays.asList(w), Probe.targets); // No stale scope after exceptions.
            assertThrows(NullPointerException.class, () -> Watch.concrete(null));
            assertEquals(Arrays.asList(w), Probe.targets);

            Probe.reset();
            p.broken = true;
            Probe.tickFailure = new IllegalStateException("original");
            assertSame(
                    Probe.tickFailure,
                    assertThrows(IllegalStateException.class, () -> Watch.scheduled(block, w, p)));
            assertEquals(Arrays.asList(block), Probe.calls);
            assertTrue(Probe.targets.isEmpty());
        }

        public static void actualSmeltery() {
            Probe.reset();
            OriginalAccelerator b = new OriginalAccelerator();
            World w = new World();
            Pos p = new Pos(10);
            Smeltery tile = new Smeltery();
            w.below = tile;
            State state = () -> b;
            AcceleratorConfig.multiplier = 4;
            b.updateTick(w, p, state, null);
            assertEquals(Collections.nCopies(4, tile), Probe.calls);
            assertEquals(Collections.nCopies(4, tile), Probe.targets);
            assertEquals(new Pos(9), w.queried);
            assertEquals(1, w.scheduled);

            Probe.reset();
            Probe.enabled = false;
            b.updateTick(w, p, state, null);
            assertEquals(Collections.nCopies(4, tile), Probe.calls);
            assertTrue(Probe.targets.isEmpty());
            assertEquals(2, w.scheduled);

            Probe.reset();
            Probe.tickFailure = new IllegalArgumentException("smeltery");
            Probe.metadataFailure = new AssertionError("metadata");
            assertSame(
                    Probe.tickFailure,
                    assertThrows(IllegalArgumentException.class, () -> b.updateTick(w, p, state, null)));
            assertEquals(Arrays.asList(tile), Probe.calls);
            assertEquals(Arrays.asList(tile), Probe.targets);
            assertEquals(2, w.scheduled);
        }

        public static void blockScopes() {
            ChainBlock b = new ChainBlock();
            World w = new World();
            World other = new World();
            Pos p = new Pos(7);
            b.next = b;
            b.nextWorld = w;
            b.nextPos = new Pos(7);
            Probe.reset();
            // Model the vanilla WrapOperation: the outer tick itself is not a third-party call site.
            long start = DirectTickHooks.beginBlock(b, w, p);
            try {
                b.randomTick(w, p, null, null);
            } finally {
                DirectTickHooks.endBlock(start, false);
            }
            assertEquals(Arrays.asList(b, b), Probe.calls);
            assertEquals(Arrays.asList(p), Probe.positions);

            b.nextPos = new Pos(9);
            Probe.reset();
            Watch.random(b, w, p);
            assertEquals(Arrays.asList(b, b), Probe.calls);
            assertEquals(Arrays.asList(b.nextPos, p), Probe.positions);

            b.nextWorld = other;
            b.nextPos = p;
            Probe.reset();
            Watch.random(b, w, p);
            assertEquals(Arrays.asList(other, w), Probe.targets);
            assertEquals(Arrays.asList(p, p), Probe.positions);

            b.nextWorld = w;
            b.next = new Block();
            Probe.reset();
            Watch.random(b, w, p);
            assertEquals(Arrays.asList(b, b.next), Probe.calls);
            assertEquals(2, Probe.targets.size());

            b.next = b;
            p.mutable = true;
            Probe.reset();
            Watch.random(b, w, p);
            assertEquals(Arrays.asList(new Pos(8), new Pos(7)), Probe.positions);
        }
    }
}
