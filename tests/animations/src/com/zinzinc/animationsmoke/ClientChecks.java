// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.animationsmoke;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ClientChecks {
    public static boolean countHands;
    public static int nativeHands;
    private static final boolean PATCHED = !Boolean.getBoolean("animationSmoke.baseline");
    private static int checks;

    static void run() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (isPresent("com.alrex.parcool.api.unstable.animation.ParCoolAnimationInfoEvent")
                && isPresent("com.alrex.parcool.client.animation.impl.FastRunningAnimator")) {
            Class<?> animationInfoClass = Class.forName("com.alrex.parcool.api.unstable.animation.ParCoolAnimationInfoEvent");
            Class<?> animatorClass = Class.forName("com.alrex.parcool.client.animation.impl.FastRunningAnimator");
            Class<?> animatorBaseClass = Class.forName("com.alrex.parcool.client.animation.Animator");
            Object fastRunInfo = animationInfoClass.getConstructor(AbstractClientPlayer.class, animatorBaseClass)
                    .newInstance(mc.player, animatorClass.getConstructor().newInstance());
            NeoForge.EVENT_BUS.post((Event) fastRunInfo);
            Object fastRunOption = animationInfoClass.getMethod("getOption").invoke(fastRunInfo);
            Class<?> animationPartClass = Class.forName("com.alrex.parcool.api.unstable.animation.AnimationPart");
            Method isCanceled = fastRunOption.getClass().getMethod("isCanceled", animationPartClass);
            Object leftArm = animationPartClass.getField("LEFT_ARM").get(null);
            Object rightArm = animationPartClass.getField("RIGHT_ARM").get(null);
            Object leftLeg = animationPartClass.getField("LEFT_LEG").get(null);
            Object rightLeg = animationPartClass.getField("RIGHT_LEG").get(null);
            check((boolean) isCanceled.invoke(fastRunOption, leftArm) == PATCHED,
                    "ParCool fast run leaves the left arm to Punchy");
            check((boolean) isCanceled.invoke(fastRunOption, rightArm) == PATCHED,
                    "ParCool fast run leaves the right arm to Punchy");
            check(!(boolean) isCanceled.invoke(fastRunOption, leftLeg),
                    "ParCool fast run keeps its leg animation");
            check(!(boolean) isCanceled.invoke(fastRunOption, rightLeg),
                    "ParCool fast run keeps its other leg animation");
            checkParCoolHandRendering(mc, animatorBaseClass);
            ParCoolFastRunChecks.run(mc, PATCHED);
            ParCoolRollChecks.run(mc, PATCHED);
        }
        Class<?> fwa = Class.forName("fr.madu59.fwa.FancyWorldAnimationsClient");
        Method update = fwa.getMethod("onBlockUpdate", BlockPos.class, BlockState.class, BlockState.class);
        var animationsField = fwa.getDeclaredField("animations");
        animationsField.setAccessible(true);
        Object animations = animationsField.get(null);
        Method getAt = animations.getClass().getMethod("getAt", BlockPos.class);
        int blockCount = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!block.getClass().getName().startsWith("galena.oreganized.plumbum.world.block.")) continue;
            if (!(block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof LeverBlock)) continue;
            blockCount++;
            var property = block instanceof LeverBlock ? BlockStateProperties.POWERED : BlockStateProperties.OPEN;
            BlockState closed = block.defaultBlockState().setValue(property, false);
            BlockState open = closed.setValue(property, true);
            BlockPos pos = mc.player.blockPosition().offset(blockCount, 1, 0);
            mc.level.setBlock(pos, closed, 2);
            update.invoke(null, pos, closed, open);
            Object opening = getAt.invoke(animations, pos);
            check(opening != null, "opening animation created for " + block);
            for (int i = 0; i < 20; i++) update.invoke(null, pos, open, open);
            check((getAt.invoke(animations, pos) == opening) == PATCHED,
                    "unchanged pressure updates preserve animation for " + block);
            update.invoke(null, pos, open, closed);
            Object closing = getAt.invoke(animations, pos);
            check(closing != null && closing != opening, "closing/reversal remains animated for " + block);
            update.invoke(null, pos, closed, Blocks.AIR.defaultBlockState());
            check(getAt.invoke(animations, pos) == null, "block removal clears animation for " + block);
        }
        check(blockCount == 3, "tested lead door, trapdoor and sturdy lever");

        BlockPos normal = mc.player.blockPosition().offset(0, 1, 2);
        BlockState closed = Blocks.OAK_TRAPDOOR.defaultBlockState();
        BlockState open = closed.setValue(BlockStateProperties.OPEN, true);
        update.invoke(null, normal, closed, open);
        check(getAt.invoke(animations, normal) != null, "vanilla trapdoor still animates");
        update.invoke(null, normal, open, open);
        check(getAt.invoke(animations, normal) == null, "unrelated FWA behavior is unchanged");

        var attachmentField = Class.forName("galena.oreganized.plumbum.index.PlumbumAttachmentTypes")
                .getField("LAST_PUSH_TIME");
        Object holder = attachmentField.get(null);
        @SuppressWarnings("unchecked")
        AttachmentType<Long> pushTime = (AttachmentType<Long>) holder.getClass().getMethod("get").invoke(holder);
        Method nativePushing = Class.forName("galena.oreganized.plumbum.world.block.PushableBlockEntity")
                .getMethod("isPushing", Entity.class);
        Method armsTaken = Class.forName("strm.touchnmotion.compat.BodyClaims").getMethod("arms", UUID.class);
        Method hidden = Class.forName("punchy.client.api.ApiRegistry").getMethod("armsHidden");
        Method armorHidden = Class.forName("punchy.client.api.ApiRegistry").getMethod("armorOnArmsByAnotherMod");
        Method handsLeftToMinecraft = Class.forName("punchy.client.api.ApiRegistry")
                .getMethod("bothHandsLeftToMinecraft", Object.class);
        Method handOwner = Class.forName("punchy.api.PunchyApi").getMethod("handOwner", boolean.class);
        mc.player.setData(pushTime, mc.level.getGameTime() - 2);
        check(!(boolean) nativePushing.invoke(null, mc.player), "native push state expired");
        check(!(boolean) hidden.invoke(null), "Punchy arms visible while idle");
        check((boolean) handsLeftToMinecraft.invoke(null, Items.FISHING_ROD.getDefaultInstance()) == PATCHED,
                "Punchy leaves fishing rods and both hands to vanilla");

        // Exercise the original pressure/tick/interaction path rather than setting an
        // independent compatibility flag. This emits FWA's real ClientLevel updates.
        Block lever = BuiltInRegistries.BLOCK.stream().filter(block -> block.getClass().getName()
                .equals("galena.oreganized.plumbum.world.block.SturdyLeverBlock")).findFirst().orElseThrow();
        BlockPos leverPos = mc.player.blockPosition().offset(0, 1, 1);
        mc.level.setBlock(leverPos, lever.defaultBlockState(), 2);
        var pushable = mc.level.getBlockEntity(leverPos);
        check(pushable != null, "original pushable block entity created");
        Method use = pushable.getClass().getMethod("use", BlockState.class, Level.class, BlockPos.class, Player.class);
        Method tick = pushable.getClass().getMethod("tick", Level.class, BlockPos.class, BlockState.class);
        mc.player.swinging = false;
        for (int i = 0; i < 17; i++) {
            BlockState state = mc.level.getBlockState(leverPos);
            use.invoke(pushable, state, mc.level, leverPos, mc.player);
            tick.invoke(pushable, mc.level, leverPos, mc.level.getBlockState(leverPos));
        }
        check(mc.level.getBlockState(leverPos).getValue(BlockStateProperties.POWERED), "native sustained push activates lever");
        check((getAt.invoke(animations, leverPos) != null) == PATCHED, "native pressure updates retain the triggered animation");
        check((boolean) nativePushing.invoke(null, mc.player), "native push state active");
        check(!(boolean) armsTaken.invoke(null, mc.player.getUUID()), "pushing does not reserve arms against TNM");
        check((boolean) hidden.invoke(null) == PATCHED, "Punchy skin and sleeves hidden while pushing");
        check((boolean) armorHidden.invoke(null) == PATCHED, "Punchy arm armour hidden while pushing");
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        for (boolean main : new boolean[] {true, false}) {
            check("hidden".equals(handOwner.invoke(null, main)) == PATCHED, "Punchy hand ownership " + main);
        }
        Method render = Class.forName("galena.oreganized.plumbum.client.render.PushingRenderer")
                .getDeclaredMethod("renderHand", RenderHandEvent.class);
        render.setAccessible(true);
        nativeHands = 0;
        countHands = true;
        try {
            for (InteractionHand hand : InteractionHand.values()) {
                RenderHandEvent event = new RenderHandEvent(hand, new PoseStack(), mc.renderBuffers().bufferSource(),
                        15728880, 0.5F, 0, 0, 0, new ItemStack(Items.COBBLESTONE));
                render.invoke(null, event);
                check(event.isCanceled(), "native pushing event consumes " + hand);
            }
        } finally {
            countHands = false;
        }
        check(nativeHands == (PATCHED ? 2 : 4), "occupied offhand draws the pushing pair exactly once");
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        RemotePlayer remote = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "PushCheck"));
        remote.setId(123456789);
        remote.setPos(mc.player.position());
        mc.level.addEntity(remote);
        remote.setData(pushTime, mc.level.getGameTime());
        check(!(boolean) armsTaken.invoke(null, remote.getUUID()), "remote pushing does not reserve arms against TNM");
        remote.setData(pushTime, mc.level.getGameTime() - 2);
        check(!(boolean) armsTaken.invoke(null, remote.getUUID()), "remote claim released on expiry");
        mc.player.setData(pushTime, mc.level.getGameTime() - 2);
        check(!(boolean) hidden.invoke(null), "Punchy arms restored on expiry");
        check(!(boolean) armsTaken.invoke(null, mc.player.getUUID()), "TNM arms restored on expiry");
        LeadContactChecks.run();
        System.out.println("ANIMATION " + (PATCHED ? "PATCHED" : "BASELINE") + " PASS: " + checks + " checks");
    }

    private static void checkParCoolHandRendering(Minecraft mc, Class<?> animatorClass) throws Exception {
        Class<?> animationClass = Class.forName("com.alrex.parcool.common.attachment.client.Animation");
        Object animation = animationClass.getMethod("get", Player.class).invoke(null, mc.player);
        Method removeAnimator = animationClass.getMethod("removeAnimator");
        Method updateInfo = animationClass.getMethod("updateAnimationInfo", AbstractClientPlayer.class);
        Class<?> settings = Class.forName("com.alrex.parcool.config.ParCoolConfig$Client$Booleans");
        Object fpv = settings.getField("EnableFPVAnimation").get(null);
        Method setFlag = settings.getMethod("set", Boolean.class);
        Object originalFpv = settings.getMethod("get").invoke(fpv);
        CameraType originalView = mc.options.getCameraType();
        var passiveField = animationClass.getDeclaredField("passiveAnimation");
        passiveField.setAccessible(true);
        Object passive = passiveField.get(animation);
        var fallingTicks = passive.getClass().getDeclaredField("fallingAnimationTick");
        fallingTicks.setAccessible(true);
        int originalFallingTicks = fallingTicks.getInt(passive);
        var model = new PlayerModel<AbstractClientPlayer>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        try {
            setFlag.invoke(fpv, true);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            removeAnimator.invoke(animation);
            updateInfo.invoke(animation, mc.player);
            List<Float> vanilla = handPose(mc, model);

            Object chargeJump = Class.forName("com.alrex.parcool.client.animation.impl.ChargeJumpAnimator")
                    .getConstructor().newInstance();
            animationClass.getMethod("setAnimator", animatorClass).invoke(animation, chargeJump);
            updateInfo.invoke(animation, mc.player);
            checkHandPoseDuringRender(mc, model, vanilla, "charge jump");
            check(!handPose(mc, model).equals(vanilla), "ParCool charge jump still animates outside hand rendering");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            check(!handPose(mc, model).equals(vanilla), "ParCool charge jump still animates in third person");

            mc.options.setCameraType(CameraType.FIRST_PERSON);
            removeAnimator.invoke(animation);
            updateInfo.invoke(animation, mc.player);
            fallingTicks.setInt(passive, 28);
            check(!handPose(mc, model).equals(vanilla), "ParCool falling still animates outside hand rendering");
            checkHandPoseDuringRender(mc, model, vanilla, "passive falling");
        } finally {
            removeAnimator.invoke(animation);
            updateInfo.invoke(animation, mc.player);
            fallingTicks.setInt(passive, originalFallingTicks);
            mc.options.setCameraType(originalView);
            setFlag.invoke(fpv, originalFpv);
        }
    }

    private static void checkHandPoseDuringRender(Minecraft mc, PlayerModel<AbstractClientPlayer> model,
            List<Float> vanilla, String action) {
        boolean[] rendered = {false};
        Consumer<RenderHandEvent> listener = event -> {
            rendered[0] = true;
            check(handPose(mc, model).equals(vanilla) == PATCHED,
                    "ParCool " + action + " hand pose is suppressed during first-person rendering");
        };
        NeoForge.EVENT_BUS.addListener(true, RenderHandEvent.class, listener);
        try {
            mc.gameRenderer.itemInHandRenderer.renderHandsWithItems(0.5F, new PoseStack(),
                    mc.renderBuffers().bufferSource(), mc.player, 15728880);
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        check(rendered[0], "first-person renderer posted a hand event during " + action);
    }

    private static List<Float> handPose(Minecraft mc, PlayerModel<AbstractClientPlayer> model) {
        model.setupAnim(mc.player, 1, 0.4F, 5, 0, 0);
        var left = model.leftArm;
        var right = model.rightArm;
        return List.of(left.x, left.y, left.z, left.xRot, left.yRot, left.zRot,
                right.x, right.y, right.z, right.xRot, right.yRot, right.zRot);
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static boolean isPresent(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException | LinkageError absent) {
            return false;
        }
    }
}
