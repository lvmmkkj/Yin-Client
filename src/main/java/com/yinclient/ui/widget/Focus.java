package com.yinclient.ui.widget;

import com.yinclient.setting.KeybindSetting;

import java.util.function.IntConsumer;

/** O que está recebendo teclado ou arrasto no momento. */
public final class Focus {

    public TextInput input;
    public KeybindSetting capturing;
    public IntConsumer drag;

    public void clear() {
        input = null;
        capturing = null;
        drag = null;
    }
}
