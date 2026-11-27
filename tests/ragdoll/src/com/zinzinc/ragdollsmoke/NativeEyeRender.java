// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.ragdollsmoke;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.leo.sableplayerragdoll.mob.block.MobPartRole;
import dev.leo.sableplayerragdoll.mob.block.entity.MobRagdollPartBlockEntity;
import dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat;
import dev.leo.sableplayerragdoll.mob.model.RenderedModelExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import traben.entity_texture_features.features.state.ETFEntityRenderState;
import traben.entity_texture_features.features.state.ETFState;
import traben.entity_texture_features.utils.ETFEntity;

/** Draws the real ragdoll head renderer into a framebuffer, including sheep wool. */
public final class NativeEyeRender {
    public static boolean hideEyes;
    public static boolean hideMouth;
    public static boolean hideBrows;

    public static int compare(EntityType<?> type, boolean baby, boolean sheared) throws Exception {
        return compare(type, baby, sheared, 0);
    }

    public static int compareMouth(EntityType<?> type, boolean baby, boolean sheared) throws Exception {
        return compare(type, baby, sheared, 1);
    }

    public static int compareBrows(EntityType<?> type, boolean baby) throws Exception { return compare(type, baby, false, 2); }

    private static int compare(EntityType<?> type, boolean baby, boolean sheared, int feature) throws Exception {
        var mc = Minecraft.getInstance();
        var living = (LivingEntity) type.create(mc.level);
        if (living instanceof net.minecraft.world.entity.AgeableMob ageable) ageable.setAge(baby ? -24000 : 0);
        if (living instanceof net.minecraft.world.entity.animal.Sheep sheep) sheep.setSheared(sheared);
        var renderer = (LivingEntityRenderer) mc.getEntityRenderDispatcher().getRenderer(living);
        var model = renderer.getModel(); model.young = baby;
        dev.leo.sableplayerragdoll.mob.model.ExtractedMobModel.ExtractedPart head;
        try (var scope = EmfVanillaModelCompat.enter(model)) {
            head = RenderedModelExtractor.extract(model).parts().stream().filter(it -> it.name().equals("head")).findFirst().orElseThrow();
        }
        var state = BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof dev.leo.sableplayerragdoll.mob.block.MobRagdollPartBlock)
                .findFirst().orElseThrow().defaultBlockState();
        var block = new MobRagdollPartBlockEntity(BlockPos.ZERO, state); block.setLevel(mc.level);
        var quads = head.quads().stream().map(quad -> new MobRagdollPartBlockEntity.Quad(quad.vertices().stream()
                .map(v -> new MobRagdollPartBlockEntity.Vertex(v.x(), v.y(), v.z(), v.u(), v.v())).toList(), quad.normalX(), quad.normalY(), quad.normalZ())).toList();
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        block.configure(renderer.getTextureLocation(living), quads, id, living.getUUID(), -1, "head", java.util.List.of("head"),
                living.saveWithoutId(new CompoundTag()), baby, baby ? 1.6f : 1, 0, 0, 0, 1, MobPartRole.HEAD, .5f, .5f, .5f);
        String suffix = feature == 2 ? "-brows" : feature == 1 ? "-mouth" : "";
        String label = id.getPath() + (baby ? "-baby" : "-adult") + (sheared ? "-sheared" : "") + suffix;
        try (var shown = render(block, false, feature); var hidden = render(block, true, feature)) {
            shown.writeToFile(mc.gameDirectory.toPath().resolve(label + ".png").toFile());
            hidden.writeToFile(mc.gameDirectory.toPath().resolve(label + "-without-" + (feature == 2 ? "brows" : feature == 1 ? "mouth" : "eyes") + ".png").toFile());
            int changed = 0;
            for (int y = 0; y < shown.getHeight(); y++) for (int x = 0; x < shown.getWidth(); x++)
                if (shown.getPixelRGBA(x, y) != hidden.getPixelRGBA(x, y)) changed++;
            System.out.println((feature == 2 ? "BROW PIXELS: " : feature == 1 ? "MOUTH PIXELS: " : "EYE PIXELS: ") + label + " visible=" + changed);
            return changed;
        }
    }

    private static NativeImage render(MobRagdollPartBlockEntity block, boolean hidden, int feature) throws Exception {
        var mc = Minecraft.getInstance();
        var target = new TextureTarget(256, 256, true, Minecraft.ON_OSX);
        var previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var previousSorting = RenderSystem.getVertexSorting();
        float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        var view = RenderSystem.getModelViewStack(); view.pushMatrix().identity(); RenderSystem.applyModelViewMatrix();
        try (var memory = new ByteBufferBuilder(1 << 20)) {
            target.setClearColor(.08f, .08f, .08f, 1); target.clear(Minecraft.ON_OSX); target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(-.6f, .6f, -.6f, .6f, 10, -10), VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.setShaderFogStart(100); RenderSystem.setShaderFogEnd(200); Lighting.setupForFlatItems();
            var buffers = MultiBufferSource.immediate(memory);
            var pose = new PoseStack(); pose.translate(-.5, -.5, -.5);
            hideEyes = hidden && feature == 0;
            hideMouth = hidden && feature == 1;
            hideBrows = hidden && feature == 2;
            ETFState.mount(ETFEntityRenderState.forEntity((ETFEntity) (Object) block));
            try {
                var renderer = mc.getBlockEntityRenderDispatcher().getRenderer(block);
                var replay = renderer.getClass().getDeclaredMethod("renderReplay", MobRagdollPartBlockEntity.class, float.class,
                        PoseStack.class, MultiBufferSource.class, int.class);
                replay.setAccessible(true);
                if (!(boolean) replay.invoke(renderer, block, 0f, pose, buffers, 0xF000F0)) throw new AssertionError("Native replay renderer did not draw head");
                buffers.endBatch();
            } finally { ETFState.unMount(); hideEyes = false; hideMouth = false; hideBrows = false; }
            return Screenshot.takeScreenshot(target);
        } finally {
            RenderSystem.setProjectionMatrix(previousProjection, previousSorting);
            view.popMatrix(); RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderFogStart(fogStart); RenderSystem.setShaderFogEnd(fogEnd); Lighting.setupFor3DItems();
            target.destroyBuffers(); mc.getMainRenderTarget().bindWrite(true);
        }
    }
}
