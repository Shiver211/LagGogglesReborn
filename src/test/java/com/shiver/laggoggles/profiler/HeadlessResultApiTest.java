package com.shiver.laggoggles.profiler;

import com.shiver.laggoggles.packet.ObjectData;
import com.shiver.laggoggles.util.Side;

import com.google.common.io.ByteStreams;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HeadlessResultApiTest {
    @Test
    void legacyRankingWorksWithNoGuiClasses() throws Exception {
        final String outcome = ProfileResult.class.getName();
        final String screen = "com.shiver.laggoggles.client.gui.GuiScanResultsWorld";
        ClassLoader headless = new ClassLoader(getClass().getClassLoader()) {
            @Override
            protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("net.minecraft.client.") || name.equals(screen)) {
                    throw new ClassNotFoundException(name);
                }
                if (!name.equals(outcome) && !name.equals(screen + "$LagSource")) {
                    return super.loadClass(name, resolve);
                }
                Class<?> c = findLoadedClass(name);
                if (c == null) {
                    try (InputStream stream = getResourceAsStream(name.replace('.', '/') + ".class")) {
                        byte[] bytes = ByteStreams.toByteArray(stream);
                        c = defineClass(name, bytes, 0, bytes.length);
                    } catch (IOException ex) {
                        throw new ClassNotFoundException(name, ex);
                    }
                }
                if (resolve) {
                    resolveClass(c);
                }
                return c;
            }
        };
        Class<?> api = headless.loadClass(outcome);
        Object result = api.getConstructor(long.class, long.class, long.class, Side.class, ScanType.class)
                .newInstance(0, 100, 1, Side.DEDICATED_SERVER, ScanType.WORLD);
        for (long n : new long[]{3, 8}) {
            api.getMethod("addData", ObjectData.class).invoke(
                    result,
                    new ObjectData(0, "test", "Entity", new UUID(0, n), n, ObjectData.Type.ENTITY));
        }
        api.getMethod("lock").invoke(result);
        List<?> rows = (List<?>) api.getMethod("getLagSources").invoke(result);
        assertEquals(2, rows.size());
        assertEquals(8L, rows.get(0).getClass().getField("nanos").getLong(rows.get(0)));
        assertSame(headless, rows.get(0).getClass().getClassLoader());
    }
}
