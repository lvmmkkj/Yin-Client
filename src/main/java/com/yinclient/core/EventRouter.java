package com.yinclient.core;

import com.yinclient.render.RenderBudget;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderBlockOverlayEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** Traduz os eventos do Forge para o ciclo de vida do client. */
public final class EventRouter {

    private final ClientCore core;

    EventRouter(ClientCore core) {
        this.core = core;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        core.onClientTick();
        if (isInGame()) {
            core.onTick();
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (isInGame()) {
            core.getModules().frame(event.phase == TickEvent.Phase.START);
        }
    }

    @SubscribeEvent
    public void onPlayerPre(RenderPlayerEvent.Pre event) {
        if (isInGame() && event.entityPlayer == Minecraft.getMinecraft().thePlayer) {
            core.getModules().renderSelf(true);
        }
    }

    @SubscribeEvent
    public void onPlayerPost(RenderPlayerEvent.Post event) {
        if (isInGame() && event.entityPlayer == Minecraft.getMinecraft().thePlayer) {
            core.getModules().renderSelf(false);
        }
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (!isInGame() || Minecraft.getMinecraft().currentScreen != null) {
            return;
        }
        if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent()) {
            core.getModules().keyDown(Keyboard.getEventKey());
            core.onKeyPressed(Keyboard.getEventKey());
        }
        core.getModules().input();
    }

    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if (event.dwheel != 0 && isInGame() && Minecraft.getMinecraft().currentScreen == null
                && core.getModules().scroll(Integer.signum(event.dwheel))) {
            event.setCanceled(true);
            return;
        }
        if (event.buttonstate && event.button >= 0 && isInGame()
                && Minecraft.getMinecraft().currentScreen == null) {
            core.getModules().keyDown(event.button - 100);
            core.onMouseClick(event.button);
        }
    }

    @SubscribeEvent
    public void onFov(EntityViewRenderEvent.FOVModifier event) {
        if (isInGame()) {
            event.setFOV(core.modifyFov(event.getFOV()));
        }
    }

    @SubscribeEvent
    public void onFovEffects(FOVUpdateEvent event) {
        if (isInGame() && event.entity == Minecraft.getMinecraft().thePlayer) {
            event.newfov = core.getModules().modifyFovEffects(event.entity, event.newfov);
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL && isInGame()) {
            core.onRenderTop();
        }
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        if (isInGame()) {
            core.onRender3D(event.partialTicks);
        }
    }

    @SubscribeEvent
    public void onBlockHighlight(DrawBlockHighlightEvent event) {
        if (event.subID == 0 && isInGame()
                && core.getModules().blockHighlight(event.target, event.partialTicks)) {
            event.setCanceled(true);
        }
    }

    /** O servidor interno também dispara o evento; só interessa o golpe do jogador do cliente. */
    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (isInGame() && event.entityPlayer == Minecraft.getMinecraft().thePlayer) {
            core.getModules().attack(event.target);
        }
    }

    @SubscribeEvent
    public void onOverlayElement(RenderGameOverlayEvent.Pre event) {
        if (!isInGame()) {
            return;
        }
        if (event.type == RenderGameOverlayEvent.ElementType.CHAT) {
            // O HUD vem antes, para o chat e a lista do Tab ficarem por cima dele.
            core.onRender2D(event.partialTicks);
            // Devolve o estado em que o jogo começa a desenhar o chat.
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.disableAlpha();
            GlStateManager.color(1, 1, 1, 1);
        } else if (event.type == RenderGameOverlayEvent.ElementType.CROSSHAIRS) {
            if (core.getModules().crosshair(event.resolution.getScaledWidth(),
                    event.resolution.getScaledHeight())) {
                event.setCanceled(true);
            }
        } else if (event.type == RenderGameOverlayEvent.ElementType.BOSSHEALTH
                && (core.getModules().hidesBossBar() || playerListOpen())) {
            event.setCanceled(true);
        }
    }

    /** A lista do Tab ocupa o alto da tela: a barra do chefe sai para não embolar com ela. */
    private static boolean playerListOpen() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.gameSettings.keyBindPlayerList.isKeyDown() && !mc.isIntegratedServerRunning();
    }

    @SubscribeEvent
    public void onFogDensity(EntityViewRenderEvent.FogDensity event) {
        if (!isInGame() || event.block.getMaterial() != Material.water) {
            return;
        }
        float density = core.getModules().waterFogDensity();
        if (density >= 0) {
            // O jogo mantém o modo de névoa anterior quando o evento assume a densidade.
            GlStateManager.setFog(GL11.GL_EXP);
            event.density = density;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onTerrainFog(EntityViewRenderEvent.RenderFogEvent event) {
        int radius = RenderBudget.radius;
        if (radius > 0 && event.fogMode >= 0 && radius < event.farPlaneDistance
                && !event.block.getMaterial().isLiquid()) {
            GlStateManager.setFogStart(radius * 0.75F);
            GlStateManager.setFogEnd(radius);
        }
    }

    @SubscribeEvent
    public void onBlockOverlay(RenderBlockOverlayEvent event) {
        if (event.overlayType == RenderBlockOverlayEvent.OverlayType.WATER && isInGame()
                && core.getModules().hidesWaterOverlay()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onTextureStitch(TextureStitchEvent.Post event) {
        core.getModules().texturesReloaded();
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        // O tipo 2 é a linha acima da barra de itens, não o chat.
        if (event.type != 2 && isInGame()) {
            String plain = EnumChatFormatting.getTextWithoutFormattingCodes(event.message.getUnformattedText());
            core.getModules().chat(plain);
            if (core.routeChat(plain, event.message.getFormattedText())) {
                event.setCanceled(true);
            }
            if (core.highlightChat()) {
                event.message = new net.minecraft.util.ChatComponentText(com.yinclient.staff.client.ChatWindows.MARK)
                        .appendSibling(event.message);
            }
        }
    }

    private static boolean isInGame() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && mc.thePlayer != null && mc.theWorld != null;
    }
}
