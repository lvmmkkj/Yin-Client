package com.yinclient.moderno.module;

import com.yinclient.module.Category;

/** Troca a tela inicial do jogo pela do client. */
final class MainMenu extends YinModule {

    MainMenu() {
        super("Main Menu", Category.VISUAL);
        setEnabled(true);
    }

    @Override
    public boolean replacesTitle() {
        return true;
    }
}
