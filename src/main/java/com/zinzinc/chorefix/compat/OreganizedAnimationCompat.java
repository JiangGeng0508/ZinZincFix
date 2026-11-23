package com.zinzinc.chorefix.compat;

import com.zinzinc.chorefix.ZinZincFix;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Uses Oreganized's own synchronized push state, including for remote players. */
@EventBusSubscriber(modid = ZinZincFix.MODID, value = Dist.CLIENT)
public final class OreganizedAnimationCompat {
    private static Method pushing;
    private static Class<?> legacyHolder;
    private static Method legacyProgress;
    private static boolean initialized;
    private static boolean failed;

    private OreganizedAnimationCompat() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(OreganizedAnimationCompat::registerPunchy);
    }

    public static void initialize() {
        if (initialized) return;
        initialized = true;
        try {
            pushing = Class.forName("galena.oreganized.plumbum.world.block.PushableBlockEntity")
                    .getMethod("isPushing", Entity.class);
        } catch (ClassNotFoundException absent) {
            try {
                legacyHolder = Class.forName("galena.oreganized.world.IDoorProgressHolder");
                legacyProgress = legacyHolder.getMethod("oreganised$getOpeningProgress");
            } catch (ClassNotFoundException alsoAbsent) {
                // Oreganized is optional.
            } catch (ReflectiveOperationException ex) {
                reportFailure(ex);
            }
        } catch (ReflectiveOperationException ex) {
            reportFailure(ex);
        }
    }

    public static boolean isPushing(Entity entity) {
        if (!(entity instanceof Player)) return false;
        initialize();
        if (failed) return false;
        try {
            if (pushing != null) return (boolean) pushing.invoke(null, entity);
            return legacyHolder != null && legacyHolder.isInstance(entity)
                    && (int) legacyProgress.invoke(entity) > 0;
        } catch (ReflectiveOperationException ex) {
            reportFailure(ex);
            return false;
        }
    }

    public static boolean isPushing(UUID uuid) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && isPushing(minecraft.level.getPlayerByUUID(uuid));
    }

    public static boolean isLocalPlayerPushing() {
        return isPushing(Minecraft.getInstance().player);
    }

    public static boolean isUnchangedPushableUpdate(BlockState oldState, BlockState newState) {
        if (oldState == null || oldState != newState) return false;
        String name = newState.getBlock().getClass().getName();
        return name.equals("galena.oreganized.plumbum.world.block.LeadDoorBlock")
                || name.equals("galena.oreganized.plumbum.world.block.LeadTrapdoorBlock")
                || name.equals("galena.oreganized.plumbum.world.block.SturdyLeverBlock")
                || name.equals("galena.oreganized.content.block.LeadDoorBlock")
                || name.equals("galena.oreganized.content.block.LeadTrapdoorBlock");
    }

    public static void registerPunchy() {
        initialize();
        if (pushing == null && legacyProgress == null) return;
        try {
            Class<?> api = Class.forName("punchy.api.PunchyApi");
            BooleanSupplier active = OreganizedAnimationCompat::isLocalPlayerPushing;
            // Oreganized renders the pushing hands through RenderHandEvent itself.
            // Hide Punchy's skin, sleeves, armour and held-item pass for that duration.
            api.getMethod("hideArms", String.class, BooleanSupplier.class)
                    .invoke(null, ZinZincFix.MODID, active);
            api.getMethod("hideArmorOnArms", String.class, BooleanSupplier.class)
                    .invoke(null, ZinZincFix.MODID, active);
            api.getMethod("hideHands", String.class, BooleanSupplier.class)
                    .invoke(null, ZinZincFix.MODID, active);
        } catch (ClassNotFoundException absent) {
            // Punchy is optional.
        } catch (ReflectiveOperationException ex) {
            ZinZincFix.LOGGER.warn("Could not register Oreganized pushing compatibility with Punchy", ex);
        }
    }

    public static void applyPushingArms(UUID uuid, Function<String, ModelPart> parts) {
        if (!isPushing(uuid)) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.getUUID().equals(uuid)
                && minecraft.options.getCameraType().isFirstPerson()) return;
        poseArm(parts.apply("right_arm"), true);
        poseArm(parts.apply("left_arm"), false);
    }

    private static void poseArm(ModelPart arm, boolean right) {
        if (arm == null) return;
        arm.xRot = -1.0F;
        arm.yRot = right ? -0.1F : 0.2F;
        arm.zRot = 0.0F;
    }

    private static void reportFailure(Exception ex) {
        if (!failed) ZinZincFix.LOGGER.warn("Could not read Oreganized's pushing state", ex);
        failed = true;
    }
}
