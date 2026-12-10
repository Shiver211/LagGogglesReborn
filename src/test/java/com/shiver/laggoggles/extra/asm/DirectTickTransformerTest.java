package com.shiver.laggoggles.extra.asm;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.commons.SimpleRemapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

public class DirectTickTransformerTest {
    private static final String ROOT = "com/shiver/laggoggles/";
    private static final String HOOKS = ROOT + "extra/DirectTickHooks";
    private static final String FIX = DirectTickFixtures.class.getName().replace('.', '/') + "$";
    private static final String MOD = "example/accelerator/";

    static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) != -1; ) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static byte[] resource(String name) throws IOException {
        try (InputStream in = DirectTickTransformerTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(in, name);
            return read(in);
        }
    }

    static Map<String, byte[]> fixture(boolean mcp) throws IOException {
        Map<String, String> names = new HashMap<>();
        String[] simple = {
                "Tickable", "Tile", "Entity", "World", "Pos", "State", "Block", "SamplesStub"
        };
        String[] real = {
                "net/minecraft/util/ITickable",
                "net/minecraft/tileentity/TileEntity",
                "net/minecraft/entity/Entity",
                "net/minecraft/world/World",
                "net/minecraft/util/math/BlockPos",
                "net/minecraft/block/state/IBlockState",
                "net/minecraft/block/Block",
                ROOT + "profiler/Samples"
        };
        for (int i = 0; i < simple.length; i++) {
            names.put(FIX + simple[i], real[i]);
        }
        String modFixtures = "SubTickable Machine Plain Riding OnlySuper ChainBlock Watch OpaqueWatch "
                + "Decoy Unrelated Overload WrongDesc Quiet Scenarios FfdHooks";
        for (String n : modFixtures.split(" ")) {
            names.put(FIX + n, MOD + n);
        }
        names.put(FIX + "Smeltery", "slimeknights/tconstruct/smeltery/tileentity/TileSmeltery");
        names.put(FIX + "OriginalAccelerator", "sol3675/smeltryaccelerator/BlockSmelteryAccelerator");
        names.put(FIX + "AcceleratorConfig", "sol3675/smeltryaccelerator/Config");

        Remapper mapper = new Remapper() {
            @Override
            public String map(String n) {
                return names.getOrDefault(n, n);
            }

            @Override
            public String mapMethodName(String owner, String n, String desc) {
                if (mcp || !names.containsKey(owner)) {
                    return n;
                }
                switch (n) {
                    case "update":
                        return "func_73660_a";
                    case "onUpdate":
                        return "func_70071_h_";
                    case "updateRidden":
                        return "func_70098_U";
                    case "updateTick":
                        return "func_180650_b";
                    case "randomTick":
                        return "func_180645_a";
                    default:
                        return n;
                }
            }
        };

        Map<String, byte[]> data = new HashMap<>();
        for (Map.Entry<String, String> e : names.entrySet()) {
            ClassWriter out = new ClassWriter(0);
            new ClassReader(resource(e.getKey())).accept(new ClassRemapper(out, mapper), 0);
            data.put(e.getValue(), out.toByteArray());
        }
        for (String n : Arrays.asList(HOOKS, HOOKS + "$BlockScope")) {
            data.put(n, resource(n));
        }
        return data;
    }

    private static DirectTickTransformer transformer(
            boolean mcp, Map<String, byte[]> data, Map<String, Integer> reads) {
        return new DirectTickTransformer(mcp, new TickHierarchy(n -> {
            reads.merge(n, 1, Integer::sum);
            byte[] bytes = data.get(n);
            return bytes == null ? null : new ClassReader(bytes);
        }, UnaryOperator.identity()));
    }

    private static final class FixtureLoader extends ClassLoader {
        final Map<String, byte[]> data;
        final boolean guarded;

        FixtureLoader(Map<String, byte[]> data, boolean guarded) {
            super(DirectTickTransformerTest.class.getClassLoader());
            this.data = data;
            this.guarded = guarded;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            String n = name.replace('.', '/');
            if ((n.startsWith("net/minecraft/") && !n.startsWith("net/minecraft/launchwrapper/"))
                    || n.equals(HOOKS)
                    || n.equals(ROOT + "profiler/Samples")) {
                if (guarded || !data.containsKey(n)) {
                    throw new AssertionError("Unexpected game/runtime class load: " + n);
                }
            }
            if (!data.containsKey(n)) {
                return super.loadClass(name, resolve);
            }
            Class<?> c = findLoadedClass(name);
            if (c == null) {
                byte[] b = data.get(n);
                c = defineClass(name, b, 0, b.length);
            }
            if (resolve) {
                resolveClass(c);
            }
            return c;
        }
    }

    private static void runScenario(boolean mcp, String method) throws Throwable {
        Map<String, byte[]> bytes = fixture(mcp);
        DirectTickTransformer t = transformer(mcp, bytes, new HashMap<>());
        for (String simple : Arrays.asList("Watch", "Riding", "ChainBlock", "FfdHooks")) {
            String n = MOD + simple;
            byte[] input = bytes.get(n);
            byte[] out = t.transform(null, n.replace('/', '.'), input);
            assertNotSame(input, out, n);
            assertSame(out, t.transform(null, n.replace('/', '.'), out));
            bytes.put(n, out);
        }
        runScenario(bytes, method);
    }

    static void runScenario(Map<String, byte[]> bytes, String method) throws Throwable {
        Class<?> scenarios = new FixtureLoader(bytes, false).loadClass((MOD + "Scenarios").replace('/', '.'));
        try {
            scenarios.getMethod(method).invoke(null);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @Test
    void interfaceConcreteAndRiddenTargets() throws Throwable {
        runScenario(true, "targets");
        runScenario(false, "targets");
    }

    @Test
    void disabledAndThrowingCallsPreserveDispatch() throws Throwable {
        runScenario(true, "idleAndFailure");
        runScenario(false, "idleAndFailure");
    }

    @Test
    void blockIdentityIncludesWorldAndStablePosition() throws Throwable {
        runScenario(true, "blockScopes");
        runScenario(false, "blockScopes");
    }

    @Test
    void ffdStaticDispatchAndItsTransformedInnerCallAreSampledOnce() throws Throwable {
        runScenario(true, "ffdDispatch");
        runScenario(false, "ffdDispatch");
    }

    private static ClassReader noVisitor(byte[] data) {
        return new ClassReader(data) {
            @Override
            public void accept(ClassVisitor v, int flags) {
                throw new AssertionError("Unexpected class visitor");
            }
        };
    }

    @Test
    void coldPathDoesNotVisitBodiesAndCachesOnlyAvailableOwnerHeaders() throws IOException {
        Map<String, byte[]> bytes = fixture(true);
        Map<String, Integer> reads = new HashMap<>();
        DirectTickTransformer t = transformer(true, bytes, reads);
        for (String n : Arrays.asList("Quiet", "WrongDesc")) {
            byte[] input = bytes.get(MOD + n);
            assertSame(input, t.transform(noVisitor(input), input));
        }
        assertTrue(reads.isEmpty());

        byte[] unrelated = bytes.get(MOD + "Unrelated");
        for (int i = 0; i < 3; i++) {
            assertSame(unrelated, t.transform(noVisitor(unrelated), unrelated));
        }
        assertEquals(Collections.singletonMap(MOD + "Decoy", 1), reads);

        byte[] watch = bytes.get(MOD + "Watch");
        assertSame(watch, transformer(false, bytes, new HashMap<>()).transform(noVisitor(watch), watch)); // Wrong namespace.
        assertSame(watch, t.transform(null, "net.minecraft.world.World", watch)); // Existing mixin owns this dispatch.
        byte[] superOnly = bytes.get(MOD + "OnlySuper");
        assertSame(superOnly, t.transform(null, "example.OnlySuper", superOnly));

        Map<String, byte[]> absent = new HashMap<>();
        DirectTickTransformer optional = transformer(true, absent, new HashMap<>());
        assertSame(unrelated, optional.transform(noVisitor(unrelated), unrelated)); // Missing optional owner: no transformation.

        ClassWriter late = new ClassWriter(0);
        new ClassReader(bytes.get(MOD + "Machine"))
                .accept(new ClassRemapper(late, new SimpleRemapper(MOD + "Machine", MOD + "Decoy")), 0);
        absent.put(MOD + "Decoy", late.toByteArray());
        absent.put(MOD + "SubTickable", bytes.get(MOD + "SubTickable"));
        assertNotSame(unrelated, optional.transform(null, "example.Unrelated", unrelated)); // Late URL is not negatively cached.
    }

    // Loaded together with the production transformer in a loader that refuses MC, Samples and hooks.
    public static class GuardedEntry {
        public static byte[] transform(Map<String, byte[]> data, byte[] caller) {
            TickHierarchy h = new TickHierarchy(n -> {
                byte[] b = data.get(n);
                return b == null ? null : new ClassReader(b);
            }, UnaryOperator.identity());
            return new DirectTickTransformer(true, h).transform(null, "example.accelerator.OpaqueWatch", caller);
        }
    }

    @Test
    void generatingAndDefiningCallerDoesNotLoadGameTypes() throws Exception {
        Map<String, byte[]> inputs = fixture(true);
        Map<String, byte[]> defs = new HashMap<>();
        String pkg = ROOT + "extra/asm/";
        String guardedClasses = "DirectTickTransformer DirectTickTransformer$Kind TickHierarchy "
                + "TickHierarchy$Source TickHierarchy$Header DirectTickTransformerTest$GuardedEntry";
        for (String n : guardedClasses.split(" ")) {
            defs.put(pkg + n, resource(pkg + n));
        }
        ClassLoader loader = new FixtureLoader(defs, true);
        byte[] watch = inputs.get(MOD + "OpaqueWatch");
        Class<?> entry = loader.loadClass(GuardedEntry.class.getName());
        byte[] out = (byte[]) entry.getMethod("transform", Map.class, byte[].class).invoke(null, inputs, watch);
        assertNotSame(watch, out);
        defs.put(MOD + "OpaqueWatch", out);
        Class<?> caller = Class.forName((MOD + "OpaqueWatch").replace('/', '.'), true, loader);
        assertEquals(6, caller.getDeclaredMethods().length); // Reflect over all three bridges with game/optional classes forbidden.
    }
}
