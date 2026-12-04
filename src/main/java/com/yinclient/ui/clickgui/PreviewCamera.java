package com.yinclient.ui.clickgui;

/** Enquadramento do personagem no palco dos cosméticos. */
final class PreviewCamera {

    static final float MIN_ZOOM = 0.6F;
    static final float MAX_ZOOM = 2.2F;
    /** Altura, em blocos, reservada para o personagem com chapéu e aura. */
    private static final float BODY_HEIGHT = 2.45F;
    /** Largura, em blocos, reservada para as asas. */
    private static final float BODY_WIDTH = 2.3F;
    private static final float BODY_CENTER = 1.12F;
    private static final float HEAD_CENTER = 1.7F;
    private static final float HEAD_CLOSE_UP = 2.3F;

    private float zoom = 1;
    private boolean head;

    boolean isHead() {
        return head;
    }

    void focusHead(boolean value) {
        head = value;
        zoom = 1;
    }

    void zoom(int steps) {
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * (float) Math.pow(1.12, steps)));
    }

    float getZoom() {
        return zoom;
    }

    /** @return pixels do menu por bloco, para um palco deste tamanho. */
    int size(int width, int height) {
        float fit = Math.min(height / BODY_HEIGHT, width / BODY_WIDTH);
        return Math.max(12, Math.round(fit * zoom * (head ? HEAD_CLOSE_UP : 1)));
    }

    /** @return altura onde ficam os pés, para o ponto de interesse cair no meio do palco. */
    int feet(int top, int height, int size) {
        return top + Math.round(height / 2.0F + size * (head ? HEAD_CENTER : BODY_CENTER));
    }
}
