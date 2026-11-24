// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.prelaunch;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

final class CslPatcher {
    private static final String SERVICE = "customskinloader/bootstrap/forge/v2/TransformationService";
    private static final String GUARD = "com/zinzinc/chorefix/bootstrap/CslStartupGuard";

    private CslPatcher() {}

    static boolean patch(Path instance, Path file) throws Exception {
        byte[] output;
        try (var jar = new ZipFile(file.toFile())) {
            var entry = jar.getEntry(SERVICE + ".class");
            if (entry == null) return false;
            var node = new ClassNode();
            try (var input = jar.getInputStream(entry)) { new ClassReader(input).accept(node, 0); }
            var method = node.methods.stream().filter(it -> it.name.equals("transformers")
                    && it.desc.equals("()Ljava/util/List;")).findFirst().orElse(null);
            if (method == null) throw new IllegalStateException("Unsupported CustomSkinLoader bootstrap in " + file);
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && call.owner.equals(GUARD)) return false;
            }
            // Signed upstream archives cannot be edited without invalidating signatures.
            if (jar.stream().anyMatch(it -> it.getName().matches("META-INF/[^/]+\\.(SF|RSA|DSA|EC)")))
                throw new IllegalStateException("Signed CustomSkinLoader bootstrap cannot be patched: " + file);
            LabelNode resume = new LabelNode();
            InsnList prefix = new InsnList();
            prefix.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD, "hasNeoForgeErrors", "()Z", false));
            prefix.add(new JumpInsnNode(Opcodes.IFEQ, resume));
            prefix.add(new FieldInsnNode(Opcodes.GETSTATIC, SERVICE, "LOGGER", "Lorg/apache/logging/log4j/Logger;"));
            prefix.add(new LdcInsnNode("ZinZincFix: NeoForge dependency loading failed; leaving vanilla classes intact so its error screen can open"));
            prefix.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "org/apache/logging/log4j/Logger", "warn", "(Ljava/lang/String;)V", true));
            prefix.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/util/Collections", "emptyList", "()Ljava/util/List;", false));
            prefix.add(new InsnNode(Opcodes.ARETURN));
            prefix.add(resume);
            // Entry locals are unchanged. Preserve all original stack frames;
            // the only new branch resumes with the original empty operand stack.
            prefix.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            method.instructions.insert(prefix);
            var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            byte[] patched = writer.toByteArray();
            var bytes = new ByteArrayOutputStream();
            try (var zip = new ZipOutputStream(bytes)) {
                for (var original : java.util.Collections.list(jar.entries())) {
                    if (original.getName().equals(GUARD + ".class")) continue;
                    var copy = new ZipEntry(original.getName());
                    copy.setTime(original.getTime());
                    zip.putNextEntry(copy);
                    if (original.getName().equals(SERVICE + ".class")) zip.write(patched);
                    else if (!original.isDirectory()) try (var input = jar.getInputStream(original)) { input.transferTo(zip); }
                    zip.closeEntry();
                }
                zip.putNextEntry(new ZipEntry(GUARD + ".class"));
                try (var input = CslPatcher.class.getClassLoader().getResourceAsStream(GUARD + ".class")) {
                    if (input == null) throw new IllegalStateException("Bootstrap guard missing from prelaunch tool");
                    input.transferTo(zip);
                }
                zip.closeEntry();
            }
            output = bytes.toByteArray();
        }
        Prelaunch.backup(instance, file);
        Prelaunch.replace(file, output);
        System.out.println("Patched CustomSkinLoader early dependency-failure guard: " + file);
        return true;
    }
}
