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

    /** Junta os dois textos sem repetir: perfis duplicados levavam as mesmas marcações. */
    public static String merge(String data, String other) {
        java.util.Set<String> entries = new java.util.LinkedHashSet<String>();
        for (Point p : all(data + ";" + other)) {
            entries.add(join(java.util.Collections.singletonList(p)));
        }
        StringBuilder merged = new StringBuilder();
        for (String entry : entries) {
            merged.append(entry);
        }
        return merged.toString();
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

    /** Nome sem os separadores do arquivo, com no máximo 24 letras. */
    public static String name(String raw) {
        String cleaned = clean(raw);
        return cleaned.length() > 24 ? cleaned.substring(0, 24) : cleaned;
    }

    /** Marca com nome; uma do mesmo nome no mesmo lugar é substituída. */
    public static String put(String data, String place, String name, int x, int y, int z) {
        List<Point> points = all(remove(data, place, name));
        points.add(new Point(place, x, y, z, name(name)));
        String result = join(points);
        return result.length() > MAX_LENGTH ? data : result;
    }

    public static String remove(String data, String place, String name) {
        List<Point> points = all(data);
        for (int i = points.size() - 1; i >= 0; i--) {
            if (points.get(i).place.equals(place) && points.get(i).name.equalsIgnoreCase(name(name))) {
                points.remove(i);
            }
        }
        return join(points);
    }

    /** Sem mudança quando o antigo não existe ou o novo já está em uso. */
    public static String rename(String data, String place, String from, String to) {
        List<Point> points = all(data);
        int found = -1;
        for (int i = 0; i < points.size(); i++) {
            Point p = points.get(i);
            if (p.place.equals(place) && p.name.equalsIgnoreCase(name(to))) {
                return data;
            }
            if (p.place.equals(place) && p.name.equalsIgnoreCase(name(from))) {
                found = i;
            }
        }
        if (found < 0) {
            return data;
        }
        Point old = points.get(found);
        points.set(found, new Point(place, old.x, old.y, old.z, name(to)));
        return join(points);
    }

    /** Célula do minimapa, presa na borda quando o ponto está fora. */
    public static int cell(int point, double player, int cells) {
        int offset = point - (int) Math.floor(player) + cells / 2;
        return Math.max(0, Math.min(cells - 1, offset));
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

    public static int distance(Point p, double px, double pz) {
        return (int) Math.round(Math.sqrt(p.distanceSq(px, pz)));
    }

    /** Para onde virar até a marcação. {@code yaw} como o jogo mede. */
    public static char arrow(Point p, double px, double pz, float yaw) {
        double bearing = Math.toDegrees(Math.atan2(-(p.x + 0.5 - px), p.z + 0.5 - pz));
        double turn = ((bearing - yaw) % 360 + 360) % 360;
        return ARROWS.charAt((int) Math.round(turn / 45) % 8);
    }

    public static String describe(Point p, double px, double pz, float yaw) {
        return p.name + " " + distance(p, px, pz) + "m " + arrow(p, px, pz, yaw);
    }

    /** As mais próximas primeiro. */
    public static List<Point> nearest(List<Point> points, final double px, final double pz, int limit) {
        List<Point> sorted = new ArrayList<Point>(points);
        java.util.Collections.sort(sorted, new java.util.Comparator<Point>() {
            @Override
            public int compare(Point a, Point b) {
                return Double.compare(a.distanceSq(px, pz), b.distanceSq(px, pz));
            }
        });
        return sorted.size() > limit ? sorted.subList(0, limit) : sorted;
    }

    /**
     * Se o ponto (dx, dy), a partir do centro, está na seta que aponta para onde o jogador olha.
     * {@code grow} engorda a seta, para o contorno.
     */
    public static boolean inArrow(int dx, int dy, float yaw, double grow) {
        double angle = Math.toRadians(yaw);
        double forward = -Math.sin(angle) * dx + Math.cos(angle) * dy;
        double side = Math.cos(angle) * dx + Math.sin(angle) * dy;
        // Ponta comprida e um recorte atrás, para não parecer um triângulo que aponta para três lados.
        return forward <= 6 + grow && forward >= Math.max(-4, -1 - Math.abs(side)) - grow
                && Math.abs(side) <= (6 - forward) * 0.4 + grow;
    }
}
