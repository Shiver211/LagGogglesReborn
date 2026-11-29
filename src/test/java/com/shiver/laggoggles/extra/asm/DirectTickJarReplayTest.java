package com.shiver.laggoggles.extra.asm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.*;

/** Optional offline replay. Supply laggoggles.directTick.{mods,minecraft,cleanroom}; never loads a game class. */
class DirectTickJarReplayTest {
    private static final String KEY = "laggoggles.directTick.";
    private static final String WATCH = "moze_intel/projecte/gameObjs/items/TimeWatch";
    private static final String ACCEL = "sol3675/smeltryaccelerator/BlockSmelteryAccelerator";
    private static final String SMELTERY = "slimeknights/tconstruct/smeltery/tileentity/TileSmeltery";

    private static Path jar(Path dir, String pattern) throws IOException {
        try (DirectoryStream<Path> found = Files.newDirectoryStream(dir, pattern)) {
            return found.iterator().next();
        }
    }

    private static ClassNode node(byte[] bytes) {
        ClassNode c = new ClassNode();
        new ClassReader(bytes).accept(c, 0);
        return c;
    }

    private static List<MethodInsnNode> calls(MethodNode m) {
        List<MethodInsnNode> out = new ArrayList<>();
        for (AbstractInsnNode i = m.instructions.getFirst(); i != null; i = i.getNext()) {
            if (i instanceof MethodInsnNode) {
                out.add((MethodInsnNode) i);
            }
        }
        return out;
    }

    private static MethodNode method(ClassNode c, String name) {
        return c.methods.stream()
                .filter(m -> m.name.equals(name))
                .findFirst()
                .get();
    }

    private static void bridge(byte[] orig, byte[] changed, String host, String owner, String target, int opcode) {
        MethodInsnNode before = calls(method(node(orig), host)).stream()
                .filter(i -> i.owner.equals(owner) && i.name.equals(target))
                .findFirst()
                .get();
        ClassNode after = node(changed);
        List<MethodInsnNode> replacements = new ArrayList<>();
        for (MethodInsnNode i : calls(method(after, host))) {
            assertFalse(i.owner.equals(owner) && i.name.equals(target));
            if (i.owner.equals(after.name) && i.name.startsWith("laggoggles$directTick$")) {
                replacements.add(i);
            }
        }
        assertEquals(1, replacements.size());
        MethodInsnNode replacement = replacements.get(0);
        assertEquals(INVOKESTATIC, replacement.getOpcode());
        MethodNode b = method(after, replacement.name);
        assertEquals(b.desc, replacement.desc);
        assertTrue((b.access & ACC_SYNTHETIC) != 0);

        List<MethodInsnNode> dispatch = new ArrayList<>();
        for (MethodInsnNode i : calls(b)) {
            if (i.owner.equals(owner) && i.name.equals(target)) {
                dispatch.add(i);
            }
        }
        assertEquals(1, dispatch.size());
        assertEquals(opcode, before.getOpcode());
        assertEquals(opcode, dispatch.get(0).getOpcode());
        assertEquals(before.itf, dispatch.get(0).itf);
        assertEquals(before.desc, dispatch.get(0).desc);
    }

    // Run the untouched tick body and its generated bridge. Only replace unrelated registration /
    // creative-tab setup (the constructor) with the fixture's ordinary Block constructor.
    private static void runSmeltery(byte[] transformed) throws Throwable {
        Map<String, byte[]> fixtures = DirectTickTransformerTest.fixture(false);
        ClassNode shell = node(fixtures.get(ACCEL));
        ClassNode actual = node(transformed);
        for (MethodNode m : actual.methods) {
            if (m.name.equals("func_180650_b") || m.name.startsWith("laggoggles$directTick$")) {
                shell.methods.add(m);
            }
        }
        ClassWriter writer = new ClassWriter(0);
        shell.accept(writer);
        fixtures.put(ACCEL, writer.toByteArray());
        DirectTickTransformerTest.runScenario(fixtures, "actualSmeltery");
    }

