package com.yinclient.update;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.regex.Pattern;

/**
 * Programa à parte, iniciado quando o jogo fecha. Usa só o Java: nada do Minecraft está
 * disponível aqui.
 */
public final class Swap {

    private static final Pattern CLIENT_JAR = Pattern.compile("yinclient-(fabric-\\d+(\\.\\d+)*-)?\\d+(\\.\\d+)*\\.jar");
    private static final int ATTEMPTS = 240;
    private static final long PAUSE_MILLIS = 500;

    private Swap() {
    }

    static boolean isClientJar(String name) {
        return CLIENT_JAR.matcher(name).matches();
    }

    /** Argumentos: o arquivo em uso e o arquivo novo. */
    public static void main(String[] args) throws IOException, InterruptedException {
        // Sem System.exit: o Forge acusa a chamada em qualquer classe de mod.
        if (args.length != 2 || !replace(new File(args[0]), new File(args[1]), ATTEMPTS, PAUSE_MILLIS)) {
            System.out.println("A troca não foi feita; o jogo tenta de novo na próxima abertura.");
        }
    }

    /**
     * Espera o arquivo antigo ser liberado e põe o novo no lugar. Se o antigo continuar
     * preso, nada muda, e a próxima abertura do jogo tenta de novo.
     */
    static boolean replace(File old, File fresh, int attempts, long pause) throws IOException, InterruptedException {
        if (!fresh.isFile() || !isClientJar(fresh.getName()) || !isClientJar(old.getName())) {
            return false;
        }
        for (int i = 0; old.exists() && !old.delete(); i++) {
            if (i >= attempts) {
                return false;
            }
            Thread.sleep(pause);
        }
        File folder = old.getAbsoluteFile().getParentFile();
        File target = new File(folder, fresh.getName());
        // Duas versões na pasta impediriam o jogo de abrir.
        File[] others = folder.listFiles();
        if (others != null) {
            for (File other : others) {
                if (isClientJar(other.getName()) && !other.getName().equals(target.getName())) {
                    other.delete();
                }
            }
        }
        Files.move(fresh.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        return true;
    }
}
