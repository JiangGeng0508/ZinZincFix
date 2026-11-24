// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.configsmoke;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;

import static com.zinzinc.configsmoke.ClientChecks.*;

final class ParticularChecks {
    static SoundInstance sound(SoundSource source, boolean relative) {
        return new SimpleSoundInstance(ResourceLocation.parse("minecraft:music.menu"), source,
                1, 1, RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, relative);
    }

    static List<?> shakes(Class<?> type) throws Exception {
        return (List<?>) field(type, "SHAKES").get(null);
    }

    static void onSound(Class<?> type, SoundInstance sound) throws Exception {
        type.getMethod("onSound", SoundInstance.class).invoke(null, sound);
    }

    static void update(Class<?> type) throws Exception {
        type.getMethod("update", Vec3.class, float.class).invoke(null, Vec3.ZERO, 0.5f);
    }

    static void unloaded() throws Exception {
        check(!particularSpec().isLoaded(), "Expected unloaded Particular config");
        Class<?> patched = target(SHAKE), original = new OriginalLoader().loadClass(SHAKE);
        for (SoundSource source : List.of(SoundSource.MUSIC, SoundSource.RECORDS, SoundSource.MASTER)) {
            for (boolean relative : new boolean[]{true, false}) {
                SoundInstance sound = sound(source, relative);
                try {
                    onSound(original, sound);
                    throw new AssertionError("Original Particular did not reproduce unloaded config failure");
                } catch (InvocationTargetException expected) {
                    check(expected.getCause() instanceof IllegalStateException
                            && expected.getCause().getMessage().contains("before config is loaded"), "Unexpected Particular baseline failure");
                }
                field(patched, "yawOffset").setFloat(null, 1);
                field(patched, "pitchOffset").setFloat(null, 2);
                onSound(patched, sound);
                update(patched);
                check(shakes(patched).isEmpty(), "Unloaded config retained shakes");
                check(field(patched, "yawOffset").getFloat(null) == 0
                        && field(patched, "pitchOffset").getFloat(null) == 0, "Unloaded config retained camera offset");
            }
        }
        check(!particularSpec().isLoaded(), "Guard loaded Particular config itself");
    }

    @SuppressWarnings("unchecked")
    static void loaded() throws Exception {
        check(particularSpec().isLoaded(), "Particular config failed to load");
        Object common = target("com.leclowndu93150.particular.ParticularConfig").getField("COMMON").get(null);
        var enabled = (ModConfigSpec.BooleanValue) common.getClass().getField("screenShake").get(common);
        var sounds = (ModConfigSpec.ConfigValue<List<? extends String>>) common.getClass().getField("screenShakeSounds").get(common);
        var intensity = (ModConfigSpec.DoubleValue) common.getClass().getField("screenShakeIntensity").get(common);
        boolean savedEnabled = enabled.get();
        var savedSounds = sounds.get();
        double savedIntensity = intensity.get();
        Class<?> patched = target(SHAKE), original = new OriginalLoader().loadClass(SHAKE);
        try {
            sounds.set(List.of("minecraft:music.menu|0.8|12|16"));
            for (boolean active : new boolean[]{false, true}) for (boolean relative : new boolean[]{true, false}) {
                enabled.set(active);
                for (Class<?> type : List.of(original, patched)) {
                    type.getMethod("clear").invoke(null);
                    onSound(type, sound(SoundSource.MUSIC, relative));
                    check(shakes(type).size() == (active && !relative ? 1 : 0), "Loaded shake filtering changed");
                    for (Object shake : shakes(type)) {
                        // Fix only random phases so the original camera math can be compared exactly.
                        field(shake.getClass(), "yawPhase").setFloat(shake, 0.2f);
                        field(shake.getClass(), "pitchPhase").setFloat(shake, 0.4f);
                        field(shake.getClass(), "age").setInt(shake, 2);
                    }
                }
                for (double multiplier : new double[]{0, 0.5, 3}) {
                    intensity.set(multiplier);
                    update(original);
                    update(patched);
                    for (String offset : List.of("yawOffset", "pitchOffset")) {
                        check(field(original, offset).getFloat(null) == field(patched, offset).getFloat(null),
                                "Loaded Particular camera math changed: " + offset);
                    }
                }
            }
            // Both types currently contain a real shake. An unloaded update must clear it.
            var spec = particularSpec();
            Object attachment = field(ModConfigSpec.class, "loadedConfig").get(spec);
            try {
                spec.acceptConfig(null);
                try {
                    update(original);
                    throw new AssertionError("Original update did not fail after unloading");
                } catch (InvocationTargetException expected) {
                    check(expected.getCause() instanceof IllegalStateException, "Unexpected unloaded update failure");
                }
                update(patched);
                check(shakes(patched).isEmpty(), "Unloaded update retained active effects");
                unloaded();
            } finally { spec.acceptConfig((IConfigSpec.ILoadedConfig) attachment); }
            onSound(patched, sound(SoundSource.MASTER, false));
            check(shakes(patched).size() == 1, "Particular did not resume after reattachment");
            // A configuration change after loading must not be shadowed by cached defaults.
            sounds.set(List.of());
            patched.getMethod("clear").invoke(null);
            onSound(patched, sound(SoundSource.MASTER, false));
            check(shakes(patched).isEmpty(), "Particular cached stale sound settings");
        } finally {
            enabled.set(savedEnabled);
            sounds.set(savedSounds);
            intensity.set(savedIntensity);
            patched.getMethod("clear").invoke(null);
        }
    }
}
