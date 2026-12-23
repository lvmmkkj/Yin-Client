package com.yinclient.moderno.game;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Troca textos no momento de desenhar e de medir. A quebra de linhas continua usando o texto
 * original, para as posições dela nunca saírem do lugar.
 */
public final class Masks {

    private Masks() {
    }

    public static String string(String text) {
        return Hooks.masking() ? Hooks.mask(text) : text;
    }

    public static FormattedText text(FormattedText original) {
        if (original == null || !Hooks.masking()) {
            return original;
        }
        return new FormattedText() {
            @Override
            public <T> Optional<T> visitUnbounded(FormattedText.ContentConsumer<T> consumer) {
                return original.visitUnbounded(part -> consumer.accept(Hooks.mask(part)));
            }

            @Override
            public <T> Optional<T> visitUnbounded(FormattedText.StyledContentConsumer<T> consumer, Style base) {
                return original.visitUnbounded((style, part) -> consumer.accept(style, Hooks.mask(part)), base);
            }
        };
    }

    public static FormattedCharSequence sequence(FormattedCharSequence original) {
        if (original == null || !Hooks.masking()) {
            return original;
        }
        return sink -> {
            // Junta os trechos de mesmo estilo, para um nome ser visto inteiro.
            List<StringBuilder> parts = new ArrayList<>();
            List<Style> styles = new ArrayList<>();
            original.accept((index, style, codepoint) -> {
                if (styles.isEmpty() || !styles.get(styles.size() - 1).equals(style)) {
                    styles.add(style);
                    parts.add(new StringBuilder());
                }
                parts.get(parts.size() - 1).appendCodePoint(codepoint);
                return true;
            });
            boolean changed = false;
            String[] masked = new String[parts.size()];
            for (int i = 0; i < masked.length; i++) {
                String text = parts.get(i).toString();
                masked[i] = Hooks.mask(text);
                changed |= !masked[i].equals(text);
            }
            if (!changed) {
                return original.accept(sink);
            }
            for (int i = 0; i < masked.length; i++) {
                if (!StringDecomposer.iterateFormatted(masked[i], styles.get(i), sink)) {
                    return false;
                }
            }
            return true;
        };
    }

    /** Percorre o texto em pedaços com o estilo de cada um; o nome do método mudou na 26.4. */
    static void styled(FormattedText text, java.util.function.BiConsumer<Style, String> part) {
        text.visitUnbounded((style, piece) -> {
            part.accept(style, piece);
            return Optional.empty();
        }, Style.EMPTY);
    }
}
