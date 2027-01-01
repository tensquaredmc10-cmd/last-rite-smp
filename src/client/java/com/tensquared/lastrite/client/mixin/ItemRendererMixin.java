package com.tensquared.lastrite.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Minecraft lights held items from above, which turns the flat of a blade dark and dims glowing parts.
 * Our models are lit more evenly, and their glowing parts are always at full brightness.
 */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @WrapOperation(method = "renderQuadList", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;FFFFII)V"))
    private static void lastrite$light(VertexConsumer out, PoseStack.Pose pose, BakedQuad q, float r, float g, float b, float a, int light, int overlay, Operation<Void> original) {
        if (!q.sprite().contents().name().getNamespace().equals("lastrite")) { original.call(out, pose, q, r, g, b, a, light, overlay); return; }
        Vector3f n = new Vector3f(0, 1, 0);
        if (q.shade()) n.mul(0.5f).add(pose.transformNormal(q.direction().getUnitVec3f(), new Vector3f())).normalize();
        int lit = LightTexture.lightCoordsWithEmission(light, q.lightEmission()), color = ARGB.colorFromFloat(a, r, g, b);
        Vector3f v = new Vector3f();
        for (int i = 0; i < BakedQuad.VERTEX_COUNT; i++) {
            pose.pose().transformPosition(q.position(i), v);
            out.addVertex(v.x, v.y, v.z, color, UVPair.unpackU(q.packedUV(i)), UVPair.unpackV(q.packedUV(i)), overlay, lit, n.x, n.y, n.z);
        }
    }
}
