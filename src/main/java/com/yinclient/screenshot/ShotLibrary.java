package com.yinclient.screenshot;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Capturas salvas pelo jogo. Excluir só move para uma subpasta, de onde dá para recuperar. */
public final class ShotLibrary {

    public static final String TRASH = "excluidas";

    private ShotLibrary() {
    }

    /** As capturas mais recentes primeiro. */
    public static List<File> recent(File directory, int limit) {
        File[] files = directory.listFiles();
        List<File> result = new ArrayList<File>();
        if (files == null) {
            return result;
        }
        final Map<File, Long> times = new HashMap<File, Long>();
        for (File file : files) {
            if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
                times.put(file, file.lastModified());
                result.add(file);
            }
        }
        Collections.sort(result, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                int byTime = times.get(b).compareTo(times.get(a));
                return byTime != 0 ? byTime : b.getName().compareTo(a.getName());
            }
        });
        return result.size() > limit ? new ArrayList<File>(result.subList(0, limit)) : result;
    }

    /** @return onde o arquivo ficou, sem sobrescrever outro já excluído. */
    public static File discard(File file) throws IOException {
        File trash = new File(file.getParentFile(), TRASH);
        Files.createDirectories(trash.toPath());
        String name = file.getName();
        File target = new File(trash, name);
        for (int i = 2; target.exists(); i++) {
            target = new File(trash, i + "-" + name);
        }
        Files.move(file.toPath(), target.toPath());
        return target;
    }
}
