package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.Setting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Marcações por servidor: lista no HUD com distância e um feixe no lugar (escondido atrás de blocos). */
public class Waypoints extends HudModule {

    private static final int PADDING = 4;
    private static final int LINE = 10;

    private final KeybindSetting mark = register(new KeybindSetting("Marcar aqui", KeybindSetting.NONE));
    private final KeybindSetting remove = register(new KeybindSetting("Apagar a mais perto", KeybindSetting.NONE));
    private final ColorSetting beam = register(new ColorSetting("Cor do feixe", 0xFF6C8CFF));
    private final StringSetting data = register(new StringSetting("Marcações", "", WaypointList.MAX_LENGTH));

    private static Waypoints instance;

    private final BooleanSetting death = register(new BooleanSetting("Marcar onde morrer", true));
    private final WaypointStore store;
    private boolean dead;

    public Waypoints(java.io.File folder) {
        super("Waypoints", "Marca lugares e mostra a distância até eles.", Category.UTILITY, 1, 18);
        store = new WaypointStore(folder);
        instance = this;
    }

    /** As marcações daqui, para o minimapa; vazio com o módulo desligado. */
    static List<WaypointList.Point> shown() {
        return instance == null || !instance.isEnabled() || Minecraft.getMinecraft().thePlayer == null
                ? new ArrayList<WaypointList.Point>() : WaypointList.at(instance.store.data(), place());
    }

    static int color() {
        return instance == null ? 0 : instance.beam.current();
    }

    /** @return verdadeiro se a mensagem era um /wp e não deve ir ao servidor. */
    public boolean handleCommand(String message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!isEnabled() || mc.thePlayer == null) {
            return false;
        }
        String reply = store.command(message, place(), MathHelper.floor_double(mc.thePlayer.posX),
                MathHelper.floor_double(mc.thePlayer.posY), MathHelper.floor_double(mc.thePlayer.posZ));
        if (reply != null) {
            for (String line : ("§9[Yin]§r " + reply).split("\n")) {
                mc.thePlayer.addChatMessage(new ChatComponentText(line));
            }
        }
        return reply != null;
    }

    @Override
    protected void onTick() {
        // O lugar da 0.24 caía em cima do Mouse Strokes.
        leave(1, 30);
        leave(1, 55);
        Minecraft mc = Minecraft.getMinecraft();
        // Marcações que as versões 0.24 e 0.25 guardavam no perfil.
        if (!data.get().isEmpty() && store.set(WaypointList.merge(store.data(), data.get()))) {
            data.set("");
        }
        boolean now = mc.thePlayer != null && mc.thePlayer.getHealth() <= 0;
        if (now && !dead && death.get()) {
            store.set(WaypointList.put(store.data(), place(), "Morte", MathHelper.floor_double(mc.thePlayer.posX),
                    MathHelper.floor_double(mc.thePlayer.posY), MathHelper.floor_double(mc.thePlayer.posZ)));
        }
        dead = now;
    }

    @Override
    public boolean listed(Setting<?> setting) {
        return setting != data && super.listed(setting);
    }

    private static String place() {
        Minecraft mc = Minecraft.getMinecraft();
        String server = mc.getCurrentServerData() == null ? null : mc.getCurrentServerData().serverIP;
        return WaypointList.place(server, Integer.toString(mc.thePlayer.dimension));
    }

    @Override
    protected void onKeyDown(int code) {
        Minecraft mc = Minecraft.getMinecraft();
        if (code == KeybindSetting.NONE || mc.thePlayer == null) {
            return;
        }
        if (code == mark.get()) {
            store.set(WaypointList.add(store.data(), place(), MathHelper.floor_double(mc.thePlayer.posX),
                    MathHelper.floor_double(mc.thePlayer.posY), MathHelper.floor_double(mc.thePlayer.posZ)));
        } else if (code == remove.get()) {
            store.set(WaypointList.removeNearest(store.data(), place(), mc.thePlayer.posX, mc.thePlayer.posZ));
        }
    }

    private static final int ROWS = 5;
    /** Quadrado da cor, espaço até o nome e entre o nome e a distância. */
    private static final int DOT = 8;
    private static final int GAP = 12;

    /** Cada linha: nome à esquerda, distância e direção à direita. */
    private List<String[]> rows() {
        Minecraft mc = Minecraft.getMinecraft();
        List<String[]> rows = new ArrayList<String[]>();
        if (mc.thePlayer != null) {
            double px = mc.thePlayer.posX;
            double pz = mc.thePlayer.posZ;
            for (WaypointList.Point p : WaypointList.nearest(WaypointList.at(store.data(), place()), px, pz, ROWS)) {
                rows.add(new String[]{p.name, WaypointList.distance(p, px, pz) + "m "
                        + WaypointList.arrow(p, px, pz, mc.thePlayer.rotationYaw)});
            }
        }
        return rows;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        int widest = Math.max(70, font.getStringWidth("Sem marcações"));
        for (String[] row : rows()) {
            widest = Math.max(widest, DOT + font.getStringWidth(row[0]) + GAP + font.getStringWidth(row[1]));
        }
        return widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return Math.max(1, rows().size()) * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        int width = contentWidth(font);
        box(0, 0, width, contentHeight(font));
        List<String[]> rows = rows();
        if (rows.isEmpty()) {
            text(font, "Sem marcações", PADDING, PADDING);
        }
        for (int i = 0; i < rows.size(); i++) {
            int y = PADDING + i * LINE;
            fill(PADDING, y + 2, 4, 4, beam.current());
            text(font, rows.get(i)[0], PADDING + DOT, y);
            text(font, rows.get(i)[1], width - PADDING - font.getStringWidth(rows.get(i)[1]), y);
        }
    }

    @Override
    protected void onRender3D(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (mc.thePlayer == null || viewer == null) {
            return;
        }
        List<WaypointList.Point> points = WaypointList.at(store.data(), place());
        if (points.isEmpty()) {
            return;
        }
        double cameraX = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks;
        double cameraY = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks;
        double cameraZ = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks;

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glLineWidth(3.0F);
        try {
            int argb = beam.current();
            GlStateManager.color((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F,
                    (argb >>> 24) / 255F);
            Tessellator tessellator = Tessellator.getInstance();
            WorldRenderer buffer = tessellator.getWorldRenderer();
            buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);
            for (WaypointList.Point p : points) {
                double x = p.x + 0.5 - cameraX;
                double z = p.z + 0.5 - cameraZ;
                buffer.pos(x, p.y - cameraY, z).endVertex();
                buffer.pos(x, p.y + 256 - cameraY, z).endVertex();
            }
            tessellator.draw();
        } finally {
            GL11.glLineWidth(1.0F);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
        }
    }
}
