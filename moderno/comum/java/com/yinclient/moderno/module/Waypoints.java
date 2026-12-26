package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.WorldPainter;
import com.yinclient.module.Category;
import com.yinclient.module.impl.utility.WaypointList;
import com.yinclient.module.impl.utility.WaypointStore;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.Setting;
import com.yinclient.setting.StringSetting;

import java.util.ArrayList;
import java.util.List;

/** Marcações por servidor: lista no HUD com distância e um feixe no lugar (escondido atrás de blocos). */
final class Waypoints extends Hud {

    private static final int PADDING = 4;
    private static final int LINE = 10;

    private final KeySetting mark = register(new KeySetting("Marcar aqui", KeySetting.NONE));
    private final KeySetting remove = register(new KeySetting("Apagar a mais perto", KeySetting.NONE));
    private final ColorSetting beam = register(new ColorSetting("Cor do feixe", 0xFF6C8CFF));
    private final StringSetting data = register(new StringSetting("Marcações", "", WaypointList.MAX_LENGTH));
    private final KeyWatch markEdge = new KeyWatch();
    private final KeyWatch removeEdge = new KeyWatch();
    private final Platform platform;

    private final BooleanSetting death = register(new BooleanSetting("Marcar onde morrer", true));
    private final WaypointStore store;
    private boolean dead;

    Waypoints(Platform platform) {
        super("Waypoints", Category.UTILITY, 1, 18);
        this.platform = platform;
        store = new WaypointStore(platform.gameDirectory().resolve("config").resolve("yinclient").toFile());
    }

    /** As marcações daqui, para o minimapa; vazio com o módulo desligado. */
    List<WaypointList.Point> shown() {
        return isEnabled() && platform.inWorld() ? WaypointList.at(store.data(), place()) : new ArrayList<>();
    }

    int color() {
        return beam.current();
    }

    @Override
    public boolean typed(String message, boolean own) {
        if (own || !isEnabled() || !platform.inWorld()) {
            return false;
        }
        String reply = store.command(message, place(), floor(platform.x()), floor(platform.y()), floor(platform.z()));
        if (reply != null) {
            for (String line : ("[Yin] " + reply).split("\n")) {
                platform.tell(platform.line(line));
            }
        }
        return reply != null;
    }

    @Override
    public boolean listed(Setting<?> setting) {
        return setting != data && super.listed(setting);
    }

    private String place() {
        return WaypointList.place(platform.serverAddress(), platform.dimension());
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    @Override
    public void tick() {
        // O lugar da 0.24 caía em cima do Mouse Strokes.
        leave(1, 30);
        leave(1, 55);
        // Marcações que as versões 0.24 e 0.25 guardavam no perfil.
        if (!data.get().isEmpty() && store.set(WaypointList.merge(store.data(), data.get()))) {
            data.set("");
        }
        boolean now = platform.canRespawn();
        if (now && !dead && death.get()) {
            store.set(WaypointList.put(store.data(), place(), "Morte", floor(platform.x()), floor(platform.y()),
                    floor(platform.z())));
        }
        dead = now;
        if (mark.get() != KeySetting.NONE && markEdge.pressed(platform, mark.get())) {
            store.set(WaypointList.add(store.data(), place(), floor(platform.x()), floor(platform.y()),
                    floor(platform.z())));
        }
        if (remove.get() != KeySetting.NONE && removeEdge.pressed(platform, remove.get())) {
            store.set(WaypointList.removeNearest(store.data(), place(), platform.x(), platform.z()));
        }
    }

    private static final int ROWS = 5;
    /** Quadrado da cor, espaço até o nome e entre o nome e a distância. */
    private static final int DOT = 8;
    private static final int GAP = 12;

    /** Cada linha: nome à esquerda, distância e direção à direita. */
    private List<String[]> rows() {
        List<String[]> rows = new ArrayList<>();
        if (platform.inWorld()) {
            double px = platform.x();
            double pz = platform.z();
            for (WaypointList.Point p : WaypointList.nearest(WaypointList.at(store.data(), place()), px, pz, ROWS)) {
                rows.add(new String[]{p.name, WaypointList.distance(p, px, pz) + "m "
                        + WaypointList.arrow(p, px, pz, platform.yaw())});
            }
        }
        return rows;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        int widest = Math.max(70, canvas.textWidth("Sem marcações"));
        for (String[] row : rows()) {
            widest = Math.max(widest, DOT + canvas.textWidth(row[0]) + GAP + canvas.textWidth(row[1]));
        }
        return widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return Math.max(1, rows().size()) * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        int width = contentWidth(canvas);
        box(canvas, 0, 0, width, contentHeight(canvas));
        List<String[]> rows = rows();
        if (rows.isEmpty()) {
            text(canvas, "Sem marcações", PADDING, PADDING);
        }
        for (int i = 0; i < rows.size(); i++) {
            int y = PADDING + i * LINE;
            fill(canvas, PADDING, y + 2, 4, 4, beam.current());
            text(canvas, rows.get(i)[0], PADDING + DOT, y);
            text(canvas, rows.get(i)[1], width - PADDING - canvas.textWidth(rows.get(i)[1]), y);
        }
    }

    @Override
    public void world(WorldPainter painter, boolean outlineWanted) {
        if (!platform.inWorld()) {
            return;
        }
        for (WaypointList.Point p : WaypointList.at(store.data(), place())) {
            painter.line(p.x + 0.5, p.y, p.z + 0.5, p.x + 0.5, p.y + 256, p.z + 0.5, beam.current(), 3.0F);
        }
    }
}
