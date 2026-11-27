// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.veilsodiumsmoke;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.script.ScriptEngine;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.openjdk.nashorn.api.scripting.NashornScriptEngineFactory;

public final class TransformCheck {
    private static final String MIXIN = "foundry/veil/forge/mixin/compat/sodium/DefaultFluidRendererMixin.class";
    private static final String QUAD = "net/caffeinemc/mods/sodium/client/model/quad/ModelQuadView";
    private static final String OLD_TEX_V = "L" + QUAD + ";getTexV(I)F";
    private static final String NEW_TEX_V = "L" + QUAD + ";sodium$getTexV(I)F";
    private static final String INJECT = "Lorg/spongepowered/asm/mixin/injection/Inject;";

    private static int checks;
    private static Path script;

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("usage: TransformCheck <repo> <mods-dir>");
        Path repo = Path.of(args[0]);
        Path mods = Path.of(args[1]);
        script = repo.resolve("src/main/resources/coremods/veil_sodium_0814.js");
        byte[] original = readNestedClass(findOne(mods, "sable-neoforge-*.jar"),
                "META-INF/jarjar/veil-neoforge-", MIXIN);
        Path sodiumJar = findOne(mods, "sodium-neoforge-*.jar");
        String sodiumQuadEntry = "META-INF/jarjar/net.caffeinemc.sodium-neoforge-";
        byte[] normalized = write(parse(original));

        ClassNode baseline = parse(original);
        MethodNode buffer = method(baseline, "bufferNormal");
        check("baseline has bufferNormal", buffer != null);
        check("baseline injects on old getTexV", countValues(buffer, OLD_TEX_V) == 1);
        check("baseline callback calls old getFaceNormal", countCalls(buffer, "getFaceNormal", "()I") == 1);
        System.out.println("baseline layout: old injection point and old callback");

        check("Veil flag off leaves mixin unchanged", Arrays.equals(normalized, run(original, "false", "true")));
        check("Sodium rename flag off leaves mixin unchanged", Arrays.equals(normalized, run(original, "true", "false")));
        System.out.println("flags off: bytecode unchanged (ASM-normalized)");

        byte[] patchedBytes = run(original, "true", "true");
        ClassNode patched = parse(patchedBytes);
        MethodNode callback = method(patched, "bufferNormal");
        check("patched injects on sodium$getTexV", countValues(callback, NEW_TEX_V) == 1);
        check("patched no longer injects on old getTexV", countValues(callback, OLD_TEX_V) == 0);
        check("patched callback calls sodium$getFaceNormal", countCalls(callback, "sodium$getFaceNormal", "()I") == 1);
        check("patched no longer calls old getFaceNormal", countCalls(callback, "getFaceNormal", "()I") == 0);
        check("patched bytes differ from baseline", !Arrays.equals(normalized, patchedBytes));
        check("patched round-trips stably", Arrays.equals(patchedBytes, write(parse(patchedBytes))));
        assertNoOtherModelQuadCalls(patched);
        System.out.println("flags on: injection point and callback both adapted");

        ClassNode sodiumQuad = parse(readNestedClass(sodiumJar, sodiumQuadEntry,
                "net/caffeinemc/mods/sodium/client/model/quad/ModelQuadView.class"));
        check("Sodium declares sodium$getTexV(I)F", hasMethod(sodiumQuad, "sodium$getTexV", "(I)F"));
        check("Sodium declares sodium$getFaceNormal()I", hasMethod(sodiumQuad, "sodium$getFaceNormal", "()I"));
        check("patched inject target exists in Sodium", hasMethod(sodiumQuad, "sodium$getTexV", "(I)F"));

        ClassNode sodiumRenderer = parse(readNestedClass(sodiumJar, sodiumQuadEntry,
                "net/caffeinemc/mods/sodium/client/render/chunk/compile/pipeline/DefaultFluidRenderer.class"));
        check("Sodium writeQuad uses new tex V", hasCall(sodiumRenderer, "writeQuad", QUAD, "sodium$getTexV", "(I)F"));
        check("Sodium writeQuad uses new face normal",
                hasCall(sodiumRenderer, "writeQuad", QUAD, "sodium$getFaceNormal", "()I"));

