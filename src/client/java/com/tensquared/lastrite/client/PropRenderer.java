package com.tensquared.lastrite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tensquared.lastrite.PropEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PropRenderer extends EntityRenderer<PropEntity, PropRenderer.State> {
    public static final class State extends EntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float angle, scale, yaw, pitch;
        boolean flying, beam;
        int color;
    }

    /** Turns a weapon model, whose tip points up and right, so the tip points forward. */
    private static final Quaternionf FORWARD = new Quaternionf().rotationTo(new Vector3f(1, 1, 0).normalize(), new Vector3f(0, 0, 1));
    private final ItemModelResolver items;

    public PropRenderer(EntityRendererProvider.Context c) { super(c); items = c.getItemModelResolver(); }

    @Override public State createRenderState() { return new State(); }

    @Override protected boolean affectedByCulling(PropEntity e) { return false; }

    @Override public void extractRenderState(PropEntity e, State s, float pt) {
        super.extractRenderState(e, s, pt);
        items.updateForNonLiving(s.item, e.item(), e.flying() ? ItemDisplayContext.NONE : ItemDisplayContext.FIXED, e);
        s.angle = Mth.lerp(pt, e.lastAngle, e.angle);
        s.scale = e.scale();
        s.flying = e.flying();
        s.yaw = e.getYRot();
        s.pitch = e.getXRot();
        s.beam = e.beam();
        s.color = 0xFF000000 | e.color();
    }

    @Override public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState cam) {
        super.submit(s, pose, out, cam);
        pose.pushPose();
        if (s.flying) { pose.mulPose(Axis.YP.rotationDegrees(-s.yaw)); pose.mulPose(Axis.XP.rotationDegrees(s.pitch)); FxRenderer.mjolnir(pose, out, s.ageInTicks); pose.mulPose(FORWARD); }
        else pose.mulPose(Axis.YP.rotationDegrees(s.angle - s.yaw));
        pose.scale(s.scale, s.scale, s.scale);
        s.item.submit(pose, out, 0xF000F0, OverlayTexture.NO_OVERLAY, s.outlineColor);
        pose.popPose();
        if (!s.beam) return;
        pose.pushPose();
        pose.translate(-0.5, 0, -0.5);
        BeaconRenderer.submitBeaconBeam(pose, out, BeaconRenderer.BEAM_LOCATION, 1, s.ageInTicks % 40, 0, 512, s.color, 0.3f, 0.45f);
        pose.popPose();
    }
}
