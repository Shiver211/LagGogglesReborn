package com.shiver.laggoggles.extra.asm;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.Launch;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.objectweb.asm.Opcodes.*;

public final class DirectTickTransformer implements IClassTransformer {
    private static final String BLOCK = "net/minecraft/block/Block";
    private static final String ENTITY = "net/minecraft/entity/Entity";
    private static final String TICKABLE = "net/minecraft/util/ITickable";
    private static final String TILE = "net/minecraft/tileentity/TileEntity";
    private static final String BLOCK_ARGS = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
            + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V";
    private static final String SAMPLES = "com/shiver/laggoggles/profiler/Samples";
    private static final String HOOKS = "com/shiver/laggoggles/extra/DirectTickHooks";
    private static final String TARGET = "com/shiver/laggoggles/target/TargetMonitor";
    private static final String RECORDING = "com/shiver/laggoggles/target/TargetRecording";
    private static final String PREFIX = "laggoggles$directTick$";

    private enum Kind {
        TILE_TICK,
        ENTITY_TICK,
        BLOCK_TICK
    }

    private final String tile;
    private final String entity;
    private final String ridden;
    private final String scheduled;
    private final String random;
    private final TickHierarchy types;

    public DirectTickTransformer() {
        this(Boolean.TRUE.equals(Launch.blackboard.get("fml.deobfuscatedEnvironment")));
    }

    private DirectTickTransformer(boolean mcp) {
        this(mcp, TickHierarchy.launch(mcp));
    }

    DirectTickTransformer(boolean mcp, TickHierarchy types) {
        this.types = types;
        tile = mcp ? "update" : "func_73660_a";
        entity = mcp ? "onUpdate" : "func_70071_h_";
        ridden = mcp ? "updateRidden" : "func_70098_U";
        scheduled = mcp ? "updateTick" : "func_180650_b";
        random = mcp ? "randomTick" : "func_180645_a";
    }

    private Kind kind(String name, String desc) {
        if ("()V".equals(desc)) {
            if (tile.equals(name)) {
                return Kind.TILE_TICK;
            }
            if (entity.equals(name) || ridden.equals(name)) {
                return Kind.ENTITY_TICK;
            }
        } else if (BLOCK_ARGS.equals(desc) && (scheduled.equals(name) || random.equals(name))) {
            return Kind.BLOCK_TICK;
        }
        return null;
    }

    private boolean owns(Kind k, String owner, boolean itf, TickHierarchy.Header caller) {
        if (k == Kind.TILE_TICK) {
            return (itf || types.isA(owner, TILE, false, caller))
                    && types.isA(owner, TICKABLE, true, caller);
        }
        return !itf && types.isA(owner, k == Kind.ENTITY_TICK ? ENTITY : BLOCK, false, caller);
    }

