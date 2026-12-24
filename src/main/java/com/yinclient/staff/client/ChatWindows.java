package com.yinclient.staff.client;

import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;
import com.yinclient.setting.StringSetting;
import com.yinclient.staff.common.ChatText;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Os chats à parte, no modelo do LabyMod: janelas arrastáveis com abas, menu no botão direito e o
 * assistente "Nova aba" em três passos. Tudo é desenhado aqui com {@link Paint}, então as duas edições
 * ficam iguais; os valores são opções comuns, guardadas no perfil.
 */
public final class ChatWindows {

    /** O que cada edição sabe desenhar. */
    public interface Paint {
        void fill(int x, int y, int width, int height, int argb);

        void text(String text, int x, int y, int argb);

        /** Uma linha de chat, com as cores e o ícone de cargo dela. */
        void line(String text, int x, int y);

        int width(String text);

        List<String> wrap(String text, int width);
    }

    /** O tamanho do chat do jogo, como o próprio jogo guarda: de 0 a 1. */
    public interface Size {
        /** {@link #SCALE}, {@link #WIDE} ou {@link #TALL}. */
        double get(int which);

        void set(int which, double value);

        /** Distância do fim do chat até a base da tela. */
        int bottom();

        /** Grava as opções, ao soltar o canto. */
        void done();
    }

    public static final int SCALE = 0;
    public static final int WIDE = 1;
    public static final int TALL = 2;
    public Size size;
    /** Marca da mensagem destacada no chat do servidor. */
    public static final String MARK = "\u00a76\u00a7l\u00bb \u00a7r";
    private boolean sizing;
    private boolean sizeWasDown = true;

    public static final int MAX = 6;
    /** Altura da barra de abas. */
    public static final int BAR = 13;
    private static final int ROW = 9;
    private static final int HANDLE = 8;
    private static final int HISTORY = 60;

    private static final int PANEL = 0xFF161A24;
    private static final int BOX = 0xFF222735;
    private static final int BOX_HOVER = 0xFF2C3345;
    private static final int FIELD = 0xFF090B11;
    private static final int LINE = 0xFF2F3648;
    private static final int ACCENT = 0xFF3D5AE8;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8B93A7;
    private static final int DANGER = 0xFFFF6B6B;
    private static final int HIGHLIGHT = 0x55FFD479;

    /** O que uma aba junta. O primeiro campo é o que fica no perfil. */
    private enum Kind {
        OFF("Desligada", "", ""),
        ALL("Chat inteiro", "Chat inteiro", "Todas as mensagens do servidor."),
        MENTIONS("Menções a mim", "Menções a mim", "Mensagens que citam você."),
        PLAYER("De um jogador", "De um jogador", "Mensagens destes jogadores."),
        CONTAINS("Filtro do servidor", "Contém", "Mensagens com uma destas palavras."),
        TAG("Tag de canal", "Tag de canal", "Mensagens que começam com este texto."),
        PLAYERS("Só jogadores", "Só jogadores", "Mensagens de jogadores, sem as do servidor."),
        SERVER("Mensagens do servidor", "Do servidor", "Mensagens sem um jogador como remetente."),
        DIRECT("Mensagens privadas", "Privadas", "/msg recebidas e enviadas. Vazio: todas."),
        CUSTOM("Regra personalizada", "Regra própria", "Com estas palavras e sem as ignoradas."),
        GLOBAL("Yin Global", "Yin Global", "O chat global do Yin."),
        STAFF("Staff", "Staff", "O chat da equipe.");

        final String stored;
        final String label;
        final String about;

        Kind(String stored, String label, String about) {
            this.stored = stored;
            this.label = label;
            this.about = about;
        }

        boolean typed() {
            return this == PLAYER || this == CONTAINS || this == TAG || this == DIRECT || this == CUSTOM;
        }

        boolean needsValue() {
            return typed() && this != DIRECT;
        }

        boolean yin() {
            return this == GLOBAL || this == STAFF;
        }

        static Kind of(String stored) {
            for (Kind kind : values()) {
                if (kind.stored.equals(stored)) {
                    return kind;
                }
            }
            return OFF;
        }
    }

    private static final class Tab {
        ModeSetting source;
        StringSetting words;
        BooleanSetting hide;
        StringSetting name;
        StringSetting ignore;
        BooleanSetting sound;
        BooleanSetting highlight;
        NumberSetting group;
        /** Última mensagem já vista, para contar as não lidas. */
        long seen;
        boolean quiet;
        /** As mensagens que a aba junta, refeitas só quando algo muda. */
        List<Message> found;
        String foundFor;

        Kind kind() {
            return Kind.of(source.get());
        }
    }

    private static final class Window {
        /** Onde a janela está na tela, só com o chat aberto. */
        int[] area;
        double scale = 1;
        int active;
        int buttons;
        /** Onde cair quando uma aba é arrastada para fora de outra janela. */
        int[] place;
    }

    private static final class Message {
        String plain;
        String formatted;
        /** Quem falou, decidido na chegada: o jogador pode sair depois. */
        String from;
        long number;
    }

    /** Uma área clicável do que foi desenhado por último. */
    private static final class Hit {
        final int x;
        final int y;
        final int width;
        final int height;
        final Runnable action;

        Hit(int x, int y, int width, int height, Runnable action) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.action = action;
        }

