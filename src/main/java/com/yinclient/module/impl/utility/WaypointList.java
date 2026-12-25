package com.yinclient.module.impl.utility;

import java.util.ArrayList;
import java.util.List;

/**
 * Marcações guardadas num texto só, para irem junto com o perfil:
 * {@code lugar|x|y|z|nome;...}. O lugar é o servidor mais a dimensão.
 */
public final class WaypointList {

    public static final int MAX_LENGTH = 8000;
    private static final String ARROWS = "↑↗→↘↓↙←↖";

    public static final class Point {
        public final String place;
        public final String name;
        public final int x;
        public final int y;
        public final int z;

        private Point(String place, int x, int y, int z, String name) {
            this.place = place;
            this.x = x;
            this.y = y;
            this.z = z;
            this.name = name;
        }

        private double distanceSq(double px, double pz) {
            double dx = x + 0.5 - px;
            double dz = z + 0.5 - pz;
            return dx * dx + dz * dz;
        }
    }

    private WaypointList() {
    }

    public static String place(String server, String dimension) {
        return clean((server == null ? "local" : server.toLowerCase(java.util.Locale.ROOT)) + "/" + dimension);
    }

    private static String clean(String text) {
        return text.replace('|', ' ').replace(';', ' ');
    }

    private static List<Point> all(String data) {
        List<Point> points = new ArrayList<Point>();
        for (String entry : data.split(";")) {
            String[] parts = entry.split("\\|");
            if (parts.length != 5) {
                continue;
            }
            try {
                points.add(new Point(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                        Integer.parseInt(parts[3]), parts[4]));
            } catch (NumberFormatException ignored) {
                // Entrada estragada: some na próxima gravação.
            }
        }
        return points;
    }

    private static String join(List<Point> points) {
        StringBuilder data = new StringBuilder();
        for (Point p : points) {
            data.append(p.place).append('|').append(p.x).append('|').append(p.y).append('|').append(p.z)
                    .append('|').append(p.name).append(';');
        }
        return data.toString();
    }

    public static List<Point> at(String data, String place) {
        List<Point> here = new ArrayList<Point>();
        for (Point p : all(data)) {
            if (p.place.equals(place)) {
                here.add(p);
            }
        }
        return here;
    }

    /** Devolve o texto sem mudança quando não cabe mais nada. */
    public static String add(String data, String place, int x, int y, int z) {
        List<Point> points = all(data);
        int number = 1;
        while (named(at(data, place), "P" + number)) {
            number++;
        }
        points.add(new Point(place, x, y, z, "P" + number));
        String result = join(points);
        return result.length() > MAX_LENGTH ? data : result;
    }

    private static boolean named(List<Point> points, String name) {
        for (Point p : points) {
            if (p.name.equals(name)) {
                return true;
            }
        }
        return false;
    }

    /** Apaga a marcação mais perto do jogador, no mesmo lugar. */
    public static String removeNearest(String data, String place, double px, double pz) {
        List<Point> points = all(data);
        Point nearest = null;
        for (Point p : points) {
            if (p.place.equals(place) && (nearest == null || p.distanceSq(px, pz) < nearest.distanceSq(px, pz))) {
                nearest = p;
            }
        }
        points.remove(nearest);
        return join(points);
    }

    /** "P1 120m ↗": nome, distância no plano e para onde virar. {@code yaw} como o jogo mede. */
    public static String describe(Point p, double px, double pz, float yaw) {
        double bearing = Math.toDegrees(Math.atan2(-(p.x + 0.5 - px), p.z + 0.5 - pz));
        double turn = ((bearing - yaw) % 360 + 360) % 360;
        return p.name + " " + Math.round(Math.sqrt(p.distanceSq(px, pz))) + "m "
                + ARROWS.charAt((int) Math.round(turn / 45) % 8);
    }
}
