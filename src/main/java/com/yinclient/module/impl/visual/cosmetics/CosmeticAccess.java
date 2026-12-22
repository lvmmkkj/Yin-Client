package com.yinclient.module.impl.visual.cosmetics;

import org.apache.logging.log4j.LogManager;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * Quem pode usar os cosméticos nesta instalação. As duas decisões ficam gravadas em disco e
 * valem para qualquer conta: o aceite das regras das capas e a suspensão, que é definitiva.
 */
public final class CosmeticAccess {

    public static final String RULES = "Imagens vulgares, pornográficas, violentas, de ódio ou que exponham "
            + "alguém são proibidas. Quem agir de má-fé perde para sempre o acesso a todos os cosméticos e passa "
            + "a aparecer com um ícone de X ao lado do nick.";

    /** Vem do servidor do client a cada conexão; nunca é gravado. */
    private static volatile boolean supporter;

    public static void supporter(boolean value) {
        supporter = value;
    }

    /** Itens terminados em VIP são de quem impulsiona o Discord ou apoia o client. */
    public static boolean unlocked(String option) {
        return supporter || !option.endsWith(" VIP");
    }

    private final File suspension;
    private final File acceptance;
    private boolean suspended;
    private boolean accepted;

    /** @param directory pasta de dados do client */
    public CosmeticAccess(File directory) {
        this.suspension = new File(directory, "cosmeticos-suspensos.txt");
        this.acceptance = new File(directory, "regras-das-capas.txt");
        this.suspended = suspension.isFile();
        this.accepted = acceptance.isFile();
    }

    public boolean isSuspended() {
        return suspended;
    }

    public boolean acceptedRules() {
        return accepted;
    }

    public void acceptRules() {
        accepted = true;
        write(acceptance, "Regras das capas aceitas.");
    }

    /** Retira o acesso desta instalação. Não há como desfazer pelo client. */
    public void suspend(String name) {
        suspended = true;
        write(suspension, "Acesso aos cosméticos retirado por mau uso: " + name);
    }

    private static void write(File file, String text) {
        try {
            Files.createDirectories(file.getParentFile().toPath());
            Files.write(file.toPath(), text.getBytes(Charset.forName("UTF-8")));
        } catch (IOException e) {
            LogManager.getLogger("YinClient").warn("Não foi possível gravar " + file.getName(), e);
        }
    }
}
