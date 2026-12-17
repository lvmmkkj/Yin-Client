package com.yinclient.staff.common;

import java.util.Locale;

/** Cargos da equipe, do menor para o maior. Quem decide o cargo é sempre o servidor. */
public enum Role {
    MEMBRO("", '7'),
    AJUDANTE("SUPORTE", 'e'),
    MODERADOR("MOD", '9'),
    GERENTE("GERENTE", 'd'),
    DESENVOLVEDOR("DEV", 'b'),
    DONO("ADMIN", 'c');

    private final String label;
    private final char color;

    Role(String label, char color) {
        this.label = label;
        this.color = color;
    }

    /** Nome curto do cargo, como aparece na etiqueta. */
    public String label() {
        return label;
    }

    /** Código de cor do jogo (0-9, a-f). */
    public char color() {
        return color;
    }

    public boolean isStaff() {
        return this != MEMBRO;
    }

    /**
     * Etiqueta com as cores do jogo. O cargo sempre aparece, para um texto personalizado
     * nunca fazer alguém parecer ter outro cargo.
     *
     * @param custom texto escolhido pelo membro da equipe, com {@code &} para cores
     */
    public String tag(String custom) {
        String base = "§" + color + "§l[" + label + "]§r";
        String extra = Wire.clean(custom, Wire.TAG_LENGTH).replaceAll("&([0-9a-fk-or])", "§$1");
        return extra.isEmpty() ? base : base + " §" + color + extra + "§r";
    }

    /** Só o texto personalizado, na cor do cargo; vazio quando não há. */
    public String custom(String text) {
        String clean = Wire.clean(text, Wire.TAG_LENGTH).replaceAll("&([0-9a-fk-or])", "\u00a7$1");
        return clean.isEmpty() ? "" : "\u00a7" + color + clean;
    }

    /** Cargo pelo nome, sem diferenciar maiúsculas; desconhecido vira membro. */
    public static Role parse(String text) {
        if (text != null) {
            String wanted = text.trim().toUpperCase(Locale.ROOT);
            for (Role role : values()) {
                if (role.name().equals(wanted)) {
                    return role;
                }
            }
            // Os nomes que aparecem para os jogadores também valem nos comandos.
            switch (wanted) {
                case "SUPORTE":
                    return AJUDANTE;
                case "MOD":
                    return MODERADOR;
                case "DEV":
                    return DESENVOLVEDOR;
                case "ADMIN":
                case "ADMINISTRADOR":
                case "FUNDADOR":
                    return DONO;
                default:
                    break;
            }
        }
        return MEMBRO;
    }
}
