package com.yinclient.module.hud;

import java.util.ArrayList;
import java.util.List;

/**
 * Distribui os elementos pela tela sem sobreposição, escolhendo uma escala que caiba na
 * resolução atual. Só faz contas: quem mede e move os elementos é o {@link HudArranger}.
 */
public final class HudLayout {

    /** Região da tela em que um elemento é empilhado. */
    public enum Zone {
        /** Coluna da esquerda, de cima para baixo. */
        LEFT,
        /** Coluna da direita, de cima para baixo. */
        RIGHT,
        /** Canto inferior direito, de baixo para cima. */
        RIGHT_BOTTOM,
        /** Alto da tela, no meio. */
        TOP,
        /** Abaixo da mira, acima da barra de itens; lado a lado quando empilhar não cabe. */
        LOW,
        /** Já tem lugar: não é movido, mas os outros procuram não cobri-lo. */
        FIXED
    }

    public static final class Item {
        final Zone zone;
        /** Tamanho sem escala. */
        private final int naturalWidth;
        private final int naturalHeight;
        public int x;
        public int y;
        public int width;
        public int height;

        /** Um elemento que fica onde está. */
        public static Item fixed(int x, int y, int width, int height) {
            Item item = new Item(Zone.FIXED, width, height);
            item.x = x;
            item.y = y;
            item.width = width;
            item.height = height;
            return item;
        }

        public Item(Zone zone, int naturalWidth, int naturalHeight) {
            this.zone = zone;
            this.naturalWidth = naturalWidth;
            this.naturalHeight = naturalHeight;
        }
    }

    /** A escala da interface do jogo; 0 nas contas sem jogo. */
    public static double gui;

    private static final int MARGIN = 3;
    private static final int GAP = 3;
    /** Faixa de baixo, onde ficam o chat e a barra de itens. */
    private static final int CHAT = 40;
    private static final int HOTBAR = 52;
    private static final double SMALLEST = 0.5;
    /** Quantos décimos a escala pode cair só para desviar dos elementos fixos. */
    private static final int AVOIDING = 3;

    private HudLayout() {
    }

    /** Escala que agrada em uma tela dessa altura, em pixels da interface. */
    static double preferredScale(int screenHeight) {
        if (screenHeight < 300) {
            return 0.8;
        }
        if (screenHeight < 420) {
            return 0.9;
        }
        return screenHeight < 700 ? 1.0 : 1.2;
    }

    /**
     * Posiciona os itens, reduzindo a escala até nada se sobrepor.
     *
     * @return a escala escolhida; em telas minúsculas, a menor, mesmo que ainda aperte.
     */
    public static double arrange(List<Item> items, int screenWidth, int screenHeight) {
        int tenths = (int) Math.round(preferredScale(screenHeight) * 10);
        int smallest = (int) Math.round(SMALLEST * 10);
        List<Item> movable = new ArrayList<Item>();
        for (Item item : items) {
            if (item.zone != Zone.FIXED) {
                movable.add(item);
            }
        }
        if (movable.size() < items.size()) {
            for (int tried = tenths; tried >= Math.max(smallest, tenths - AVOIDING); tried--) {
                place(items, screenWidth, screenHeight, tried / 10.0);
                if (fits(items, screenWidth, screenHeight)) {
                    return tried / 10.0;
                }
            }
            // Desviar custaria legibilidade demais: melhor sobrepor um fixo do que encolher tudo.
            items = movable;
        }
        for (; tenths > smallest; tenths--) {
            place(items, screenWidth, screenHeight, tenths / 10.0);
            if (fits(items, screenWidth, screenHeight)) {
                return tenths / 10.0;
            }
        }
        place(items, screenWidth, screenHeight, SMALLEST);
        return SMALLEST;
    }

