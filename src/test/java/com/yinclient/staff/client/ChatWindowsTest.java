package com.yinclient.staff.client;

import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.Setting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Os chats à parte: abas que cabem, quem falou, troca de servidor e ícones imitados. Sem JUnit. */
public final class ChatWindowsTest {

    private static final List<String> ONLINE = Arrays.asList("Ana123", "Beto_");

    public static void main(String[] args) {
        check(ChatWindows.sender("[VIP] Ana123: oi", ONLINE).equals("Ana123"), "jogador com cargo");
        check(ChatWindows.sender("Players online: 5", ONLINE).isEmpty(), "aviso do servidor");

        ChatWindows windows = new ChatWindows(null);
        for (int i = 1; i <= ChatWindows.MAX; i++) {
            List<Setting<?>> tab = ChatWindows.settings(i);
            ((ModeSetting) tab.get(0)).set("Chat inteiro");
            ((com.yinclient.setting.NumberSetting) tab.get(7)).set(1.0);
            windows.add(tab);
        }
        windows.server("a");
        windows.receive("Ana123: \uF8E4oi", "Ana123: \uF8E4oi", "Eu", ONLINE);

        for (int width : new int[]{120, 200, 400}) {
            Screen screen = new Screen();
            windows.paint(1, screen, width, 6, true, false, 0);
            check(screen.plus >= 0 && screen.plus + 6 <= width, "o + cabe em " + width + ": " + screen.plus);
            check(screen.lines.equals(Arrays.asList("Ana123: oi")), "sem ícone imitado: " + screen.lines);
        }

        windows.server("b");
        Screen screen = new Screen();
        windows.paint(1, screen, 200, 6, true, false, 0);
        check(screen.lines.isEmpty(), "outro servidor começa vazio");
        List<Setting<?>> spare = ChatWindows.settings(1);
        ChatWindows other = new ChatWindows(null);
        other.add(spare);
        ((ModeSetting) spare.get(0)).set("Yin Global");
        ((com.yinclient.setting.NumberSetting) spare.get(7)).set(0.0);
        check(other.pinned(false) && !other.separated(false), "aba de conversa não é janela");
        other.unpin(false);
        check(!other.pinned(false) && other.canCreate(), "aba fechada libera a vaga");
        List<Setting<?>> place = other.position();
        other.dragServer(false, 0, 0, false, 400, 300);
        other.dragServer(true, 10, 200, true, 400, 300);
        other.dragServer(true, 60, 150, false, 400, 300);
        other.dragServer(false, 60, 150, false, 400, 300);
        check(number(place.get(0)) == 50 && number(place.get(1)) == 50, "arrastar a aba leva o chat");
        other.serverMenu(0, 0);
        other.paintOverlay(new Screen(), 200, 200, 0, 0, false);
        other.overlayClick(10, 75);
        check(number(place.get(0)) == 0 && number(place.get(1)) == 0 && !other.overlayOpen(), "e volta ao lugar");
        other.receive("Ana123: oi Eu", "Ana123: oi Eu", "Eu", ONLINE);
        check(other.takeHighlight() && other.takeChime(), "menção destaca e toca");
        other.receive("Eu: sou Eu", "Eu: sou Eu", "Eu", Arrays.asList("Eu"));
        check(!other.takeHighlight() && !other.takeChime(), "o próprio nick nas próprias mensagens não");
        ((com.yinclient.setting.StringSetting) place.get(4)).set("venda, troca");
        other.receive("Loja: TROCA aberta", "Loja: TROCA aberta", "Eu", ONLINE);
        check(other.takeHighlight(), "palavra escolhida destaca");
        other.receive("Eu: troca", "Eu: troca", "Eu", Arrays.asList("Eu"));
        check(other.takeHighlight(), "inclusive nas próprias mensagens");
        final double[] sizes = {1, 1, 1};
        final int[] saved = {0};
        other.size = new ChatWindows.Size() {
            public double get(int which) {
                return sizes[which];
            }

            public void set(int which, double value) {
                sizes[which] = value;
            }

            public int bottom() {
                return 28;
            }

            public void done() {
                saved[0]++;
            }
        };
        // Chat no tamanho máximo numa tela de 400: canto em (326, 192).
        other.resizeServer(new Screen(), false, 0, 0, 400);
        other.resizeServer(new Screen(), true, 326, 192, 400);
        other.resizeServer(new Screen(), true, 186, 272, 400);
        other.resizeServer(new Screen(), false, 186, 272, 400);
        check(sizes[ChatWindows.WIDE] == 0.5 && sizes[ChatWindows.TALL] == 0.5 && saved[0] == 1,
                "puxar o canto muda largura e altura e grava ao soltar: " + sizes[1] + " " + sizes[2]);
        other.resizeServer(new Screen(), true, 10, 10, 400);
        check(sizes[ChatWindows.WIDE] == 0.5, "clicar longe do canto não redimensiona");
        System.out.println("ChatWindowsTest: ok");
    }

    private static int number(Setting<?> setting) {
        return ((com.yinclient.setting.NumberSetting) setting).get().intValue();
    }

    private static final class Screen implements ChatWindows.Paint {
        int plus = -1;
        final List<String> lines = new ArrayList<String>();

        @Override
        public void fill(int x, int y, int width, int height, int argb) {
        }

        @Override
        public void text(String text, int x, int y, int argb) {
            if (text.equals("+")) {
                plus = x;
            }
        }

        @Override
        public void line(String text, int x, int y) {
            lines.add(text);
        }

        @Override
        public int width(String text) {
            return 6 * text.length();
        }

        @Override
        public List<String> wrap(String text, int width) {
            return Arrays.asList(text);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }
}
