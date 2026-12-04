// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.voxysmoke;

import com.zinzinc.chorefix.compat.VoxyRequestBatches;
import java.io.Reader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipFile;
import javax.script.ScriptEngine;
import me.cortex.voxy.client.core.rendering.hierachical.NodeManager;
import org.lwjgl.system.MemoryUtil;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import org.openjdk.nashorn.api.scripting.NashornScriptEngineFactory;

public final class BatchCheck implements Opcodes {
    private static final String ROOT = "me/cortex/voxy/client/core/rendering/hierachical/";
    private static final String ASYNC = ROOT + "AsyncNodeManager";
    private static final String QUEUE = ROOT + "NodeBatchQueue";
    private static final String HELPER = "com/zinzinc/chorefix/compat/VoxyRequestBatches";
    private static ZipFile jar;
    private static Path script;
    private static int checks;

    public static void main(String[] args) throws Exception {
        script = Path.of(args[0], "src/main/resources/coremods/voxy_request_batches.js");
        try (var paths = Files.newDirectoryStream(Path.of(args[1]), "voxy-*.jar")) {
            var found = new ArrayList<Path>();
            paths.forEach(found::add);
            if (found.size() != 1) throw new IllegalStateException("Expected one Voxy JAR: " + found);
            jar = new ZipFile(found.getFirst().toFile());
        }
        try (var originalJar = jar) {
            byte[] original = read(ASYNC);
            if (args.length == 3) {
                prepareLaunch(original, Path.of(args[2]));
                return;
            }
            byte[] normalized = write(parse(original));
            check("flag off preserves original class", Arrays.equals(normalized, transform(original, false)));
            byte[] patched = transform(original, true);
            check("one count validation call", helperCalls(parse(patched)) == 1);
            check("transform is idempotent", Arrays.equals(patched, transform(patched, true)));
            check("only three instructions added", run(parse(patched)).instructions.size() == run(parse(original)).instructions.size() + 3);
            check("exception handlers preserved", run(parse(patched)).tryCatchBlocks.size() == run(parse(original)).tryCatchBlocks.size());
            ClassNode unsupported = parse(original);
            boolean headerSeen = false;
            for (var insn : run(unsupported).instructions) {
                if (insn instanceof MethodInsnNode call && call.name.equals("memGetInt")) headerSeen = true;
                if (headerSeen && insn instanceof FieldInsnNode field && field.name.equals("size")) {
                    field.name = "changedSize";
                    break;
                }
            }
            byte[] changed = write(unsupported);
            check("changed layout remains untouched", Arrays.equals(changed, transform(changed, true)));
            check("missing header read remains untouched", Arrays.equals(write(emptyRun()), transform(write(emptyRun()), true)));
            String shader = new String(jar.getInputStream(jar.getEntry("assets/voxy/shaders/lod/hierarchical/traversal_dev.comp")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            check("installed shader retries expired requests", shader.contains("requestAge >= 96u") && shader.contains("if (!hasRequested(node) || retryExpiredRequest)"));

            try (var baseline = new Fixture(original)) {
                baseline.enqueue(16, -1, 123L);
                expectFailure("original negative header reproduces crash", IllegalStateException.class, baseline::process);
                baseline.assertEmpty();
            }
            try (var baseline = new Fixture(original)) {
                baseline.enqueue(16, 2, 123L);
                expectFailure("original oversized header reproduces crash", IllegalStateException.class, baseline::process);
                baseline.assertEmpty();
            }
            try (var fixed = new Fixture(patched)) {
                fixed.enqueue(16, -1, 111L);
                fixed.enqueue(24, 3, 222L, 333L);
                fixed.enqueue(16, Integer.MAX_VALUE, 444L);
                fixed.enqueue(24, 2, 0L, -1L);
                check("bad and good batches all finish", fixed.process() == 4);
                check("whole bad payloads discarded; valid positions unchanged", fixed.manager.requests.equals(List.of(0L, -1L)));
                fixed.assertEmpty();
                fixed.enqueue(16, 1, 111L);
                check("later retried request succeeds", fixed.process() == 1);
                check("later request reaches manager", fixed.manager.requests.equals(List.of(0L, -1L, 111L)));
                fixed.assertEmpty();
            }
            for (byte[] input : List.of(original, patched)) {
                try (var f = new Fixture(input)) {
                    f.enqueue(32, 2, 0x12345678ABCDEF01L, Long.MIN_VALUE, 999L);
                    check("valid count does not consume padding", f.process() == 1);
                    check("payload ordering and signed words preserved", f.manager.requests.equals(List.of(0x12345678ABCDEF01L, Long.MIN_VALUE)));
                    f.enqueue(8, 0);
                    check("empty valid batch finishes", f.process() == 1);
                    f.assertEmpty();
                    f.manager.failurePosition = 71L;
                    f.enqueue(16, 1, 71L);
                    expectFailure("downstream exceptions still propagate", IllegalArgumentException.class, f::process);
                    f.assertEmpty();
                }
            }
            try (var f = new Fixture(patched)) {
                for (int i = 0; i < 70; i++) f.enqueue(16, 1, i);
                check("original 64-batch work limit retained", f.process() == 64);
                check("unprocessed batches remain owned", f.stat("entries") == 6 && f.stat("nativeBytes") == 96);
                check("next work cycle drains remaining batches", f.process() == 6);
                check("all normal requests processed exactly once", f.manager.requests.size() == 70 && new HashSet<>(f.manager.requests).size() == 70);
                f.assertEmpty();
                f.enqueue(4, 1);
                expectFailure("undersized allocation still fails original guard", IllegalStateException.class, f::process);
                f.assertEmpty();
            }
            for (int count : new int[]{0, 1, 37, Integer.MAX_VALUE}) {
                check("valid boundary count " + count, VoxyRequestBatches.validatedCount(count, 8L + count * 8L) == count);
            }
            System.out.println("VOXY BATCH PASS: " + checks + " checks; original crash reproduced; patched native queues recover");
        }
    }

    private static void prepareLaunch(byte[] original, Path output) throws Exception {
        ClassNode fixture = parse(requestFixture(original));
        MethodNode loop = fixture.methods.stream().filter(m -> m.name.equals("processRequests")).findFirst().orElseThrow();
        loop.name = "run"; loop.desc = "()V";
        loop.instructions.insertBefore(loop.instructions.getLast(), new InsnNode(POP));
        loop.instructions.set(loop.instructions.getLast(), new InsnNode(RETURN));
        Path target = output.resolve(ASYNC + ".class");
        Files.createDirectories(target.getParent());
        Files.write(target, write(fixture));
        for (String name : List.of(QUEUE, QUEUE + "$Batch", QUEUE + "$Stats",
                "me/cortex/voxy/common/util/MemoryBuffer", "me/cortex/voxy/common/util/UnsafeUtil",
                "me/cortex/voxy/common/util/TrackedObject", "me/cortex/voxy/common/util/TrackedObject$Ref",
                "me/cortex/voxy/common/util/TrackedObject$TrackedObjectObject",
                "me/cortex/voxy/common/util/GlobalCleaner", "me/cortex/voxy/common/Logger")) {
            Path path = output.resolve(name + ".class");
            Files.createDirectories(path.getParent()); Files.write(path, read(name));
        }
        String shader = "assets/voxy/shaders/lod/hierarchical/traversal_dev.comp";
        Path path = output.resolve(shader); Files.createDirectories(path.getParent());
        Files.write(path, jar.getInputStream(jar.getEntry(shader)).readAllBytes());
    }

    private static byte[] transform(byte[] input, boolean enabled) throws Exception {
        System.setProperty("zinzincfix.compat.voxyRequestBatches", Boolean.toString(enabled));
        System.setProperty("coremod.zinzincfix.compat.voxyRequestBatches", "zinzincfix.compat.voxyRequestBatches");
        ScriptEngine engine = new NashornScriptEngineFactory().getScriptEngine(new String[]{"--language=es6"});
        try (Reader reader = Files.newBufferedReader(script)) { engine.eval(reader); }
        ClassNode node = parse(input);
        engine.put("targetMethod", run(node));
        engine.eval("initializeCoreMod().voxy_request_batches.transformer(targetMethod)");
        return write(node);
    }

    /** Copy the real request loop, including its finally handlers, without constructing OpenGL state. */
    private static byte[] requestFixture(byte[] input) {
        MethodNode source = run(parse(input));
        FieldInsnNode queue = null;
        for (var insn : source.instructions) {
            if (insn instanceof FieldInsnNode field && field.name.equals("requestBatchQueue")) { queue = field; break; }
        }
        if (queue == null) throw new AssertionError("request queue read not found");
        var exit = (JumpInsnNode) previousCode(previousCode(queue));
        if (exit.getOpcode() != IF_ICMPGE) throw new AssertionError("request loop limit changed");
        AbstractInsnNode start = exit;
        for (int i = 0; i < 4; i++) start = previousCode(start);
        if (start.getOpcode() != ICONST_0) throw new AssertionError("request loop start changed");
        var included = new HashSet<LabelNode>();
        var labels = new HashMap<LabelNode, LabelNode>();
        for (var insn : source.instructions) if (insn instanceof LabelNode label) labels.put(label, new LabelNode());
        ClassNode fixture = new ClassNode();
        fixture.version = V21; fixture.access = ACC_PUBLIC; fixture.name = ASYNC; fixture.superName = "java/lang/Object";
        fixture.fields.add(new FieldNode(ACC_PUBLIC, "requestBatchQueue", "L" + QUEUE + ";", null, null));
        fixture.fields.add(new FieldNode(ACC_PUBLIC, "manager", "L" + ROOT + "NodeManager;", null, null));
        MethodNode constructor = new MethodNode(ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.instructions.add(new VarInsnNode(ALOAD, 0));
        constructor.instructions.add(new MethodInsnNode(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false));
        constructor.instructions.add(new InsnNode(RETURN));
        fixture.methods.add(constructor);
        MethodNode loop = new MethodNode(ACC_PUBLIC, "processRequests", "()I", null, null);
        loop.instructions.add(new InsnNode(ICONST_0));
        loop.instructions.add(new VarInsnNode(ISTORE, 1));
        for (var insn = start; insn != exit.label; insn = insn.getNext()) {
            if (insn == null) throw new AssertionError("request loop end missing");
            if (insn instanceof LabelNode label) included.add(label);
            if (!(insn instanceof FrameNode)) loop.instructions.add(insn.clone(labels));
        }
        included.add(exit.label);
        loop.instructions.add(labels.get(exit.label));
        loop.instructions.add(new VarInsnNode(ILOAD, 1));
        loop.instructions.add(new InsnNode(IRETURN));
        for (var handler : source.tryCatchBlocks) {
            if (included.containsAll(List.of(handler.start, handler.end, handler.handler))) {
                loop.tryCatchBlocks.add(new TryCatchBlockNode(labels.get(handler.start), labels.get(handler.end), labels.get(handler.handler), handler.type));
            }
        }
        fixture.methods.add(loop);
        var writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        fixture.accept(writer);
        return writer.toByteArray();
    }

    private static final class Fixture implements AutoCloseable {
        final NodeManager manager = new NodeManager();
        final AtomicInteger wakeups = new AtomicInteger();
        final Object queue, instance;
        final Class<?> queueClass, batchClass, bufferClass;
        final Method process;
        final long before;

        Fixture(byte[] input) throws Exception {
            byte[] fixture = requestFixture(input);
            ClassLoader loader = new ClassLoader(BatchCheck.class.getClassLoader()) {
                @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
                    try {
                        byte[] bytes = name.equals(ASYNC.replace('/', '.')) ? fixture : read(name.replace('.', '/'));
                        return defineClass(name, bytes, 0, bytes.length);
                    } catch (Exception e) { throw new ClassNotFoundException(name, e); }
                }
            };
            queueClass = loader.loadClass(QUEUE.replace('/', '.'));
            batchClass = loader.loadClass((QUEUE + "$Batch").replace('/', '.'));
            bufferClass = loader.loadClass("me.cortex.voxy.common.util.MemoryBuffer");
            before = (long) bufferClass.getMethod("getTotalSize").invoke(null);
            var ctor = queueClass.getDeclaredConstructor(long.class, int.class, Runnable.class);
            ctor.setAccessible(true);
            queue = ctor.newInstance(65536L, 128, (Runnable) wakeups::incrementAndGet);
            Class<?> async = loader.loadClass(ASYNC.replace('/', '.'));
            instance = async.getConstructor().newInstance();
            async.getField("requestBatchQueue").set(instance, queue);
            async.getField("manager").set(instance, manager);
            process = async.getMethod("processRequests");
        }

        void enqueue(long bytes, int corruptCount, long... positions) throws Exception {
            Object source = bufferClass.getConstructor(long.class).newInstance(bytes);
            long address = bufferClass.getField("address").getLong(source);
            MemoryUtil.memSet(address, 0, bytes);
            for (int i = 0; i < positions.length; i++) {
                MemoryUtil.memPutInt(address + 8 + i * 8L, (int) (positions[i] >>> 32));
                MemoryUtil.memPutInt(address + 12 + i * 8L, (int) positions[i]);
            }
            Object batch = invoke(queueClass, queue, "reserve", new Class<?>[]{long.class}, bytes);
            try {
                boolean published = (boolean) invoke(batchClass, batch, "publish", new Class<?>[]{long.class, long.class, Integer.class},
                        address, bytes, bytes < 8 ? null : Integer.valueOf((int) ((bytes - 8) / 8)));
                check("real batch published", published);
                Object owned = invoke(batchClass, batch, "buffer", new Class<?>[0]);
                long ownedAddress = bufferClass.getField("address").getLong(owned);
                // The installed crash report proves the consumer observed an invalid
                // owned header. Inject that state after real publication, without
                // inventing a cause for the original native-memory corruption.
                MemoryUtil.memPutInt(ownedAddress, corruptCount);
            } finally { bufferClass.getMethod("free").invoke(source); }
        }

        int process() throws Exception {
            try { return (int) process.invoke(instance); }
            catch (InvocationTargetException e) {
                if (e.getCause() instanceof Exception cause) throw cause;
                throw e;
            }
        }

        long stat(String name) throws Exception {
            Object stats = invoke(queueClass, queue, "stats", new Class<?>[0]);
            return ((Number) invoke(stats.getClass(), stats, name, new Class<?>[0])).longValue();
        }

        void assertEmpty() throws Exception {
            check("all queue and native reservations released", stat("entries") == 0 && stat("queued") == 0
                    && stat("nativeBytes") == 0 && stat("reservedBytes") == 0);
            check("native memory returned", (long) bufferClass.getMethod("getTotalSize").invoke(null) == before);
        }

        @Override public void close() throws Exception { invoke(queueClass, queue, "close", new Class<?>[0]); }
    }

    private static Object invoke(Class<?> type, Object target, String name, Class<?>[] params, Object... args) throws Exception {
        Method method = type.getDeclaredMethod(name, params); method.setAccessible(true);
        return method.invoke(target, args);
    }

    private static AbstractInsnNode previousCode(AbstractInsnNode insn) {
        do { insn = insn.getPrevious(); } while (insn != null && insn.getOpcode() < 0);
        return insn;
    }

    private static ClassNode emptyRun() {
        ClassNode node = new ClassNode(); node.version = V21; node.access = ACC_PUBLIC;
        node.name = ASYNC; node.superName = "java/lang/Object";
        MethodNode method = new MethodNode(ACC_PRIVATE, "run", "()V", null, null);
        method.instructions.add(new InsnNode(RETURN)); node.methods.add(method); return node;
    }

    private static int helperCalls(ClassNode node) {
        int count = 0;
        for (var insn : run(node).instructions) if (insn instanceof MethodInsnNode call && call.owner.equals(HELPER)) count++;
        return count;
    }

    private static MethodNode run(ClassNode node) {
        return node.methods.stream().filter(m -> m.name.equals("run") && m.desc.equals("()V")).findFirst().orElseThrow();
    }

    private static ClassNode parse(byte[] input) { ClassNode node = new ClassNode(); new ClassReader(input).accept(node, 0); return node; }
    private static byte[] write(ClassNode node) { ClassWriter writer = new ClassWriter(0); node.accept(writer); return writer.toByteArray(); }
    private static byte[] read(String name) throws Exception {
        var entry = jar.getEntry(name + ".class");
        if (entry == null) throw new ClassNotFoundException(name);
        return jar.getInputStream(entry).readAllBytes();
    }
    private interface Action { int run() throws Exception; }
    private static void expectFailure(String label, Class<? extends Exception> expected, Action action) throws Exception {
        try { action.run(); } catch (Exception e) { check(label, expected.isInstance(e)); return; }
        throw new AssertionError(label + ": no failure");
    }
    private static void check(String label, boolean passed) { if (!passed) throw new AssertionError(label); checks++; }
}
