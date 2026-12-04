package com.yinclient.module.impl.visual.cosmetics;

/** Lugar do corpo onde um cosmético é usado; um item por lugar. */
public enum Slot {

    CAPE("Capas", "Nenhuma", "Lisa", "Degradê", "Listras", "Yin-Yang", "Galáxia", "Xadrez", "Chamas", "Ondas",
            "Aurora", "Coração", "Raio", "Circuito", "Pôr do sol", "Arco-íris", "Faixa central", "Moldura",
            "Estrela"),
    WINGS("Asas", "Nenhuma", "Anjo", "Dragão", "Energia", "Fada", "Morcego", "Borboleta", "Mecânica", "Cristal",
            "Fênix"),
    HEAD("Cabeça", "Nenhum", "Auréola", "Coroa", "Cartola", "Chifres", "Orelhas de gato", "Boné",
            "Gorro de Natal", "Chapéu de bruxo", "Headset", "Orelhas de coelho", "Laço", "Tiara de flores",
            "Antenas"),
    FACE("Rosto", "Nenhum", "Óculos", "Óculos escuros", "Visor", "Máscara", "Monóculo", "Bigode"),
    BODY("Corpo", "Nenhum", "Mochila", "Katana", "Escudo", "Cachecol", "Gravata", "Cauda"),
    AURA("Auras", "Nenhuma", "Orbes", "Anel", "Neve", "Corações", "Chamas", "Estrelas", "Espiral", "Bolhas");

    private final String title;
    private final String[] options;

    Slot(String title, String... options) {
        this.title = title;
        this.options = options;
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
}
