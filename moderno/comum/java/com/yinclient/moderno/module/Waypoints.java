package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.WorldPainter;
import com.yinclient.module.Category;
import com.yinclient.module.impl.utility.WaypointList;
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
    private final ColorSetting beam = register(new ColorSetting("Cor do feixe", 0xFF55FFFF));
    private final StringSetting data = register(new StringSetting("Marcações", "", WaypointList.MAX_LENGTH));
    private final KeyWatch markEdge = new KeyWatch();
    private final KeyWatch removeEdge = new KeyWatch();
    private final Platform platform;

    Waypoints(Platform platform) {
        super("Waypoints", Category.UTILITY, 1, 55);
        this.platform = platform;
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
        if (mark.get() != KeySetting.NONE && markEdge.pressed(platform, mark.get())) {
            data.set(WaypointList.add(data.get(), place(), floor(platform.x()), floor(platform.y()),
                    floor(platform.z())));
        }
        if (remove.get() != KeySetting.NONE && removeEdge.pressed(platform, remove.get())) {
            data.set(WaypointList.removeNearest(data.get(), place(), platform.x(), platform.z()));
        }
    }

    private List<String> lines() {
        List<String> lines = new ArrayList<>();
        if (platform.inWorld()) {
            for (WaypointList.Point p : WaypointList.at(data.get(), place())) {
                if (lines.size() == 8) {
                    break;
                }
                lines.add(WaypointList.describe(p, platform.x(), platform.z(), platform.yaw()));
            }
        }
        if (lines.isEmpty()) {
            lines.add("Sem marcações");
        }
        return lines;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        int widest = 60;
        for (String line : lines()) {
            widest = Math.max(widest, canvas.textWidth(line));
        }
        return widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return lines().size() * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        List<String> lines = lines();
        for (int i = 0; i < lines.size(); i++) {
            text(canvas, lines.get(i), PADDING, PADDING + i * LINE);
        }
    }

    @Override
    public void world(WorldPainter painter, boolean outlineWanted) {
        if (!platform.inWorld()) {
            return;
        }
        for (WaypointList.Point p : WaypointList.at(data.get(), place())) {
            painter.line(p.x + 0.5, p.y, p.z + 0.5, p.x + 0.5, p.y + 256, p.z + 0.5, beam.current(), 3.0F);
        }
    }
}
