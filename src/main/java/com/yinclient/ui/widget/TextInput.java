package com.yinclient.ui.widget;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.input.Keyboard;

import java.util.function.Consumer;

/** Campo de texto de uma linha, com o cursor sempre no final. */
public final class TextInput {

    private final int maxLength;
    private final Consumer<String> onChange;
    private String value;

    public TextInput(String initial, int maxLength, Consumer<String> onChange) {
        this.maxLength = maxLength;
        this.onChange = onChange;
        this.value = initial;
    }

    public String get() {
        return value;
    }

    public void set(String newValue) {
        String limited = newValue.length() > maxLength ? newValue.substring(0, maxLength) : newValue;
        if (!limited.equals(value)) {
            value = limited;
            onChange.accept(value);
        }
    }

    public void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_BACK) {
            if (GuiScreen.isCtrlKeyDown()) {
                set("");
            } else if (!value.isEmpty()) {
                set(value.substring(0, value.length() - 1));
            }
        } else if (GuiScreen.isCtrlKeyDown() && key == Keyboard.KEY_V) {
            set(value + ChatAllowedCharacters.filterAllowedCharacters(GuiScreen.getClipboardString()));
        } else if (ChatAllowedCharacters.isAllowedCharacter(character)) {
            set(value + character);
        }
    }
}
