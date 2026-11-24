// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.launchsmoke;

import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import cpw.mods.modlauncher.api.ITransformerVotingContext;
import cpw.mods.modlauncher.api.TransformerVoteResult;
import cpw.mods.modlauncher.api.TargetType;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Kernel32;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.io.File;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

/** Always available in the service layer, even when dependency failure excludes runtime mods. */
public final class Probe implements ITransformationService {
    private static int frames;
    @Override public String name() { return "zinzincfix-startup-probe"; }
    @Override public void onLoad(IEnvironment environment, Set<String> otherServices) {}
    @Override public void initialize(IEnvironment environment) {
        Thread watchdog = new Thread(() -> {
            try { Thread.sleep(180_000); } catch (InterruptedException e) { return; }
            System.err.println("LAUNCH PROBE FAIL: expected screen was not rendered");
            finish(1);
        }, "launch-probe-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }
    @Override public List<? extends ITransformer<?>> transformers() { return List.of(new FrameTransformer()); }

    public static void afterFrame(Object mc, boolean render) {
        if (!render) return;
        try {
            Class<?> type = mc.getClass();
            if (type.getMethod("getOverlay").invoke(mc) != null
                    || !(boolean) type.getMethod("isGameLoadFinished").invoke(mc)) return;
            Object screen = type.getField("screen").get(mc);
            if (screen == null) return;
            boolean error = Boolean.getBoolean("launchProbe.error");
            String expected = error ? "net.neoforged.neoforge.client.gui.LoadingErrorScreen"
                    : "net.minecraft.client.gui.screens.TitleScreen";
            if (!screen.getClass().getName().equals(expected) || ++frames < 3) return;
            if (!error) {
                Class<?> bridge = Class.forName("customskinloader.fake.itf.IFakeIResourceManager$V1", false, type.getClassLoader());
                if (!bridge.isInstance(type.getMethod("getResourceManager").invoke(mc)))
                    throw new AssertionError("Healthy CustomSkinLoader transformation was disabled");
            }
            Class<?> screenshots = Class.forName("net.minecraft.client.Screenshot", true, type.getClassLoader());
            Object target = type.getMethod("getMainRenderTarget").invoke(mc);
            Method capture = java.util.Arrays.stream(screenshots.getMethods()).filter(it -> it.getName().equals("takeScreenshot")
                    && it.getParameterCount() == 1).findFirst().orElseThrow();
            Object image = capture.invoke(null, target);
            try {
                File directory = (File) type.getField("gameDirectory").get(mc);
                image.getClass().getMethod("writeToFile", File.class).invoke(image, new File(directory, "outcome.png"));
            } finally { ((AutoCloseable) image).close(); }
            System.out.println("LAUNCH PROBE PASS: rendered " + expected + "; error=" + error);
            finish(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            finish(1);
        }
    }

    private static void finish(int code) {
        System.out.flush(); System.err.flush();
        if (Platform.isWindows()) Kernel32.INSTANCE.TerminateProcess(Kernel32.INSTANCE.GetCurrentProcess(), code);
        Runtime.getRuntime().halt(code);
    }

    private static final class FrameTransformer implements ITransformer<ClassNode> {
        @Override public ClassNode transform(ClassNode node, ITransformerVotingContext context) {
            for (var method : node.methods) if (method.name.equals("runTick") && method.desc.equals("(Z)V")) {
                for (var instruction : method.instructions.toArray()) if (instruction.getOpcode() == Opcodes.RETURN) {
                    var call = new InsnList();
                    call.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    call.add(new VarInsnNode(Opcodes.ILOAD, 1));
                    call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "com/zinzinc/launchsmoke/Probe", "afterFrame", "(Ljava/lang/Object;Z)V", false));
                    method.instructions.insertBefore(instruction, call);
                }
            }
            return node;
        }
        @Override public TransformerVoteResult castVote(ITransformerVotingContext context) { return TransformerVoteResult.YES; }
        @Override public Set<Target<ClassNode>> targets() { return Set.of(Target.targetClass("net.minecraft.client.Minecraft")); }
        @Override public TargetType<ClassNode> getTargetType() { return TargetType.CLASS; }
    }
}
