package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.ClickTracker;
import com.yinclient.module.hud.TextHudModule;
import com.yinclient.setting.BooleanSetting;

public class CpsCounter extends TextHudModule {

    private final BooleanSetting showRight = register(new BooleanSetting("Botão direito", true));
    private final ClickTracker left = new ClickTracker();
    private final ClickTracker right = new ClickTracker();

    public CpsCounter() {
        super("CPS Counter", "Mostra os cliques por segundo.", Category.PVP, 1, 23, "CPS");
    }

    @Override
    protected void onMouseClick(int button) {
        if (button == 0) {
            left.click();
        } else if (button == 1) {
            right.click();
        }
    }

    @Override
    protected String value() {
        String value = Integer.toString(left.perSecond());
        return showRight.get() ? value + " | " + right.perSecond() : value;
    }

    @Override
    protected String widestValue() {
        return showRight.get() ? "00 | 00" : "00";
    }

    @Override
    protected String standard(String label, String value) {
        return value + " " + label;
    }
}