    @Test
    @EnabledIfSystemProperty(named = "laggoggles.directTick.mods", matches = ".+")
    void instanceAcceleratorsAndColdClassVisits() throws Throwable {
        Path mods = Paths.get(System.getProperty(KEY + "mods"));
        Path pe = jar(mods, "ProjectE-1.12.2-*.jar");
        Path accel = jar(mods, "SimpleSmelteryAccelerator-*.jar");
        URL[] paths = {
                pe.toUri().toURL(),
                accel.toUri().toURL(),
                jar(mods, "TinkersAntique-*.jar").toUri().toURL(),
                jar(mods, "Mantle-*.jar").toUri().toURL(),
                Paths.get(System.getProperty(KEY + "minecraft")).toUri().toURL()
        };

        Map<String, String> map = new HashMap<>();
        Map<String, String> unmap = new HashMap<>();
        try (ZipFile clean = new ZipFile(System.getProperty(KEY + "cleanroom"));
             BufferedReader lines = new BufferedReader(new InputStreamReader(
                     clean.getInputStream(clean.getEntry("deobf_data-1.12.2.tsrg")),
                     StandardCharsets.UTF_8))) {
            for (String s; (s = lines.readLine()) != null; ) {
                if (!s.isEmpty() && !Character.isWhitespace(s.charAt(0))) {
                    String[] pair = s.split(" ", 2);
                    map.put(pair[0], pair[1]);
                    unmap.put(pair[1], pair[0]);
                }
            }
        }

        Set<String> reads = new HashSet<>();
        try (URLClassLoader resources = new URLClassLoader(paths, null) {
            @Override
            public URL findResource(String path) {
                URL u = super.findResource(path);
                if (u != null) {
                    assertTrue(reads.add(path), "header read twice: " + path);
                }
                return u;
            }

            @Override
            protected Class<?> loadClass(String n, boolean resolve) {
                throw new AssertionError("Tried to load " + n);
            }
        };
             ZipFile archive = new ZipFile(pe.toFile());
             ZipFile smeltery = new ZipFile(accel.toFile())) {
            TickHierarchy h = TickHierarchy.resources(
                    resources,
                    n -> unmap.getOrDefault(n, n),
                    n -> map.getOrDefault(n, n));
            DirectTickTransformer t = new DirectTickTransformer(false, h);
            int classes = 0;
            int changed = 0;
            int[] visited = {0};
            boolean sawWatch = false;
            for (Enumeration<? extends ZipEntry> it = archive.entries(); it.hasMoreElements(); ) {
                ZipEntry e = it.nextElement();
                if (!e.getName().endsWith(".class")) {
                    continue;
                }
                byte[] bytes;
                try (InputStream in = archive.getInputStream(e)) {
                    bytes = DirectTickTransformerTest.read(in);
                }
                ClassReader r = new ClassReader(bytes) {
                    @Override
                    public void accept(ClassVisitor v, int flags) {
                        visited[0]++;
                        super.accept(v, flags);
                    }
                };
                byte[] out = t.transform(r, bytes);
                classes++;
                if (out != bytes) {
                    changed++;
                }
                if (e.getName().equals(WATCH + ".class")) {
                    sawWatch = true;
                    bridge(bytes, out, "speedUpTileEntities", "net/minecraft/util/ITickable", "func_73660_a",
                            INVOKEINTERFACE);
                    bridge(bytes, out, "speedUpRandomTicks", "net/minecraft/block/Block", "func_180650_b",
                            INVOKEVIRTUAL);
                }
            }
            assertTrue(sawWatch);
            assertTrue(visited[0] < classes);
            assertTrue(changed > 0);
            System.out.printf(
                    "ProjectE: %d classes, %d body visits, %d changed, %d untouched without a visitor%n",
                    classes, visited[0], changed, classes - visited[0]);

            try (InputStream in = smeltery.getInputStream(smeltery.getEntry(ACCEL + ".class"))) {
                byte[] bytes = DirectTickTransformerTest.read(in);
                byte[] out = t.transform(null, ACCEL.replace('/', '.'), bytes);
                bridge(bytes, out, "func_180650_b", SMELTERY, "func_73660_a", INVOKEVIRTUAL);
                runSmeltery(out);
                assertTrue(reads.contains(SMELTERY + ".class"));
                assertSame(out, t.transform(null, ACCEL.replace('/', '.'), out));

                // A vanilla subclass really is read from its obfuscated client.jar entry and normalized back to SRG.
                String furnace = "net/minecraft/tileentity/TileEntityFurnace";
                TickHierarchy.Header caller = new TickHierarchy.Header(
                        new ClassReader(bytes), UnaryOperator.identity());
                assertTrue(h.isA(furnace, "net/minecraft/tileentity/TileEntity", false, caller));
                assertTrue(h.isA(furnace, "net/minecraft/util/ITickable", true, caller));
                assertNotEquals(furnace, unmap.get(furnace));
                assertTrue(reads.contains(unmap.get(furnace) + ".class"));
            }
        }
    }
}
