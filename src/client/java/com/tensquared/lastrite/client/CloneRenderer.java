package com.tensquared.lastrite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tensquared.lastrite.CloneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;

import java.util.UUID;

/** Draws a clone as a player with the user's own skin, slim or wide. */
public final class CloneRenderer extends HumanoidMobRenderer<CloneEntity, AvatarRenderState, PlayerModel> {
    private final CloneRenderer slim;

    public CloneRenderer(EntityRendererProvider.Context c) { this(c, false); }

    private CloneRenderer(EntityRendererProvider.Context c, boolean isSlim) {
        super(c, new PlayerModel(c.bakeLayer(isSlim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), isSlim), 0.5f);
        addLayer(new HumanoidArmorLayer<>(this, ArmorModelSet.bake(isSlim ? ModelLayers.PLAYER_SLIM_ARMOR : ModelLayers.PLAYER_ARMOR, c.getModelSet(), p -> new PlayerModel(p, isSlim)), c.getEquipmentRenderer()));
        slim = isSlim ? null : new CloneRenderer(c, true);
    }

    @Override public AvatarRenderState createRenderState() { return new AvatarRenderState(); }

    @Override public void extractRenderState(CloneEntity e, AvatarRenderState s, float pt) {
        super.extractRenderState(e, s, pt);
        UUID id = e.ownerId();
        PlayerInfo info = id == null || Minecraft.getInstance().getConnection() == null ? null : Minecraft.getInstance().getConnection().getPlayerInfo(id);
        s.skin = info != null ? info.getSkin() : DefaultPlayerSkin.getDefaultSkin();
    }

    @Override public void submit(AvatarRenderState s, PoseStack pose, SubmitNodeCollector out, CameraRenderState cam) {
        if (slim != null && s.skin.model() == PlayerModelType.SLIM) slim.submit(s, pose, out, cam); else super.submit(s, pose, out, cam);
    }

    @Override public Identifier getTextureLocation(AvatarRenderState s) { return s.skin.body().texturePath(); }
}