        System.out.println("PASS: " + checks + " checks");
    }

    private static void assertNoOtherModelQuadCalls(ClassNode node) {
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions) {
                if (!(insn instanceof MethodInsnNode call) || !call.owner.equals(QUAD)) continue;
                check("no stale ModelQuadView API: " + call.name + call.desc,
                        call.name.equals("sodium$getFaceNormal") || call.name.equals("sodium$getTexV"));
            }
        }
    }

    private static boolean hasMethod(ClassNode node, String name, String desc) {
        return node.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals(desc));
    }

    private static boolean hasCall(ClassNode node, String method, String owner, String name, String desc) {
        MethodNode m = method(node, method);
        if (m == null) return false;
        for (AbstractInsnNode insn : m.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(owner) &&
                    call.name.equals(name) && call.desc.equals(desc)) return true;
        }
        return false;
    }

    private static int countCalls(MethodNode method, String name, String desc) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(QUAD) &&
                    call.name.equals(name) && call.desc.equals(desc)) count++;
        }
        return count;
    }

    private static int countValues(MethodNode method, String expected) {
        int count = 0;
        List<AnnotationNode> annotations = new ArrayList<>();
        if (method.visibleAnnotations != null) annotations.addAll(method.visibleAnnotations);
        if (method.invisibleAnnotations != null) annotations.addAll(method.invisibleAnnotations);
        for (AnnotationNode annotation : annotations) {
            if (annotation.desc.equals(INJECT)) count += countValues(annotation.values, expected);
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private static int countValues(List<Object> values, String expected) {
        if (values == null) return 0;
        int count = 0;
        for (Object value : values) {
            if (expected.equals(value)) count++;
            else if (value instanceof List<?> list) count += countValues((List<Object>) list, expected);
            else if (value instanceof AnnotationNode annotation) count += countValues(annotation.values, expected);
        }
        return count;
    }

    private static MethodNode method(ClassNode node, String name) {
        for (MethodNode method : node.methods) if (method.name.equals(name)) return method;
        return null;
    }

    private static byte[] run(byte[] input, String veil, String rename) throws Exception {
        System.setProperty("zinzincfix.mod.veil", veil);
        System.setProperty("zinzincfix.compat.sodiumQuadRename", rename);
        System.setProperty("coremod.zinzincfix.mod.veil", "zinzincfix.mod.veil");
        System.setProperty("coremod.zinzincfix.compat.sodiumQuadRename", "zinzincfix.compat.sodiumQuadRename");
        ScriptEngine engine = new NashornScriptEngineFactory().getScriptEngine(new String[]{"--language=es6"});
        try (Reader reader = Files.newBufferedReader(script)) {
            engine.eval(reader);
        }
        engine.put("targetNode", parse(input));
        return write((ClassNode) engine.eval(
                "initializeCoreMod().veil_sodium_quad_api.transformer(targetNode)"));
    }

    private static ClassNode parse(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static Path findOne(Path directory, String pattern) throws IOException {
        try (var stream = Files.newDirectoryStream(directory, pattern)) {
            var matches = new ArrayList<Path>();
            stream.forEach(matches::add);
            if (matches.size() != 1) throw new IOException("expected one " + pattern + " in " + directory + ", found " + matches);
            return matches.get(0);
        }
    }

    private static byte[] readNestedClass(Path outer, String nestedPrefix, String className) throws IOException {
        byte[] nestedJar;
        try (ZipFile zip = new ZipFile(outer.toFile())) {
            ZipEntry nested = zip.stream().filter(entry -> entry.getName().startsWith(nestedPrefix)
                    && entry.getName().endsWith(".jar")).findFirst().orElseThrow(() ->
                    new IOException("missing nested jar " + nestedPrefix + " in " + outer));
            try (InputStream input = zip.getInputStream(nested)) {
                nestedJar = input.readAllBytes();
            }
        }
        try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(nestedJar))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().equals(className)) return zip.readAllBytes();
            }
        }
        throw new IOException("missing " + className + " in nested jar from " + outer);
    }

    private static void check(String message, boolean condition) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