    private static boolean ascii(ClassReader r, int utf, String s) {
        if (r.readUnsignedShort(utf) != s.length()) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (r.readByte(utf + 2 + i) != s.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    // Inspect only method references. Ordinary classes get no visitor, UTF-8 name decoding or I/O.
    private TickHierarchy.Header candidate(ClassReader r) {
        TickHierarchy.Header caller = null;
        char[] buf = null;
        for (int i = 1; i < r.getItemCount(); i++) {
            int item = r.getItem(i);
            if (item == 0) {
                continue;
            }
            int tag = r.readByte(item - 1);
            if (tag != 10 && tag != 11) {
                continue; // CONSTANT_Methodref / InterfaceMethodref
            }
            int nt = r.getItem(r.readUnsignedShort(item + 2));
            int desc = r.getItem(r.readUnsignedShort(nt + 2));
            int name = r.getItem(r.readUnsignedShort(nt));
            Kind k;
            if (ascii(r, desc, "()V")) {
                if (ascii(r, name, tile)) {
                    k = Kind.TILE_TICK;
                } else if (ascii(r, name, entity) || ascii(r, name, ridden)) {
                    k = Kind.ENTITY_TICK;
                } else {
                    continue;
                }
            } else if (ascii(r, desc, BLOCK_ARGS) && (ascii(r, name, scheduled) || ascii(r, name, random))) {
                k = Kind.BLOCK_TICK;
            } else {
                continue;
            }
            if (caller == null) {
                caller = new TickHierarchy.Header(r, UnaryOperator.identity()); // Already remapped by FML.
                buf = new char[r.getMaxStringLength()];
            }
            if (owns(k, r.readClass(item, buf), tag == 11, caller)) {
                return caller;
            }
        }
        return null;
    }

    private static boolean mixin(List<AnnotationNode> annotations) {
        if (annotations != null) {
            for (AnnotationNode a : annotations) {
                if ("Lorg/spongepowered/asm/mixin/Mixin;".equals(a.desc)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] data) {
        if (data == null || transformedName == null
                || transformedName.startsWith("net.minecraft.")
                || transformedName.startsWith("net.minecraftforge.")
                || transformedName.startsWith("com.shiver.laggoggles.")
                || transformedName.startsWith("org.spongepowered.")
                || transformedName.startsWith("org.objectweb.asm.")
                || transformedName.startsWith("java.")
                || transformedName.startsWith("jdk.")) {
            return data;
        }
        return transform(new ClassReader(data), data);
    }

    byte[] transform(ClassReader r, byte[] data) {
        TickHierarchy.Header caller = candidate(r);
        if (caller == null) {
            return data;
        }
        ClassNode c = new ClassNode();
        r.accept(c, 0);
        boolean itf = (c.access & ACC_INTERFACE) != 0;
        if ((itf && (c.version & 0xffff) < V1_8)
                || mixin(c.visibleAnnotations)
                || mixin(c.invisibleAnnotations)) {
            return data;
        }
        for (MethodNode m : c.methods) {
            if (m.name.startsWith(PREFIX)) {
                return data; // Already processed / name collision.
            }
        }

        Map<String, MethodNode> bridges = new LinkedHashMap<>();
        for (MethodNode m : c.methods) {
            Kind enclosing = kind(m.name, m.desc);
            boolean addedReceiver = false;
            for (AbstractInsnNode i = m.instructions.getFirst(); i != null; ) {
                AbstractInsnNode next = i.getNext();
                if (i.getOpcode() == INVOKEVIRTUAL || i.getOpcode() == INVOKEINTERFACE) {
                    MethodInsnNode call = (MethodInsnNode) i;
                    Kind k = kind(call.name, call.desc);
                    if (k != null && owns(k, call.owner, call.itf, caller)) {
                        boolean nested = k != Kind.BLOCK_TICK
                                && enclosing == k
                                && (m.access & ACC_STATIC) == 0
                                && owns(k, c.name, itf, caller);
                        String key = call.owner + '.' + call.name + call.desc + '/' + nested;
                        MethodNode bridge = bridges.get(key);
                        if (bridge == null) {
                            bridge = bridge(call, k, nested, itf, PREFIX + bridges.size());
                            bridges.put(key, bridge);
                        }
                        if (nested) {
                            m.instructions.insertBefore(i, new VarInsnNode(ALOAD, 0));
                            addedReceiver = true;
                        }
                        m.instructions.set(
                                i, new MethodInsnNode(INVOKESTATIC, c.name, bridge.name, bridge.desc, itf));
                    }
                }
                i = next;
            }
            if (addedReceiver) {
                m.maxStack++;
            }
        }
        if (bridges.isEmpty()) {
            return data;
        }
        c.methods.addAll(bridges.values());
        ClassWriter out = new ClassWriter(r, 0); // Keep original frames; never resolve types via getCommonSuperClass.
        c.accept(out);
        return out.toByteArray();
    }

    private static MethodNode bridge(MethodInsnNode call, Kind k, boolean nested, boolean itf, String name) {
        Type[] args = Type.getArgumentTypes(call.desc);
        int start = 1 + args.length + (nested ? 1 : 0); // Every operand is a reference.
        // Forge enumerates declared methods on mod classes. Do not introduce game/optional types
        // in their reflective signatures; the original symbolic owner is needed only on execution.
        StringBuilder desc = new StringBuilder("(");
        for (int i = 0; i < start; i++) {
            desc.append("Ljava/lang/Object;");
        }
        MethodNode b = new MethodNode(
                ACC_STATIC | ACC_SYNTHETIC | (itf ? ACC_PUBLIC : ACC_PRIVATE),
                name,
                desc.append(")V").toString(),
                null,
                null
        );
        if (k == Kind.BLOCK_TICK) {
            b.visitVarInsn(ALOAD, 0);
            b.visitVarInsn(ALOAD, 1);
            b.visitVarInsn(ALOAD, 2);
            b.visitMethodInsn(
                    INVOKESTATIC, HOOKS, "beginBlock",
                    "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)J", false);
        } else if (nested) {
            b.visitVarInsn(ALOAD, 0);
            b.visitVarInsn(ALOAD, start - 1);
            b.visitMethodInsn(
                    INVOKESTATIC, HOOKS, "beginNested",
                    "(Ljava/lang/Object;Ljava/lang/Object;)J", false);
        } else {
            b.visitMethodInsn(INVOKESTATIC, SAMPLES, "beginWorld", "()J", false);
        }
        b.visitVarInsn(LSTORE, start);
        b.visitVarInsn(ALOAD, 0);
        if (k == Kind.BLOCK_TICK) {
            b.visitVarInsn(ALOAD, 1);
            b.visitVarInsn(ALOAD, 2);
            b.visitMethodInsn(INVOKESTATIC, TARGET, "block",
                    "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)L" + RECORDING + ";", false);
        } else {
            b.visitInsn(ICONST_0);
            b.visitMethodInsn(INVOKESTATIC, TARGET, "object", "(Ljava/lang/Object;Z)L" + RECORDING + ";", false);
        }
        b.visitVarInsn(ASTORE, start + 2);
        Label from = new Label();
        Label to = new Label();
        Label failed = new Label();
        b.visitTryCatchBlock(from, to, failed, null);
        b.visitLabel(from);
        b.visitVarInsn(ALOAD, 0);
        b.visitTypeInsn(CHECKCAST, call.owner); // Exact type in the verifier without loading the owner.
        for (int i = 0; i < args.length; i++) {
            b.visitVarInsn(ALOAD, i + 1);
            // Give the verifier the exact symbolic operand type.
            b.visitTypeInsn(CHECKCAST, args[i].getInternalName());
        }
        // Original dispatch, exactly once.
        b.visitMethodInsn(call.getOpcode(), call.owner, call.name, call.desc, call.itf);
        b.visitLabel(to);
        finish(b, start, k, false);
        b.visitInsn(RETURN);
        b.visitLabel(failed);
        Object[] locals = new Object[start + 2];
        Arrays.fill(locals, 0, start, "java/lang/Object");
        locals[start] = LONG;
        locals[start + 1] = RECORDING;
        b.visitFrame(F_NEW, locals.length, locals, 1, new Object[] { "java/lang/Throwable" });
        finish(b, start, k, true); // Original Throwable stays on stack for ATHROW.
        b.visitInsn(ATHROW);
        b.visitMaxs(6, start + 3); // Throwable + long + receiver + two boolean operands (or 5 block operands).
        return b;
    }

    private static void finish(MethodNode b, int start, Kind k, boolean throwing) {
        b.visitVarInsn(ALOAD, start + 2);
        b.visitMethodInsn(INVOKESTATIC, RECORDING, "end", "(L" + RECORDING + ";)V", false);
        b.visitVarInsn(LLOAD, start);
        if (k == Kind.BLOCK_TICK) {
            b.visitInsn(throwing ? ICONST_1 : ICONST_0);
            b.visitMethodInsn(INVOKESTATIC, HOOKS, "endBlock", "(JZ)V", false);
        } else {
            b.visitVarInsn(ALOAD, 0);
            b.visitInsn(k == Kind.TILE_TICK ? ICONST_1 : ICONST_0);
            b.visitInsn(throwing ? ICONST_1 : ICONST_0);
            b.visitMethodInsn(INVOKESTATIC, HOOKS, "endObject", "(JLjava/lang/Object;ZZ)V", false);
        }
    }
}
