package com.yinclient.moderno.game;

import com.mojang.blaze3d.platform.InputConstants;
import com.yinclient.moderno.ui.View;

/** Traduz a tecla do jogo para o que as telas do client entendem. */
public final class Keys {

    private Keys() {
    }

    public static View.Key kind(int code, boolean control) {
        if (control && code == InputConstants.KEY_V) {
            return View.Key.PASTE;
        }
        if (code == InputConstants.KEY_ESCAPE) {
            return View.Key.ESCAPE;
        }
        if (code == InputConstants.KEY_RETURN || code == InputConstants.KEY_NUMPADENTER) {
            return View.Key.ENTER;
        }
        if (code == InputConstants.KEY_BACKSPACE) {
            return View.Key.BACKSPACE;
        }
        if (code == InputConstants.KEY_DELETE) {
            return View.Key.DELETE;
        }
        if (code == InputConstants.KEY_LEFT) {
            return View.Key.LEFT;
        }
        if (code == InputConstants.KEY_RIGHT) {
            return View.Key.RIGHT;
        }
        if (code == InputConstants.KEY_UP) {
            return View.Key.UP;
        }
        if (code == InputConstants.KEY_DOWN) {
            return View.Key.DOWN;
        }
        return View.Key.OTHER;
    }
}