    private static void place(List<Item> items, int screenWidth, int screenHeight, double scale) {
        // O mesmo arredondamento do desenho, ou o espaço reservado não bate com o ocupado.
        scale = HudPosition.crisp(scale, gui);
        for (Item item : items) {
            if (item.zone != Zone.FIXED) {
                item.width = (int) Math.ceil(item.naturalWidth * scale);
                item.height = (int) Math.ceil(item.naturalHeight * scale);
            }
        }
        // O canto de baixo vem primeiro: a coluna da direita precisa parar acima dele.
        int bottom = screenHeight - MARGIN;
        for (Item item : items) {
            if (item.zone == Zone.RIGHT_BOTTOM) {
                bottom -= item.height;
                item.x = screenWidth - MARGIN - item.width;
                item.y = bottom;
                bottom -= GAP;
            }
        }
        column(items, Zone.LEFT, screenWidth, screenHeight - CHAT, screenHeight - CHAT);
        column(items, Zone.RIGHT, screenWidth, bottom, screenHeight - CHAT);
        center(items, Zone.TOP, screenWidth, MARGIN);
        int low = (int) (screenHeight * 0.6);
        if (stacked(items, Zone.LOW) <= screenHeight - HOTBAR - low) {
            center(items, Zone.LOW, screenWidth, low);
        } else {
            rows(items, Zone.LOW, screenWidth, low);
        }
    }

    /** A altura da região com um item em cima do outro. */
    private static int stacked(List<Item> items, Zone zone) {
        int height = -GAP;
        for (Item item : items) {
            if (item.zone == zone) {
                height += item.height + GAP;
            }
        }
        return Math.max(0, height);
    }

    /** Coloca os itens lado a lado, em linhas centralizadas que não invadem as laterais. */
    private static void rows(List<Item> items, Zone zone, int screenWidth, int from) {
        int limit = screenWidth * 3 / 5;
        List<Item> row = new ArrayList<Item>();
        int width = 0;
        int y = from;
        for (Item item : items) {
            if (item.zone != zone) {
                continue;
            }
            if (!row.isEmpty() && width + GAP + item.width > limit) {
                y += line(row, width, screenWidth, y) + GAP;
                row.clear();
                width = 0;
            }
            width += (row.isEmpty() ? 0 : GAP) + item.width;
            row.add(item);
        }
        line(row, width, screenWidth, y);
    }

    /** @return a altura da linha posicionada */
    private static int line(List<Item> row, int width, int screenWidth, int y) {
        int x = (screenWidth - width) / 2;
        int height = 0;
        for (Item item : row) {
            item.x = x;
            item.y = y;
            x += item.width + GAP;
            height = Math.max(height, item.height);
        }
        return height;
    }

    /** Empilha uma lateral, abrindo outra coluna mais para dentro quando a primeira enche. */
    private static void column(List<Item> items, Zone zone, int screenWidth, int firstLimit, int otherLimit) {
        int used = 0;
        int widest = 0;
        int y = MARGIN;
        int limit = firstLimit;
        for (Item item : items) {
            if (item.zone != zone) {
                continue;
            }
            if (y + item.height > limit && y > MARGIN) {
                used += widest + GAP;
                widest = 0;
                y = MARGIN;
                limit = otherLimit;
            }
            item.x = zone == Zone.LEFT ? MARGIN + used : screenWidth - MARGIN - used - item.width;
            item.y = y;
            widest = Math.max(widest, item.width);
            y += item.height + GAP;
        }
    }

    private static void center(List<Item> items, Zone zone, int screenWidth, int from) {
        int y = from;
        for (Item item : items) {
            if (item.zone == zone) {
                item.x = (screenWidth - item.width) / 2;
                item.y = y;
                y += item.height + GAP;
            }
        }
    }

    static boolean fits(List<Item> items, int screenWidth, int screenHeight) {
        for (int i = 0; i < items.size(); i++) {
            Item a = items.get(i);
            if (a.zone != Zone.FIXED
                    && (a.x < 0 || a.y < 0 || a.x + a.width > screenWidth || a.y + a.height > screenHeight)) {
                return false;
            }
            // A mira fica livre, e a barra de itens também.
            if (a.zone == Zone.TOP && a.y + a.height > screenHeight * 0.44
                    || a.zone == Zone.LOW && a.y + a.height > screenHeight - HOTBAR) {
                return false;
            }
            for (int j = i + 1; j < items.size(); j++) {
                Item b = items.get(j);
                if (a.zone == Zone.FIXED && b.zone == Zone.FIXED) {
                    continue;
                }
                if (a.x < b.x + b.width && b.x < a.x + a.width && a.y < b.y + b.height && b.y < a.y + a.height) {
                    return false;
                }
            }
        }
        return true;
    }
}
