package com.shiver.laggoggles.extra.asm;

import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;
import org.objectweb.asm.ClassReader;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** Only resolve inheritance for candidate invocation owners; never define classes or run transformers. */
final class TickHierarchy {
    interface Source {
        ClassReader read(String internalName) throws IOException;
    }

    static final class Header {
        final String name;
        final String parent;
        final String[] interfaces;

        Header(ClassReader r, UnaryOperator<String> map) {
            name = map.apply(r.getClassName());
            String sup = r.getSuperName();
            parent = sup == null ? null : map.apply(sup);
            interfaces = r.getInterfaces();
            for (int i = 0; i < interfaces.length; i++) {
                interfaces[i] = map.apply(interfaces[i]);
            }
        }
    }

    private final Source source;
    private final UnaryOperator<String> map;
    private final Function<String, Header> readHeader = this::read;
    private final Map<String, Header> headers = new ConcurrentHashMap<>();

    TickHierarchy(Source source, UnaryOperator<String> map) {
        this.source = source;
        this.map = map;
    }

    static TickHierarchy launch(boolean mcp) {
        return resources(
                Launch.classLoader,
                name -> mcp ? name : FMLDeobfuscatingRemapper.INSTANCE.unmap(name),
                name -> mcp ? name : FMLDeobfuscatingRemapper.INSTANCE.map(name)
        );
    }

    static TickHierarchy resources(URLClassLoader loader, UnaryOperator<String> unmap, UnaryOperator<String> map) {
        return new TickHierarchy(name -> {
            // The same URL lookup as LaunchClassLoader.getClassBytes, without poisoning its
            // negative resource cache if an optional mod has not added its URL yet.
            URL url = loader.findResource(unmap.apply(name) + ".class");
            if (url == null) {
                return null;
            }
            try (InputStream in = url.openStream()) {
                return new ClassReader(in);
            }
        }, map);
    }

    private Header read(String name) {
        try {
            ClassReader r = source.read(name);
            return r == null ? null : new Header(r, map); // Do not cache misses or keep class byte arrays.
        } catch (IOException unavailable) {
            return null;
        }
    }

    boolean isA(String name, String root, boolean viaInterfaces, Header caller) {
        if (name.equals(root)) {
            return true;
        }
        if (name.startsWith("java/") || name.startsWith("[")) {
            return false;
        }
        Header h = name.equals(caller.name) ? caller : headers.computeIfAbsent(name, readHeader);
        if (h == null) {
            return false;
        }
        if (viaInterfaces) {
            for (String i : h.interfaces) {
                if (i.equals(root)) {
                    return true;
                }
            }
        }
        if (h.parent != null && isA(h.parent, root, viaInterfaces, caller)) {
            return true;
        }
        if (viaInterfaces) {
            for (String i : h.interfaces) {
                if (isA(i, root, true, caller)) {
                    return true;
                }
            }
        }
        return false;
    }
}
