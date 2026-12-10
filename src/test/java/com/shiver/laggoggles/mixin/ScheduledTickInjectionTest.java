package com.shiver.laggoggles.mixin;

import com.google.common.io.ByteStreams;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.struct.MemberInfo;
import org.spongepowered.asm.util.Annotations;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.INVOKESTATIC;

class ScheduledTickInjectionTest {
    private static final String FFD_HOOKS = "xy177/farmersfuturedelight/core/FFDGameplayHooks";
    private static final String FFD_TICK = "updateBlockTickWithWaterlogging";

    private static ClassNode read(String name) throws IOException {
        // Read bytecode without loading or initializing Minecraft or the optional mod.
        try (InputStream in = ScheduledTickInjectionTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(in, name);
            ClassNode node = new ClassNode();
            new ClassReader(ByteStreams.toByteArray(in)).accept(node, 0);
            return node;
        }
    }

    private static void verifyDispatches(int ffdCalls) throws IOException {
        ClassNode mixin = read("com/shiver/laggoggles/mixin/MixinWorldServer");
        MethodNode handler = mixin.methods.stream()
                .filter(m -> m.name.equals("laggoggles$tickScheduledBlock"))
                .findFirst().get();
        AnnotationNode wrap = handler.visibleAnnotations.stream()
                .filter(a -> a.desc.endsWith("/WrapOperation;"))
                .findFirst().get();
        List<AnnotationNode> points = Annotations.getValue(wrap, "at");
        List<String> methods = Annotations.getValue(wrap, "method");
        List<MemberInfo> selectors = points.stream()
                .map(a -> MemberInfo.parse(Annotations.<String>getValue(a, "target"), null).validate())
                .collect(Collectors.toList());

        ClassNode world = read("net/minecraft/world/WorldServer");
        List<MethodInsnNode> calls = new ArrayList<>();
        for (MethodNode method : world.methods) {
            if (!methods.contains(method.name + method.desc)) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.owner.equals("net/minecraft/block/Block") && call.name.equals("updateTick")) {
                    calls.add(call);
                }
            }
        }
        assertEquals(2, calls.size(), "Both real WorldServer scheduled-tick dispatches must be present");

        // Replay FFDHeightTransformer's replacement of the original virtual calls.
        for (int i = 0; i < ffdCalls; i++) {
            MethodInsnNode call = calls.get(i);
            call.desc = "(L" + call.owner + ";" + call.desc.substring(1);
            call.setOpcode(INVOKESTATIC);
            call.owner = FFD_HOOKS;
            call.name = FFD_TICK;
        }

        Type[] args = Type.getArgumentTypes(handler.desc);
        List<Type> operands = Arrays.asList(Arrays.copyOf(args, args.length - 1)); // Exclude Operation.
        int matched = 0;
        for (MethodInsnNode call : calls) {
            assertEquals(1, selectors.stream()
                    .filter(s -> s.matches(call.owner, call.name, call.desc).isExactMatch()).count(),
                    "Each dispatch must match exactly one injection point");
            List<Type> actual = new ArrayList<>();
            if (call.getOpcode() != INVOKESTATIC) actual.add(Type.getObjectType(call.owner));
            actual.addAll(Arrays.asList(Type.getArgumentTypes(call.desc)));
            assertEquals(operands, actual, "Both dispatch shapes must fit the same handler");
            matched++;
        }
        assertEquals(Annotations.<Integer>getValue(wrap, "require").intValue(), matched);
        AnnotationNode ffdPoint = points.stream()
                .filter(a -> Annotations.<String>getValue(a, "target").contains(FFD_HOOKS))
                .findFirst().get();
        assertEquals(Boolean.FALSE, Annotations.getValue(ffdPoint, "remap"));
    }

    @Test
    void vanillaDispatchesMatchWithoutFfd() throws IOException {
        verifyDispatches(0);
    }

    @Test
    void ffdDispatchesKeepBothInjectionsAndTheSameOperands() throws IOException {
        verifyDispatches(2);
    }

    @Test
    void partiallyReplacedDispatchesStillMatchExactlyOnce() throws IOException {
        verifyDispatches(1);
    }
}
