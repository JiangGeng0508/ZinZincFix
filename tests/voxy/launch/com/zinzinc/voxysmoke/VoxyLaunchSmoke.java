// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.voxysmoke;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import me.cortex.voxy.client.core.rendering.hierachical.NodeManager;
import net.neoforged.fml.common.Mod;
import org.lwjgl.system.MemoryUtil;

@Mod("voxy_smoke")
public final class VoxyLaunchSmoke {
    private static int checks;

    public VoxyLaunchSmoke() {
        String mode = System.getProperty("voxySmoke.mode");
        try {
            boolean enabled = mode.equals("patched");
            check("production plugin flag", Boolean.getBoolean("zinzincfix.compat.voxyRequestBatches") == enabled);
            if (!mode.equals("absent")) exercise(enabled);
            System.out.println("VOXY LAUNCH PASS: " + mode + ", " + checks + " checks through NeoForge coremod pipeline");
            Runtime.getRuntime().halt(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            Runtime.getRuntime().halt(1);
        }
    }

    private static void exercise(boolean enabled) throws Exception {
        String root = "me.cortex.voxy.client.core.rendering.hierachical.";
        Class<?> queueClass = Class.forName(root + "NodeBatchQueue");
        Class<?> batchClass = Class.forName(root + "NodeBatchQueue$Batch");
        Class<?> bufferClass = Class.forName("me.cortex.voxy.common.util.MemoryBuffer");
        var constructor = queueClass.getDeclaredConstructor(long.class, int.class, Runnable.class);
        constructor.setAccessible(true);
        Object queue = constructor.newInstance(1024L, 8, (Runnable) () -> {});
        Object source = bufferClass.getConstructor(long.class).newInstance(16L);
        long sourceAddress = bufferClass.getField("address").getLong(source);
        Class<?> asyncClass = Class.forName(root + "AsyncNodeManager");
        Object instance = asyncClass.getConstructor().newInstance();
        var manager = new NodeManager();
        asyncClass.getField("manager").set(instance, manager);
        asyncClass.getField("requestBatchQueue").set(instance, queue);
        Method run = asyncClass.getMethod("run");
        try {
            MemoryUtil.memSet(sourceAddress, 0, 16L);
            MemoryUtil.memPutInt(sourceAddress + 12, 123);
            Object batch = invoke(queueClass, queue, "reserve", new Class<?>[]{long.class}, 16L);
            check("published original queue batch", (boolean) invoke(batchClass, batch, "publish",
                    new Class<?>[]{long.class, long.class, Integer.class}, sourceAddress, 16L, 1));
            Object owned = invoke(batchClass, batch, "buffer", new Class<?>[0]);
            MemoryUtil.memPutInt(bufferClass.getField("address").getLong(owned), -1);
            try {
                run.invoke(instance);
                check("patched malformed batch recovers", enabled);
            } catch (InvocationTargetException failure) {
                check("disabled patch retains original failure", !enabled && failure.getCause() instanceof IllegalStateException);
            }
            check("bad payload is never processed", manager.requests.isEmpty());
            Object stats = invoke(queueClass, queue, "stats", new Class<?>[0]);
            check("batch native allocation released", ((Number) invoke(stats.getClass(), stats, "nativeBytes", new Class<?>[0])).longValue() == 0);
            batch = invoke(queueClass, queue, "reserve", new Class<?>[]{long.class}, 16L);
            invoke(batchClass, batch, "publish", new Class<?>[]{long.class, long.class, Integer.class}, sourceAddress, 16L, 1);
            run.invoke(instance);
            check("subsequent normal request succeeds", manager.requests.equals(List.of(123L)));
        } finally {
            invoke(queueClass, queue, "close", new Class<?>[0]);
            bufferClass.getMethod("free").invoke(source);
        }
    }

    private static Object invoke(Class<?> type, Object target, String name, Class<?>[] params, Object... args) throws Exception {
        Method method = type.getDeclaredMethod(name, params); method.setAccessible(true); return method.invoke(target, args);
    }
    private static void check(String label, boolean passed) { if (!passed) throw new AssertionError(label); checks++; }
}
