package com.yinclient.ui.widget;

/** Conteúdo rolável do ClickGUI. */
public interface View {

    /** Desenha a partir de (x, y) com a largura dada e devolve a altura total. */
    int draw(Canvas canvas, int x, int y, int width);
}
