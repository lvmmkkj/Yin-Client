package com.yinclient.module.impl.visual.cosmetics;

/** Lugar do corpo onde um cosmético é usado; um item por lugar. */
public enum Slot {

    CAPE("Capas", 0, "Nenhuma", "Lisa", "Degradê", "Listras", "Yin-Yang", "Galáxia", "Xadrez", "Chamas", "Ondas",
            "Aurora", "Coração", "Raio", "Circuito", "Pôr do sol", "Arco-íris", "Faixa central", "Moldura",
            "Estrela",
            "Bolinhas", "Tijolos", "Diagonal", "Lua", "Matrix", "Horizonte",
            "Nebulosa VIP", "Ouro VIP", "Diamante VIP", "Neon VIP",
            "Losangos", "Escamas", "Camuflagem", "Melancia", "Zebra", "Oceano", "Lava VIP", "Holograma VIP"),
    WINGS("Asas", 9, "Nenhuma", "Anjo", "Dragão", "Energia", "Fada", "Morcego", "Borboleta", "Mecânica", "Cristal",
            "Fênix",
            "Folhagem", "Ossos", "Gelo VIP", "Arco-íris VIP"),
    HEAD("Cabeça", 13, "Nenhum", "Auréola", "Coroa", "Cartola", "Chifres", "Orelhas de gato", "Boné",
            "Gorro de Natal", "Chapéu de bruxo", "Headset", "Orelhas de coelho", "Laço", "Tiara de flores",
            "Antenas", "Orelhas de raposa", "Chapéu de palha", "Coroa de gelo VIP",
            "Chapéu de chef", "Capacete viking", "Chapéu de festa", "Cogumelo", "Aro arco-íris VIP"),
    FACE("Rosto", 6, "Nenhum", "Óculos", "Thug Life", "Visor", "Máscara", "Monóculo", "Bigode", "Tapa-olho", "Óculos de coração",
            "Visor neon VIP",
            "Nariz de palhaço", "Barba", "Óculos 3D", "Bigodes de gato", "Olhos laser VIP"),
    BODY("Corpo", 6, "Nenhum", "Mochila", "Katana", "Escudo", "Cachecol", "Gravata", "Cauda",
            "Jetpack", "Prancha", "Violão", "Laço gigante", "Aljava"),
    AURA("Auras", 8, "Nenhuma", "Orbes", "Anel", "Neve", "Corações", "Chamas", "Estrelas", "Espiral", "Bolhas",
            "Folhas", "Notas musicais", "Raios VIP", "Galáxia VIP",
            "Chuva", "Vaga-lumes", "Confete", "Cubos", "Tornado VIP");

    /** Perfis antigos guardavam o estilo à parte; vira o item Pixel correspondente. */
    public static void migrateStyles(com.google.gson.JsonObject settings) {
        String[][] styled = {{"Asas", "asas"}, {"Acessório", "cabeça"}, {"Rosto", "rosto"}, {"Corpo", "corpo"},
                {"Aura", "auras"}};
        for (String[] each : styled) {
            com.google.gson.JsonElement style = settings.remove("Estilo: " + each[1]);
            com.google.gson.JsonElement item = settings.get(each[0]);
            if (style != null && item != null && "Pixel".equals(style.getAsString())) {
                String name = "Óculos escuros".equals(item.getAsString()) ? "Thug Life" : item.getAsString();
                settings.addProperty(each[0], name + " Pixel");
            }
        }
    }

    private final String title;
    private final String[] options;
    private final int real;

    /** Os {@code blocks} primeiros itens ganham, no fim da lista, uma versão Pixel. */
    Slot(String title, int blocks, String... names) {
        this.title = title;
        this.real = names.length;
        this.options = java.util.Arrays.copyOf(names, names.length + blocks);
        for (int i = 1; i <= blocks; i++) {
            options[real - 1 + i] = names[i] + " Pixel";
        }
    }

    public String title() {
        return title;
    }

    /** A primeira opção é sempre a de não usar nada. */
    public String[] options() {
        return options.clone();
    }

    public int count() {
        return options.length;
    }

    public String option(int index) {
        return options[index];
    }

    /** Verdadeiro para as versões em blocos. */
    public boolean pixel(int index) {
        return index >= real;
    }

    /** O desenho do item: a versão Pixel usa o mesmo número do original. */
    public int drawn(int index) {
        return pixel(index) ? index - real + 1 : index;
    }
}
