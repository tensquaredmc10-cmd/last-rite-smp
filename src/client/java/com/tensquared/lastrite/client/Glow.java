package com.tensquared.lastrite.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/** Light: adds its colour and softens what is behind it, so it keeps its colour against a bright sky. Never hides the layers after it. */
final class Glow {
    private static final RenderPipeline LIGHT = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_LIGHT_DIR_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("lastrite", "pipeline/light"))
            .withVertexShader("core/entity").withFragmentShader("core/entity")
            .withShaderDefine("ALPHA_CUTOUT", 0.02f).withShaderDefine("EMISSIVE").withShaderDefine("NO_OVERLAY").withShaderDefine("NO_CARDINAL_LIGHTING")
            .withSampler("Sampler0").withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA).withCull(false).withDepthWrite(false)
            .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS).build());

    private Glow() {}

    static void init() {}

    static RenderType type(Identifier texture) {
        return RenderType.create("lastrite_light", RenderSetup.builder(LIGHT).withTexture("Sampler0", texture).createRenderSetup());
    }
}