        boolean contains(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    /** O que está sendo montado no assistente; só vale depois de "Criar aba". */
    private static final class Draft {
        Tab editing;
        int step = 1;
        Kind kind = Kind.CONTAINS;
        String value = "";
        String ignore = "";
        String name = "";
        boolean keep = true;
        boolean sound;
        boolean highlight;
        int group;
        boolean newWindow;
        /** Campo que recebe o que se digita: 0 valor, 1 ignorar, 2 nome. */
        int focus;
    }

    private final GlobalChat chat;
    private final List<Tab> tabs = new ArrayList<Tab>();
    private final Window[] windows = new Window[MAX];
    private final List<Message> history = new ArrayList<Message>();
    private final List<List<Hit>> bars = new ArrayList<List<Hit>>();
    private final List<Hit> hits = new ArrayList<Hit>();
    private long count;
    private String me = "";
    private boolean chime;
    private boolean wantsScreen;
    private String server;

    private Draft draft;
    private Tab menuTab;
    /** O menu da aba "Servidor", que não é uma das abas das janelas. */
    private boolean serverMenu;
    /** O lugar do chat do servidor; o nome começa com "Janela " para não aparecer no menu do módulo. */
    private final NumberSetting serverX = new NumberSetting("Janela do servidor: lado", 0, 0, 4000, 1);
    private final NumberSetting serverUp = new NumberSetting("Janela do servidor: altura", 0, 0, 4000, 1);
    private final BooleanSetting serverSound = new BooleanSetting("Janela do servidor: som de menção", true);
    private final BooleanSetting serverMark = new BooleanSetting("Janela do servidor: destacar", true);
    private final StringSetting serverWords = new StringSetting("Janela do servidor: palavras", "", 100);
    private boolean typingWords;
    private boolean highlight;
    private static ChatWindows shown;
    private int[] grab;
    private boolean dragged;
    private boolean pointerWasDown = true;
    private int[] menuAt;
    /** O menu aberto pelo "x" da aba: só confirma a exclusão. */
    private boolean confirm;
    private int[] overlay;

    private Window held;
    private Tab heldTab;
    private boolean resizing;
    private boolean moved;
    private boolean rearranged;
    private String opened;
    private Runnable pressedAction;
    private int pressX;
    private int pressY;
    private int grabX;
    private int grabY;

    ChatWindows(GlobalChat chat) {
        this.chat = chat;
        shown = this;
        for (int i = 0; i < MAX; i++) {
            windows[i] = new Window();
            bars.add(new ArrayList<Hit>());
        }
    }

    // ---------- Opções e mensagens ----------

    /** As opções de uma aba, para a edição registrar no módulo e entregar de volta a {@link #add}. */
    public static List<Setting<?>> settings(int number) {
        String prefix = "Janela " + number;
        String[] modes = new String[Kind.values().length];
        for (int i = 0; i < modes.length; i++) {
            modes[i] = Kind.values()[i].stored;
        }
        return Arrays.<Setting<?>>asList(new ModeSetting(prefix, Kind.OFF.stored, modes),
                new StringSetting(prefix + ": palavras", "", 100),
                new BooleanSetting(prefix + ": tirar do chat", false), new StringSetting(prefix + ": nome", "", 24),
                new StringSetting(prefix + ": ignorar", "", 100), new BooleanSetting(prefix + ": som", false),
                new BooleanSetting(prefix + ": destacar", false),
                new NumberSetting(prefix + ": janela", number, 0, MAX, 1));
    }

    public void add(List<Setting<?>> settings) {
        Tab tab = new Tab();
        tab.source = (ModeSetting) settings.get(0);
        tab.words = (StringSetting) settings.get(1);
        tab.hide = (BooleanSetting) settings.get(2);
        tab.name = (StringSetting) settings.get(3);
        tab.ignore = (StringSetting) settings.get(4);
        tab.sound = (BooleanSetting) settings.get(5);
        tab.highlight = (BooleanSetting) settings.get(6);
        tab.group = (NumberSetting) settings.get(7);
        tabs.add(tab);
    }

    private static final Pattern ICONS = Pattern.compile("[\\uE001-\\uE005\\uF8E1-\\uF8E6]");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final Pattern SPEECH = Pattern.compile("^(.{0,48}?)(?:: |» |→ |➜ |⇨ |-> |> )");
    private static final Pattern DIRECT = Pattern.compile(
            "(?i)(sussurr|whisper|\\[pm\\]|\\[msg\\]|\\bmsg\\b|^(de|para|from|to)\\s+\\S+\\s*:)");

    /**
     * O nick de quem falou, ou vazio numa mensagem do servidor.
     *
     * @param online os jogadores do Tab: "Players online: 5" não é alguém falando
     */
    static String sender(String plain, java.util.Collection<String> online) {
        Matcher speech = SPEECH.matcher(plain);
        String found = "";
        if (speech.find()) {
            Matcher name = NAME.matcher(speech.group(1));
            while (name.find()) {
                for (String player : online) {
                    if (player.equalsIgnoreCase(name.group())) {
                        found = name.group();
                        break;
                    }
                }
            }
        }
        return found;
    }

    private static boolean listed(String values, String one) {
        for (String value : values.split(",")) {
            if (value.trim().equalsIgnoreCase(one) && !one.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean matches(Kind kind, String value, String ignore, Message message, String me) {
        String plain = message.plain;
        String from = message.from;
        switch (kind) {
            case ALL:
                return true;
            case MENTIONS:
                return !me.isEmpty() && !from.equalsIgnoreCase(me) && ChatText.matches(me, plain);
            case PLAYER:
                return listed(value, from);
            case CONTAINS:
                return ChatText.matches(value, plain);
            case CUSTOM:
                return ChatText.matches(value, plain) && !ChatText.matches(ignore, plain);
            case TAG:
                for (String tag : value.split(",")) {
                    if (!tag.trim().isEmpty() && plain.toLowerCase(java.util.Locale.ROOT)
                            .startsWith(tag.trim().toLowerCase(java.util.Locale.ROOT))) {
                        return true;
                    }
                }
                return false;
            case PLAYERS:
                return !from.isEmpty();
            case SERVER:
                return from.isEmpty();
            case DIRECT:
                return DIRECT.matcher(plain).find() && (value.trim().isEmpty() || ChatText.matches(value, plain));
            default:
                return false;
        }
    }

    private boolean matches(Tab tab, Message message) {
        return matches(tab.kind(), tab.words.get(), tab.ignore.get(), message, me);
    }

    private List<Message> found(Tab tab) {
        String key = count + "|" + tab.kind() + "|" + me + "|" + tab.words.get() + "|" + tab.ignore.get();
        if (!key.equals(tab.foundFor)) {
            tab.foundFor = key;
            tab.found = new ArrayList<Message>();
            for (Message message : history) {
                if (matches(tab, message)) {
                    tab.found.add(message);
                }
            }
        }
        return tab.found;
    }

    /** O servidor em que se está, ou {@code null} fora de um mundo: mensagens não passam de um para outro. */
    public void server(String address) {
        if (address == null ? server != null : !address.equals(server)) {
            server = address;
            history.clear();
            for (Tab tab : tabs) {
                tab.foundFor = null;
            }
        }
    }

    /**
     * Guarda uma mensagem do servidor para as abas.
     *
     * @return verdadeiro se ela deve sair do chat principal
     */
    public boolean receive(String plain, String formatted, String player, java.util.Collection<String> online) {
        me = player == null ? "" : player;
        Message message = new Message();
        // 4: o servidor não desenha ícones de cargo aqui.
        message.plain = ICONS.matcher(plain).replaceAll("");
        message.formatted = ICONS.matcher(formatted).replaceAll("");
        message.from = sender(message.plain, online);
        message.number = ++count;
        history.add(message);
        if (history.size() > HISTORY) {
            history.remove(0);
        }
        // As palavras escolhidas valem até nas próprias mensagens; o próprio nick, só nas dos outros.
        boolean mention = hasWord(message.plain, serverWords.get()) || !me.isEmpty() && !message.from.isEmpty()
                && !me.equalsIgnoreCase(message.from) && GlobalChat.mentions(message.plain, me);
        highlight = mention && serverMark.get();
        chime |= mention && serverSound.get();
        if (highlight) {
            message.formatted = MARK + message.formatted;
        }
        boolean hide = false;
        for (Tab tab : tabs) {
            if (tab.kind() != Kind.OFF && matches(tab, message)) {
                hide |= tab.hide.get();
                chime |= tab.sound.get();
            }
        }
        return hide;
    }

    /** As palavras destacadas, escolhidas no menu do chat do servidor. */
    String words() {
        return serverMark.get() ? serverWords.get() : "";
    }

    /** O canto de cima do chat do servidor: puxar muda a largura e a altura, como nas outras janelas. */
    public void resizeServer(Paint paint, boolean down, int mouseX, int mouseY, int screenHeight) {
        if (size == null || overlayOpen()) {
            return;
        }
        double scale = Math.max(0.1, size.get(SCALE));
        int wide = (int) (size.get(WIDE) * 280 + 40);
        int tall = (int) ((size.get(TALL) * 160 + 20) * scale);
        int left = shiftX() + 2;
        int base = screenHeight - size.bottom() + shiftY();
        int right = left + wide + 4;
        int top = base - tall;
        if (!down) {
            if (sizing) {
                sizing = false;
                size.done();
            }
        } else if (!sizeWasDown && Math.abs(mouseX - right) <= 6 && Math.abs(mouseY - top) <= 6
                && !covers(mouseX, mouseY)) {
            sizing = true;
        }
        sizeWasDown = down;
        if (sizing) {
            size.set(WIDE, fraction(mouseX - left - 4 - 40, 280));
            size.set(TALL, fraction((base - mouseY) / scale - 20, 160));
        }
        paint.fill(right - 6, top, 6, 2, 0xC0FFFFFF);
        paint.fill(right - 2, top + 2, 2, 4, 0xC0FFFFFF);
    }

    private static double fraction(double value, double whole) {
        return Math.round(Math.max(0, Math.min(1, value / whole)) * 100) / 100.0;
    }

    /** Alguma das palavras, separadas por vírgula, aparece na mensagem. */
    static boolean hasWord(String plain, String words) {
        String text = plain.toLowerCase(java.util.Locale.ROOT);
        for (String word : words.split(",")) {
            if (!word.trim().isEmpty() && text.contains(word.trim().toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** Verdadeiro uma vez quando a última mensagem recebida deve ganhar a marca de destaque. */
    public boolean takeHighlight() {
        boolean was = highlight;
        highlight = false;
        return was;
    }

    /** Verdadeiro uma vez quando uma aba com som recebeu mensagem. */
    public boolean takeChime() {
        boolean was = chime;
        chime = false;
        return was;
    }

    /** Verdadeiro uma vez quando uma janela pede o menu ou o assistente, que moram na tela do Yin. */
    public boolean takeScreenRequest() {
        boolean was = wantsScreen;
        wantsScreen = false;
        return was;
    }

    /** Verdadeiro quando há abas nesta janela; o elemento de HUD dela fica ligado. */
    public boolean used(int number) {
        return !in(number).isEmpty();
    }

    private List<Tab> in(int number) {
        List<Tab> result = new ArrayList<Tab>();
        for (Tab tab : tabs) {
            if (tab.kind() != Kind.OFF && tab.group.get().intValue() == number) {
                result.add(tab);
            }
        }
        return result;
    }

    private String title(Tab tab) {
        String chosen = tab.name.get().trim();
        return chosen.isEmpty() ? tab.kind().label : chosen;
    }

    private List<String> lines(Tab tab) {
        List<String> result = new ArrayList<String>();
        if (tab.kind().yin()) {
            for (GlobalChat.Line line : chat.shown(tab.kind() == Kind.STAFF ? GlobalChat.STAFF : GlobalChat.GLOBAL)) {
                result.add(line.text);
            }
        } else {
            for (Message message : found(tab)) {
                result.add(message.formatted);
            }
        }
        return result;
    }

    private int unread(Tab tab) {
        int unread = 0;
        if (!tab.quiet && !tab.kind().yin()) {
            for (Message message : found(tab)) {
                if (message.number > tab.seen) {
                    unread++;
                }
            }
        }
        return unread;
    }

    // ---------- Janelas ----------

    /** Uma faixa com os cantos cortados, como as caixas do LabyMod. */
    private static void box(Paint paint, int x, int y, int width, int height, int argb) {
        paint.fill(x + 1, y, width - 2, 1, argb);
        paint.fill(x, y + 1, width, height - 2, argb);
        paint.fill(x + 1, y + height - 1, width - 2, 1, argb);
    }

    private static String cut(Paint paint, String text, int width) {
        String result = text;
        while (result.length() > 1 && paint.width(result) > width) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    /**
     * Desenha a janela a partir de (0, 0): abas em cima, mensagens embaixo.
     *
     * @param open    com o chat aberto a barra de abas aparece
     * @param preview no editor de HUD, mesmo vazia
     * @param back    fundo das linhas
     */
    public void paint(int number, Paint paint, int width, int rows, boolean open, boolean preview, int back) {
        final Window window = windows[number - 1];
        List<Hit> bar = bars.get(number - 1);
        bar.clear();
        List<Tab> inside = in(number);
        if (inside.isEmpty() && !preview) {
            return;
        }
        window.active = Math.max(0, Math.min(window.active, inside.size() - 1));
        Tab active = inside.isEmpty() ? null : inside.get(window.active);
        List<String> wrapped = new ArrayList<String>();
        List<Boolean> marked = new ArrayList<Boolean>();
        if (active != null) {
            List<String> all = lines(active);
            for (int i = all.size() - 1; i >= 0 && wrapped.size() < rows; i--) {
                List<String> parts = new ArrayList<String>();
                for (String part : all.get(i).split("\n")) {
                    parts.addAll(paint.wrap(part, width - 6));
                }
                wrapped.addAll(0, parts);
                // "§e§l@" é como o chat do Yin marca o próprio nick.
                String line = all.get(i);
                marked.addAll(0, java.util.Collections.nCopies(parts.size(), line.startsWith(MARK)
                        || line.contains("\u00a7e\u00a7l@") || hasWord(ChatText.visible(line), words())));
            }
            while (wrapped.size() > rows) {
                wrapped.remove(0);
                marked.remove(0);
            }
            active.seen = count;
        }
        int height = BAR + rows * ROW;
        if (open || preview) {
            paint.fill(0, 0, width, BAR, 0xC0090B11);
            paint.fill(0, BAR, width, rows * ROW, 0x40000000);
            // Os nomes encolhem até as abas e o "+" caberem na janela.
            int cap = width;
            int pad = 5;
            while (tabsWidth(paint, inside, window.active, cap, pad) > width - 13) {
                if (cap > 6) {
                    cap -= 2;
                } else if (pad > 1) {
                    pad--;
                } else {
                    break;
                }
            }
            int x = 0;
            for (int i = 0; i < inside.size(); i++) {
                final Tab tab = inside.get(i);
                final int index = i;
                boolean on = i == window.active;
                int unread = on ? 0 : unread(tab);
                String label = cut(paint, title(tab), cap)
                        + (unread > 0 && cap > 40 ? " (" + Math.min(99, unread) + ")" : "");
                int wide = paint.width(label) + 2 * pad + (on ? 22 : 0);
                if (on) {
                    paint.fill(x, 0, wide, BAR, 0xE0222735);
                    paint.fill(x, 0, wide, 1, ACCENT);
                }
                paint.text(label, x + pad, 3, on || unread > 0 ? TEXT : MUTED);
                if (on) {
                    paint.text("\u270E", x + wide - 21, 3, MUTED);
                    paint.text("x", x + wide - 9, 3, DANGER);
                    final int right = x + wide;
                    bar.add(new Hit(x + wide - 11, 0, 11, BAR, new Runnable() {
                        @Override
                        public void run() {
                            menuTab = tab;
                            confirm = true;
                            int[] area = window.area;
                            menuAt = area == null ? new int[]{0, 0}
                                    : new int[]{area[0] + (int) (right * window.scale) - 10, area[1] + BAR};
                            wantsScreen = true;
                        }
                    }));
                    bar.add(new Hit(x + wide - 23, 0, 12, BAR, new Runnable() {
                        @Override
                        public void run() {
                            editTab(tab);
                        }
                    }));
                }
                bar.add(new Hit(x, 0, wide, BAR, new TabAction(window, index, tab)));
                x += wide + 1;
            }
            paint.text("+", x + 4, 3, TEXT);
            final int group = number;
            bar.add(new Hit(x, 0, 13, BAR, new Runnable() {
                @Override
                public void run() {
                    newTab(group, false);
                }
            }));
            paint.fill(width - 6, height - 2, 6, 2, 0xC0FFFFFF);
            paint.fill(width - 2, height - 6, 2, 4, 0xC0FFFFFF);
        }
        if (wrapped.isEmpty() && (open || preview)) {
            paint.text("Nenhuma mensagem ainda.", 3, height - ROW, MUTED);
        }
        int y = height - wrapped.size() * ROW;
        for (int i = 0; i < wrapped.size(); i++) {
            String line = wrapped.get(i);
            if (back >>> 24 != 0) {
                paint.fill(0, y, width, ROW, back);
            }
            if (marked.get(i) || active != null && active.highlight.get()) {
                paint.fill(0, y, width, ROW, HIGHLIGHT);
            }
            paint.line(line, 3, y + 1);
            y += ROW;
        }
    }

    private int tabsWidth(Paint paint, List<Tab> inside, int active, int cap, int pad) {
        int total = 0;
        for (int i = 0; i < inside.size(); i++) {
            int unread = i == active || cap <= 40 ? 0 : unread(inside.get(i));
            String label = cut(paint, title(inside.get(i)), cap)
                    + (unread > 0 ? " (" + Math.min(99, unread) + ")" : "");
            total += paint.width(label) + 2 * pad + (i == active ? 22 : 0) + 1;
        }
        return total;
    }

    /** Clicar numa aba a seleciona; arrastar uma de várias a tira da janela. */
    private static final class TabAction implements Runnable {
        final Window window;
        final int index;
        final Tab tab;

        TabAction(Window window, int index, Tab tab) {
            this.window = window;
            this.index = index;
            this.tab = tab;
        }

        @Override
        public void run() {
            window.active = index;
        }
    }

    private int freeWindow() {
        for (int number = 1; number <= MAX; number++) {
            if (in(number).isEmpty()) {
                return number;
            }
        }
        return 1;
    }

    private int barUnder(Window except, int x, int y) {
        for (int i = 0; i < MAX; i++) {
            Window other = windows[i];
            if (other != except && other.area != null && used(i + 1) && x >= other.area[0]
                    && x < other.area[0] + other.area[2] && y >= other.area[1]
                    && y < other.area[1] + BAR * other.scale) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * O mouse sobre uma janela, chamado a cada quadro dela.
     *
     * @param area    {x, y, largura, altura} na tela
     * @param pointer {x, y, botões: 1 esquerdo, 2 direito} com o chat aberto, ou {@code null}
     * @return o novo {x, y, largura, altura} quando a janela se move ou muda de tamanho
     */
    public int[] pointer(int number, int[] area, double scale, int[] pointer) {
        Window window = windows[number - 1];
        window.area = pointer == null ? null : area;
        window.scale = scale;
        if (pointer == null || overlayOpen()) {
            window.buttons = pointer == null ? 0 : pointer[2];
            if (held == window) {
                held = null;
            }
            return null;
        }
        int x = pointer[0];
        int y = pointer[1];
        int pressed = pointer[2] & ~window.buttons;
        boolean down = (pointer[2] & 1) != 0;
        window.buttons = pointer[2];
        if (window.place != null) {
            int[] placed = {window.place[0], window.place[1], area[2], area[3]};
            window.place = null;
            return placed;
        }
        boolean inside = x >= area[0] && x < area[0] + area[2] && y >= area[1] && y < area[1] + area[3];
        int localX = (int) ((x - area[0]) / scale);
        int localY = (int) ((y - area[1]) / scale);
        if ((pressed & 2) != 0 && inside) {
            for (Hit hit : bars.get(number - 1)) {
                if (hit.action instanceof TabAction && hit.contains(localX, localY)) {
                    menuTab = ((TabAction) hit.action).tab;
                    confirm = false;
                    menuAt = new int[]{x, y};
                    wantsScreen = true;
                    return null;
                }
            }
        }
        if ((pressed & 1) != 0 && inside && held == null) {
            if (x >= area[0] + area[2] - HANDLE && y >= area[1] + area[3] - HANDLE) {
                held = window;
                resizing = true;
                heldTab = null;
                pressedAction = null;
                grabX = area[0] + area[2] - x;
                grabY = area[1] + area[3] - y;
            } else if (localY < BAR) {
                held = window;
                resizing = false;
                moved = false;
                heldTab = null;
                pressedAction = null;
                for (Hit hit : bars.get(number - 1)) {
                    if (hit.contains(localX, localY)) {
                        pressedAction = hit.action;
                        if (hit.action instanceof TabAction && in(number).size() > 1) {
                            heldTab = ((TabAction) hit.action).tab;
                        }
                        break;
                    }
                }
                pressX = x;
                pressY = y;
                grabX = x - area[0];
                grabY = y - area[1];
            }
        }
        if (held != window) {
            return null;
        }
        moved |= Math.abs(x - pressX) + Math.abs(y - pressY) > 4;
        if (down) {
            if (resizing) {
                return new int[]{area[0], area[1], x - area[0] + grabX, y - area[1] + grabY};
            }
            return heldTab == null && moved ? new int[]{x - grabX, y - grabY, area[2], area[3]} : null;
        }
        // Soltou.
        held = null;
        rearranged |= resizing || moved;
        if (resizing) {
            return null;
        }
        if (!moved) {
            if (pressedAction != null) {
                pressedAction.run();
            }
            return null;
        }
        int target = barUnder(window, x, y);
        if (heldTab != null) {
            if (target == 0 && !(inside && localY < BAR)) {
                target = freeWindow();
                windows[target - 1].place = new int[]{x - grabX, y - 4};
            }
            if (target != 0) {
                heldTab.group.set((double) target);
            }
        } else if (target != 0) {
            for (Tab tab : in(number)) {
                tab.group.set((double) target);
            }
        }
        return null;
    }

    /** Verdadeiro uma vez depois de mover, redimensionar, juntar ou separar janelas: hora de salvar. */
    public boolean takeRearranged() {
        boolean was = rearranged;
        rearranged = false;
        return was;
    }

    /** Verdadeiro sobre uma janela de chat: o clique é dela, não das mensagens atrás. */
    public boolean covers(int x, int y) {
        for (int i = 0; i < MAX; i++) {
            int[] area = windows[i].area;
            if (area != null && used(i + 1) && x >= area[0] && x < area[0] + area[2] && y >= area[1]
                    && y < area[1] + area[3]) {
                return true;
            }
        }
        return false;
    }

    // ---------- Menu e assistente ----------

    public boolean overlayOpen() {
        return draft != null || menuTab != null || serverMenu;
    }

    public void closeOverlay() {
        draft = null;
        menuTab = null;
        serverMenu = false;
        overlay = null;
        hits.clear();
    }

    /** Abre o menu da aba "Servidor" no ponto. */
    public void serverMenu(int x, int y) {
        closeOverlay();
        opened = null;
        serverMenu = true;
        typingWords = false;
        menuAt = new int[]{x, y};
        wantsScreen = true;
    }

    /** Quanto o chat do servidor foi arrastado para a direita, em pixels da interface. */
    public static int shiftX() {
        return shown != null && shown.chat != null && shown.chat.isEnabled() ? shown.serverX.get().intValue() : 0;
    }

    /** O mesmo para baixo; é zero ou negativo, pois o chat nasce no canto de baixo. */
    public static int shiftY() {
        return shown != null && shown.chat != null && shown.chat.isEnabled() ? -shown.serverUp.get().intValue() : 0;
    }

    /** As duas opções que guardam o lugar do chat do servidor, para o módulo registrar. */
    public List<Setting<?>> position() {
        return Arrays.<Setting<?>>asList(serverX, serverUp, serverSound, serverMark, serverWords);
    }

    /**
     * Chamado a cada quadro com o chat aberto: segurar a aba "Servidor" e puxar leva o chat junto.
     *
     * @param onHandle o ponteiro está na aba, fora do lápis
     */
    public void dragServer(boolean down, int mouseX, int mouseY, boolean onHandle, int width, int height) {
        // A janela do jogo pode ter encolhido: o chat não fica fora dela.
        place(serverX.get().intValue(), serverUp.get().intValue(), width, height);
        if (!down) {
            rearranged |= dragged;
            dragged = false;
            grab = null;
            pointerWasDown = false;
            return;
        }
        if (!pointerWasDown && onHandle && !overlayOpen()) {
            grab = new int[]{mouseX, mouseY, serverX.get().intValue(), serverUp.get().intValue()};
        }
        pointerWasDown = true;
        if (grab != null && (dragged || Math.abs(mouseX - grab[0]) + Math.abs(mouseY - grab[1]) > 4)) {
            dragged = true;
            place(grab[2] + mouseX - grab[0], grab[3] + grab[1] - mouseY, width, height);
        }
    }

    private void place(int x, int up, int width, int height) {
        serverX.set((double) Math.max(0, Math.min(x, width - 90)));
        serverUp.set((double) Math.max(0, Math.min(up, height - 60)));
    }

    private boolean free() {
        for (Tab tab : tabs) {
            if (tab.kind() == Kind.OFF) {
                return true;
            }
        }
        return false;
    }

    /** Verdadeiro enquanto cabe mais uma aba: o "+" ao lado das abas do chat. */
    public boolean canCreate() {
        return free();
    }

    public void newTab(int group, boolean newWindow) {
        if (!free()) {
            return;
        }
        menuTab = null;
        draft = new Draft();
        draft.newWindow = newWindow || group == 0;
        draft.group = group;
        wantsScreen = true;
    }

    private void editTab(Tab tab) {
        menuTab = null;
        draft = new Draft();
        draft.editing = tab;
        draft.step = 2;
        draft.kind = tab.kind();
        draft.value = tab.words.get();
        draft.ignore = tab.ignore.get();
        draft.name = tab.name.get();
        draft.keep = !tab.hide.get();
        draft.sound = tab.sound.get();
        draft.highlight = tab.highlight.get();
        draft.group = tab.group.get().intValue();
        wantsScreen = true;
    }

    /** Verdadeiro quando o Yin Global (ou o Staff) está também numa janela à parte. */
    public boolean separated(boolean staff) {
        for (Tab tab : tabs) {
            if (tab.kind() == (staff ? Kind.STAFF : Kind.GLOBAL) && tab.group.get().intValue() > 0) {
                return true;
            }
        }
        return false;
    }

    /** Verdadeiro quando o Yin Global (ou o Staff) tem aba de conversa ao lado de "Servidor". */
    public boolean pinned(boolean staff) {
        for (Tab tab : tabs) {
            if (tab.kind() == (staff ? Kind.STAFF : Kind.GLOBAL) && tab.group.get().intValue() == 0) {
                return true;
            }
        }
        return false;
    }

    /** Tira a aba de conversa; a janela à parte, se houver, fica. */
    public void unpin(boolean staff) {
        for (Tab tab : tabs) {
            if (tab.kind() == (staff ? Kind.STAFF : Kind.GLOBAL) && tab.group.get().intValue() == 0) {
                delete(tab);
                rearranged = true;
            }
        }
    }

    /** A aba de conversa recém-escolhida no "+", para a tela abrir; {@code null} depois. */
    public String takeOpened() {
        String was = opened;
        opened = null;
        return was;
    }

    private void delete(Tab tab) {
        tab.source.set(Kind.OFF.stored);
        tab.words.set("");
        tab.name.set("");
        tab.ignore.set("");
        tab.hide.set(false);
        tab.sound.set(false);
        tab.highlight.set(false);
        tab.quiet = false;
    }

    private void finish() {
        Draft done = draft;
        Tab tab = done.editing;
        if (tab == null) {
            for (Tab each : tabs) {
                if (each.kind() == Kind.OFF) {
                    tab = each;
                    break;
                }
            }
            if (tab == null) {
                closeOverlay();
                return;
            }
            tab.group.set((double) (done.newWindow ? freeWindow() : done.group));
            tab.seen = count;
        }
        tab.words.set(done.value);
        tab.ignore.set(done.ignore);
        tab.name.set(done.name);
        tab.hide.set(!done.keep && !done.kind.yin());
        tab.sound.set(done.sound);
        tab.highlight.set(done.highlight);
        tab.source.set(done.kind.stored);
        int group = tab.group.get().intValue();
        if (group == 0) {
            opened = done.kind == Kind.STAFF ? GlobalChat.STAFF : GlobalChat.GLOBAL;
        } else {
            windows[group - 1].active = in(group).indexOf(tab);
        }
        rearranged = true;
        closeOverlay();
    }

    private void hit(int x, int y, int width, int height, Runnable action) {
        hits.add(new Hit(x, y, width, height, action));
    }

    private void button(Paint paint, int x, int y, int width, String label, boolean primary, boolean enabled,
                        int mouseX, int mouseY, Runnable action) {
        boolean hover = enabled && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 13;
        int fill = primary ? (enabled ? (hover ? 0xFF4C6AF5 : ACCENT) : 0xFF28366E) : hover ? BOX_HOVER : BOX;
        box(paint, x, y, width, 13, FIELD);
        box(paint, x + 1, y + 1, width - 2, 11, fill);
        paint.fill(x + 2, y + 1, width - 4, 1, 0x30FFFFFF);
        paint.text(label, x + (width - paint.width(label)) / 2, y + 3, enabled ? TEXT : MUTED);
        if (enabled) {
            hit(x, y, width, 13, action);
        }
    }

    private void toggle(Paint paint, int x, int y, int width, String label, boolean on, int mouseX, int mouseY,
                        Runnable action) {
        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 13;
        box(paint, x, y, width, 13, hover ? BOX_HOVER : BOX);
        paint.text(label, x + 5, y + 3, TEXT);
        box(paint, x + width - 22, y + 3, 18, 7, on ? ACCENT : FIELD);
        paint.fill(x + width - (on ? 11 : 21), y + 4, 6, 5, TEXT);
        hit(x, y, width, 13, action);
    }

    private void field(Paint paint, int x, int y, int width, String value, final int focus) {
        box(paint, x, y, width, 13, draft.focus == focus ? ACCENT : LINE);
        box(paint, x + 1, y + 1, width - 2, 11, FIELD);
        String shown = value;
        while (shown.length() > 1 && paint.width(shown) > width - 12) {
            shown = shown.substring(1);
        }
        paint.text(shown + (draft.focus == focus ? "_" : ""), x + 4, y + 3, TEXT);
        hit(x, y, width, 13, new Runnable() {
            @Override
            public void run() {
                draft.focus = focus;
            }
        });
    }

    /** Desenha o menu da aba ou o assistente por cima de tudo. */
    public void paintOverlay(Paint paint, int screenWidth, int screenHeight, int mouseX, int mouseY, boolean staff) {
        hits.clear();
        overlay = null;
        if (serverMenu) {
            paintServerMenu(paint, screenWidth, screenHeight, mouseX, mouseY);
        } else if (menuTab != null) {
            paintMenu(paint, screenWidth, screenHeight, mouseX, mouseY);
        } else if (draft != null) {
            paintWizard(paint, screenWidth, screenHeight, mouseX, mouseY, staff);
        }
    }

    private void paintServerMenu(Paint paint, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        int width = 190;
        int height = 5 * 16 + 8;
        int x = Math.max(2, Math.min(menuAt[0], screenWidth - width - 2));
        int y = Math.max(2, Math.min(menuAt[1] - height, screenHeight - height - 2));
        overlay = new int[]{x, y, width, height};
        box(paint, x - 1, y - 1, width + 2, height + 2, LINE);
        box(paint, x, y, width, height, PANEL);
        int row = y + 4;
        row = serverRow(paint, x, row, width, "Som ao me mencionar", serverSound.get() ? "Sim" : "Não", mouseX,
                mouseY, new Runnable() {
                    @Override
                    public void run() {
                        serverSound.set(!serverSound.get());
                    }
                });
        row = serverRow(paint, x, row, width, "Destacar menções", serverMark.get() ? "Sim" : "Não", mouseX, mouseY,
                new Runnable() {
                    @Override
                    public void run() {
                        serverMark.set(!serverMark.get());
                    }
                });
        paint.text("Outras palavras (com vírgula)", x + 8, row + 4, MUTED);
        row += 16;
        box(paint, x + 6, row, width - 12, 14, typingWords ? ACCENT : LINE);
        box(paint, x + 7, row + 1, width - 14, 12, FIELD);
        String words = serverWords.get() + (typingWords ? "_" : "");
        while (words.length() > 1 && paint.width(words) > width - 22) {
            words = words.substring(1);
        }
        paint.text(words, x + 11, row + 3, TEXT);
        hit(x + 6, row, width - 12, 14, new Runnable() {
            @Override
            public void run() {
                typingWords = true;
            }
        });
        serverRow(paint, x, row + 16, width, "Voltar o chat ao lugar", "", mouseX, mouseY, new Runnable() {
            @Override
            public void run() {
                serverX.set(0.0);
                serverUp.set(0.0);
                rearranged = true;
                closeOverlay();
            }
        });
    }

    /** Uma linha clicável do menu do servidor; devolve a altura da próxima. */
    private int serverRow(Paint paint, int x, int y, int width, String label, String value, int mouseX, int mouseY,
            Runnable action) {
        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 16) {
            box(paint, x + 2, y + 1, width - 4, 14, BOX_HOVER);
        }
        paint.text(label, x + 8, y + 4, TEXT);
        paint.text(value, x + width - 8 - paint.width(value), y + 4, MUTED);
        hit(x, y, width, 16, action);
        return y + 16;
    }

    private void paintMenu(Paint paint, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        final Tab tab = menuTab;
        String[] labels = {"Editar aba", tab.quiet ? "Contar mensagens não lidas" : "Parar de contar não lidas",
                "Nova aba", "Nova janela",
                tab.kind().yin() ? "Juntar ao chat" : "Excluir aba"};
        Runnable[] actions = {
                new Runnable() {
                    @Override
                    public void run() {
                        editTab(tab);
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        tab.quiet = !tab.quiet;
                        menuTab = null;
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        menuTab = null;
                        newTab(tab.group.get().intValue(), false);
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        menuTab = null;
                        newTab(0, true);
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        delete(tab);
                        menuTab = null;
                    }
                }};
        if (confirm) {
            labels = new String[]{"Cancelar", (tab.kind().yin() ? "Juntar \"" : "Excluir \"") + title(tab) + "\""};
            actions = new Runnable[]{new Runnable() {
                @Override
                public void run() {
                    menuTab = null;
                }
            }, actions[actions.length - 1]};
        }
        int width = 0;
        for (String label : labels) {
            width = Math.max(width, paint.width(label) + 20);
        }
        int height = labels.length * 14 + 6;
        int x = Math.max(2, Math.min(menuAt[0], screenWidth - width - 2));
        int y = menuAt[1] + 6 + height > screenHeight ? Math.max(2, menuAt[1] - height - 2) : menuAt[1] + 6;
        overlay = new int[]{x, y, width, height};
        box(paint, x, y, width, height, PANEL);
        for (int i = 0; i < labels.length; i++) {
            int top = y + 3 + i * 14;
            if (mouseX >= x && mouseX < x + width && mouseY >= top && mouseY < top + 14) {
                box(paint, x + 3, top, width - 6, 14, BOX_HOVER);
            }
            paint.text(labels[i], x + 9, top + 3, i == labels.length - 1 ? DANGER : TEXT);
            hit(x, top, width, 14, actions[i]);
        }
    }

    private void paintWizard(final Paint paint, int screenWidth, int screenHeight, int mouseX, int mouseY,
                             boolean staff) {
        final Draft now = draft;
        int width = Math.min(250, screenWidth - 8);
        int height = Math.min(244, screenHeight - 4);
        int x = (screenWidth - width) / 2;
        int y = (screenHeight - height) / 2;
        overlay = new int[]{x, y, width, height};
        paint.fill(0, 0, screenWidth, screenHeight, 0x90000000);
        box(paint, x - 1, y - 1, width + 2, height + 2, LINE);
        box(paint, x, y, width, height, PANEL);
        int left = x + 10;
        int inner = width - 20;
        paint.text(now.editing == null ? "Novo chat" : "Editar chat", left, y + 7, TEXT);
        String[] help = {"Uma janela só para o que você quiser ler.",
                "Preencha e veja abaixo o que vai aparecer.", "Dê um nome e escolha onde ele fica."};
        paint.text(cut(paint, help[now.step - 1], inner), left, y + 17, MUTED);
        paint.text("x", x + width - 14, y + 7, MUTED);
        final Runnable cancel = new Runnable() {
            @Override
            public void run() {
                closeOverlay();
            }
        };
        hit(x + width - 20, y + 3, 16, 14, cancel);
        String[] steps = {"1. Mostrar", "2. Ajustar", "3. Local"};
        int third = (inner - 8) / 3;
        for (int i = 0; i < 3; i++) {
            paint.fill(left + i * (third + 4), y + 30, third, 2, i < now.step ? ACCENT : LINE);
            paint.text(cut(paint, steps[i], third), left + i * (third + 4), y + 35, i == now.step - 1 ? TEXT : MUTED);
        }
        int top = y + 49;
        int foot = y + height - 19;
        if (now.step == 1) {
            paint.text("Clique numa mensagem para começar", left, top, TEXT);
            box(paint, left, top + 11, inner, 36, FIELD);
            int row = top + 13;
            for (int i = Math.max(0, history.size() - 3); i < history.size(); i++) {
                final Message message = history.get(i);
                paint.line(paint.wrap(message.formatted, inner - 10).get(0), left + 5, row + 1);
                hit(left, row, inner, 11, new Runnable() {
                    @Override
                    public void run() {
                        String from = message.from;
                        now.kind = from.isEmpty() ? Kind.CONTAINS : Kind.PLAYER;
                        now.value = from.isEmpty() ? message.plain.substring(0, Math.min(24, message.plain.length()))
                                : from;
                        now.step = 2;
                    }
                });
                row += 11;
            }
            if (history.isEmpty()) {
                paint.text("Ainda não chegou mensagem aqui.", left + 5, row + 2, MUTED);
            }
            paint.text("Ou escolha o que ele mostra:", left, top + 52, TEXT);
            List<Kind> kinds = new ArrayList<Kind>(Arrays.asList(Kind.values()));
            kinds.remove(Kind.OFF);
            // Só um de cada: quem já está na barra ou numa janela não é oferecido de novo.
            if (now.editing != null || pinned(false) || separated(false)) {
                kinds.remove(Kind.GLOBAL);
            }
            if (!staff || now.editing != null || pinned(true) || separated(true)) {
                kinds.remove(Kind.STAFF);
            }
            int half = (inner - 4) / 2;
            for (int i = 0; i < kinds.size(); i++) {
                final Kind kind = kinds.get(i);
                button(paint, left + (i % 2) * (half + 4), top + 63 + (i / 2) * 15, half, kind.label, false, true,
                        mouseX, mouseY, new Runnable() {
                            @Override
                            public void run() {
                                if (kind.yin() && now.group == 0) {
                                    // Começa na barra; o passo "Local" deixa mandar para uma janela.
                                    now.newWindow = false;
                                } else if (now.group == 0) {
                                    now.newWindow = true;
                                }
                                now.kind = kind;
                                now.step = 2;
                                now.focus = 0;
                            }
                        });
            }
            // A explicação do bloco sob o mouse.
            for (int i = 0; i < kinds.size(); i++) {
                int bx = left + (i % 2) * (half + 4);
                int by = top + 63 + (i / 2) * 15;
                if (mouseX >= bx && mouseX < bx + half && mouseY >= by && mouseY < by + 13) {
                    int ty = foot - 22;
                    for (String part : paint.wrap(kinds.get(i).about, inner)) {
                        paint.text(part, left, ty, MUTED);
                        ty += 10;
                    }
                }
            }
            button(paint, x + width - 66, foot, 56, "Cancelar", false, true, mouseX, mouseY, cancel);
            return;
        }
        if (now.step == 2) {
            paint.text(now.kind.label, left, top, TEXT);
            paint.text(cut(paint, now.kind.about, inner), left, top + 10, MUTED);
            int at = top + 22;
            if (now.kind.typed()) {
                field(paint, left, at, inner, now.value, 0);
                at += 15;
                if (now.kind == Kind.CUSTOM) {
                    paint.text("Sem:", left, at + 3, MUTED);
                    field(paint, left + 24, at, inner - 24, now.ignore, 1);
                    at += 15;
                }
                if (now.kind == Kind.PLAYER || now.kind == Kind.DIRECT) {
                    Set<String> names = new LinkedHashSet<String>();
                    for (Message message : history) {
                        String from = message.from;
                        if (!from.isEmpty() && !from.equalsIgnoreCase(me) && !listed(now.value, from)) {
                            names.add(from);
                        }
                    }
                    int sx = left;
                    for (final String name : names) {
                        int wide = paint.width(name + " +") + 8;
                        if (sx + wide > left + inner) {
                            break;
                        }
                        box(paint, sx, at, wide, 12, BOX);
                        paint.text(name + " +", sx + 4, at + 2, MUTED);
                        hit(sx, at, wide, 12, new Runnable() {
                            @Override
                            public void run() {
                                now.value = now.value.trim().isEmpty() ? name : now.value + "," + name;
                            }
                        });
                        sx += wide + 3;
                    }
                    at += 14;
                }
            }
            if (!now.kind.yin()) {
                toggle(paint, left, at, inner, "Também manter no chat principal", now.keep, mouseX, mouseY,
                        new Runnable() {
                            @Override
                            public void run() {
                                now.keep = !now.keep;
                            }
                        });
                at += 15;
                toggle(paint, left, at, inner, "Tocar um som", now.sound, mouseX, mouseY, new Runnable() {
                    @Override
                    public void run() {
                        now.sound = !now.sound;
                    }
                });
                at += 15;
            }
            toggle(paint, left, at, inner, "Destacar em amarelo", now.highlight, mouseX, mouseY, new Runnable() {
                @Override
                public void run() {
                    now.highlight = !now.highlight;
                }
            });
            at += 16;
            // Pré-visualização com o que já chegou.
            List<String> preview = new ArrayList<String>();
            int found = 0;
            for (Message message : history) {
                if (matches(now.kind, now.value, now.ignore, message, me)) {
                    found++;
                    for (String part : message.formatted.split("\n")) {
                        preview.addAll(paint.wrap(part, inner - 10));
                    }
                }
            }
            int room = Math.max(1, (foot - at - 16) / ROW);
            box(paint, left, at + 10, inner, foot - at - 14, FIELD);
            paint.text("Pré-visualização: " + found + " de " + history.size(), left, at, MUTED);
            int row = at + 12;
            for (int i = Math.max(0, preview.size() - room); i < preview.size(); i++) {
                paint.line(preview.get(i), left + 4, row);
                row += ROW;
            }
            button(paint, left, foot, 44, "Voltar", false, true, mouseX, mouseY, new Runnable() {
                @Override
                public void run() {
                    now.step = 1;
                }
            });
            if (now.editing != null) {
                button(paint, left + 48, foot, 66, "Excluir chat", false, true, mouseX, mouseY, new Runnable() {
                    @Override
                    public void run() {
                        delete(now.editing);
                        closeOverlay();
                    }
                });
            }
            button(paint, x + width - 116, foot, 50, "Cancelar", false, true, mouseX, mouseY, cancel);
            button(paint, x + width - 62, foot, 52, "Próximo", true,
                    !now.kind.needsValue() || !now.value.trim().isEmpty(), mouseX, mouseY, new Runnable() {
                        @Override
                        public void run() {
                            now.step = 3;
                            now.focus = 2;
                        }
                    });
            return;
        }
        paint.text("Nome", left, top, TEXT);
        field(paint, left, top + 11, inner, now.name, 2);
        if (now.editing == null) {
            paint.text("Onde", left, top + 32, TEXT);
            for (int i = 0; i < 2; i++) {
                final boolean fresh = i == 1;
                boolean chosen = now.newWindow == fresh;
                boolean bar = now.group == 0 && now.kind.yin();
                // Na barra só cabem Yin Global e Staff; e não se abre uma segunda janela deles.
                boolean possible = fresh ? !(bar && separated(now.kind == Kind.STAFF)) : now.group != 0 || bar;
                int at = top + 43 + i * 29;
                box(paint, left, at, inner, 26, chosen ? ACCENT : LINE);
                box(paint, left + 1, at + 1, inner - 2, 24, BOX);
                paint.text(fresh ? "Em uma nova janela" : now.group == 0 ? "Na barra do chat" : "Nesta janela",
                        left + 8, at + 4,
                        possible ? TEXT : MUTED);
                paint.text(cut(paint, fresh ? "Mova para qualquer lugar da tela."
                        : now.group == 0 ? "Ao lado de Servidor." : "Ao lado das outras abas.",
                        inner - 16), left + 8, at + 15, MUTED);
                if (possible) {
                    hit(left, at, inner, 26, new Runnable() {
                        @Override
                        public void run() {
                            now.newWindow = fresh;
                        }
                    });
                }
            }
        }
        button(paint, left, foot, 44, "Voltar", false, true, mouseX, mouseY, new Runnable() {
            @Override
            public void run() {
                now.step = 2;
                now.focus = 0;
            }
        });
        button(paint, x + width - 122, foot, 50, "Cancelar", false, true, mouseX, mouseY, cancel);
        button(paint, x + width - 68, foot, 58, now.editing == null ? "Criar chat" : "Salvar", true, true, mouseX,
                mouseY, new Runnable() {
                    @Override
                    public void run() {
                        finish();
                    }
                });
    }

    /** Um clique com o menu ou o assistente abertos. Fora do menu, ele fecha; o assistente fica. */
    public void overlayClick(int mouseX, int mouseY) {
        for (Hit hit : new ArrayList<Hit>(hits)) {
            if (hit.contains(mouseX, mouseY)) {
                hit.action.run();
                return;
            }
        }
        if ((menuTab != null || serverMenu) && (overlay == null || mouseX < overlay[0]
                || mouseX >= overlay[0] + overlay[2] || mouseY < overlay[1] || mouseY >= overlay[1] + overlay[3])) {
            menuTab = null;
            serverMenu = false;
        }
    }

    public void overlayEnter() {
        if (draft == null) {
            menuTab = null;
            serverMenu = false;
        } else if (draft.step == 3) {
            finish();
        } else if (draft.step == 2 && (!draft.kind.needsValue() || !draft.value.trim().isEmpty())) {
            draft.step = 3;
            draft.focus = 2;
        }
    }

    private String typed(String value, String text, int limit) {
        StringBuilder result = new StringBuilder(value);
        for (int i = 0; i < text.length() && result.length() < limit; i++) {
            char c = text.charAt(i);
            if (c >= ' ' && c != 127 && c != '§') {
                result.append(c);
            }
        }
        return result.toString();
    }

    /** O que se digita vai para o campo em foco do assistente. */
    public void type(String text) {
        if (serverMenu && typingWords) {
            serverWords.set(typed(serverWords.get(), text, serverWords.getMaxLength()));
            return;
        }
        if (draft == null || draft.step == 1) {
            return;
        }
        if (draft.focus == 0) {
            draft.value = typed(draft.value, text, 100);
        } else if (draft.focus == 1) {
            draft.ignore = typed(draft.ignore, text, 100);
        } else {
            draft.name = typed(draft.name, text, 24);
        }
    }

    public void erase() {
        String words = serverWords.get();
        if (serverMenu && typingWords && !words.isEmpty()) {
            serverWords.set(words.substring(0, words.length() - 1));
        }
        if (draft == null) {
            return;
        }
        if (draft.focus == 0 && !draft.value.isEmpty()) {
            draft.value = draft.value.substring(0, draft.value.length() - 1);
        } else if (draft.focus == 1 && !draft.ignore.isEmpty()) {
            draft.ignore = draft.ignore.substring(0, draft.ignore.length() - 1);
        } else if (draft.focus == 2 && !draft.name.isEmpty()) {
            draft.name = draft.name.substring(0, draft.name.length() - 1);
        }
    }
}
