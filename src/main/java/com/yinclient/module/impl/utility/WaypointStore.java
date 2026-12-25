package com.yinclient.module.impl.utility;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * As marcações num arquivo só delas: trocar de perfil, restaurar o módulo ou compartilhar o perfil
 * não as apaga nem as envia. Também trata os comandos /wp.
 */
public final class WaypointStore {

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final String HELP = "Use: /wp list | add Nome | del Nome | rename Antigo Novo";

    private final File file;
    private String data = "";
    private boolean writable = true;

    public WaypointStore(File folder) {
        file = new File(folder, "waypoints.txt");
        try {
            if (file.exists()) {
                data = new String(Files.readAllBytes(file.toPath()), UTF_8).trim();
            }
        } catch (IOException e) {
            // Sem conseguir ler, não grava por cima.
            writable = false;
        }
    }

    public String data() {
        return data;
    }

    /** @return falso quando não coube ou não deu para gravar; o que havia continua. */
    public boolean set(String next) {
        if (next.equals(data)) {
            return true;
        }
        if (!writable || next.length() > WaypointList.MAX_LENGTH) {
            return false;
        }
        try {
            Files.createDirectories(file.getParentFile().toPath());
            File temp = new File(file.getPath() + ".tmp");
            Files.write(temp.toPath(), next.getBytes(UTF_8));
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            return false;
        }
        data = next;
        return true;
    }

    /** @return a resposta a mostrar, ou {@code null} quando a mensagem não é /wp. */
    public String command(String message, String place, int x, int y, int z) {
        String[] words = message.trim().split("\\s+");
        if (!words[0].equalsIgnoreCase("/wp")) {
            return null;
        }
        String action = words.length > 1 ? words[1].toLowerCase(java.util.Locale.ROOT) : "list";
        if ("list".equals(action)) {
            java.util.List<WaypointList.Point> points = WaypointList.nearest(WaypointList.at(data, place),
                    x, z, Integer.MAX_VALUE);
            StringBuilder list = new StringBuilder("Marcações (" + points.size() + ")");
            for (WaypointList.Point p : points) {
                list.append('\n').append("  ").append(p.name).append("  -  ").append(p.x).append(", ").append(p.y)
                        .append(", ").append(p.z).append("  (").append(WaypointList.distance(p, x, z)).append("m)");
            }
            return points.isEmpty() ? "Sem marcações aqui. " + HELP : list.toString();
        }
        if ("add".equals(action) && words.length == 3) {
            return set(WaypointList.put(data, place, words[2], x, y, z)) ? "Marcado: " + WaypointList.name(words[2])
                    : "Não deu para guardar a marcação.";
        }
        if ("del".equals(action) && words.length == 3) {
            String next = WaypointList.remove(data, place, words[2]);
            return next.equals(data) || !set(next) ? "Não achei " + words[2] + " aqui." : "Apagado: " + words[2];
        }
        if ("rename".equals(action) && words.length == 4) {
            String next = WaypointList.rename(data, place, words[2], words[3]);
            return next.equals(data) || !set(next) ? "Não deu: confira se " + words[2] + " existe e "
                    + words[3] + " está livre." : "Agora é " + WaypointList.name(words[3]);
        }
        return HELP;
    }
}
