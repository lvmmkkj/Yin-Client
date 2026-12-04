package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;

/** O seu nick sobre a cabeça do seu personagem, visível em terceira pessoa. */
public class NickDisplay extends Module {

    public NickDisplay() {
        super("Nick Display", "Mostra o seu nick sobre o personagem, em terceira pessoa.", Category.VISUAL);
    }

    @Override
    protected boolean showsOwnName() {
        return true;
    }
}
