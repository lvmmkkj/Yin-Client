package com.yinclient.module.impl.visual.cosmetics;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.UUID;

/** O personagem da conta desenhado só com o modelo, para a prévia fora de um mundo. */
final class Mannequin {

    private static final float PIXEL = 0.0625F;

    private final ModelPlayer classic = new ModelPlayer(0.0F, false);
    private final ModelPlayer slim = new ModelPlayer(0.0F, true);
    /** Conta cuja pele está carregada. */
    private UUID owner;
    private ResourceLocation skin;
    private boolean thin;

    /** Desenha o personagem com os pés em (x, bottom), como o jogo desenharia o jogador. */
    void draw(Loadout loadout, int x, int bottom, int size, float turn, float time, float age) {
        Minecraft mc = Minecraft.getMinecraft();
        follow(mc);
        ModelPlayer model = thin ? slim : classic;
        pose(model, time);

        GlStateManager.enableColorMaterial();
        GlStateManager.enableDepth();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, bottom, 50);
        GlStateManager.scale(-size, size, size);
        GlStateManager.rotate(180, 0, 0, 1);
        RenderHelper.enableStandardItemLighting();
        // As mesmas transformações que o jogo aplica antes de desenhar um jogador.
        GlStateManager.rotate(180 - turn, 0, 1, 0);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(-1, -1, 1);
        GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
        GlStateManager.translate(0, -1.5078125F, 0);
        try {
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableAlpha();
            GlStateManager.enableTexture2D();
            GlStateManager.disableCull();
            mc.getTextureManager().bindTexture(skin);
            render(model.bipedHead, model.bipedBody, model.bipedRightArm, model.bipedLeftArm,
                    model.bipedRightLeg, model.bipedLeftLeg);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            render(model.bipedHeadwear, model.bipedBodyWear, model.bipedRightArmwear, model.bipedLeftArmwear,
                    model.bipedRightLegwear, model.bipedLeftLegwear);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            if (!loadout.isEmpty()) {
                CosmeticRenderer.draw(loadout, false, 0, 0, 0, age);
            }
        } finally {
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableColorMaterial();
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            GlStateManager.disableDepth();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    private static void render(ModelRenderer... parts) {
        for (ModelRenderer part : parts) {
            part.render(PIXEL);
        }
    }

    /** Parado, com os braços balançando de leve. */
    private static void pose(ModelPlayer model, float time) {
        float sway = (float) Math.cos(time * 0.09F) * 0.05F + 0.05F;
        model.bipedRightArm.rotateAngleZ = sway;
        model.bipedLeftArm.rotateAngleZ = -sway;
        ModelBase.copyModelAngles(model.bipedRightArm, model.bipedRightArmwear);
        ModelBase.copyModelAngles(model.bipedLeftArm, model.bipedLeftArmwear);
    }

    /** Começa pela pele padrão e troca pela da conta quando o jogo a entrega. */
    private void follow(Minecraft mc) {
        GameProfile profile = mc.getSession().getProfile();
        final UUID account = EntityPlayer.getUUID(profile);
        if (account.equals(owner)) {
            return;
        }
        owner = account;
        skin = DefaultPlayerSkin.getDefaultSkin(account);
        thin = "slim".equals(DefaultPlayerSkin.getSkinType(account));
        if (profile.getId() == null) {
            return;
        }
        mc.getSkinManager().loadProfileTextures(profile, new SkinManager.SkinAvailableCallback() {
            @Override
            public void skinAvailable(MinecraftProfileTexture.Type type, ResourceLocation location,
                                      MinecraftProfileTexture texture) {
                if (type == MinecraftProfileTexture.Type.SKIN && account.equals(owner)) {
                    skin = location;
                    thin = "slim".equals(texture.getMetadata("model"));
                }
            }
        }, false);
    }
}
