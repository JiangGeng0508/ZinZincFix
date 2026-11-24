// SPDX-License-Identifier: AGPL-3.0-only
package com.zinzinc.animationsmoke;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.AttachmentType;

public final class NoTouchMotionChecks {
    static void run() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        if (Boolean.getBoolean("zinzincfix.mod.touch_n_motion")) throw new AssertionError("TNM unexpectedly loaded");
        Object holder = Class.forName("galena.oreganized.plumbum.index.PlumbumAttachmentTypes").getField("LAST_PUSH_TIME").get(null);
        @SuppressWarnings("unchecked")
        var pushTime = (AttachmentType<Long>) holder.getClass().getMethod("get").invoke(holder);
        mc.player.setData(pushTime, mc.level.getGameTime());
        HumanoidModel<?> model = new HumanoidModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER));
        var right = HumanoidModel.class.getDeclaredMethod("poseRightArm", LivingEntity.class);
        var left = HumanoidModel.class.getDeclaredMethod("poseLeftArm", LivingEntity.class);
        right.setAccessible(true); left.setAccessible(true);
        right.invoke(model, mc.player); left.invoke(model, mc.player);
        if (model.rightArm.xRot != -1.0F || model.leftArm.xRot != -1.0F) {
            throw new AssertionError("Native Oreganized push pose changed without TNM");
        }
        System.out.println("ANIMATION NO TNM PASS: native Oreganized pushing pose preserved");
    }
}
