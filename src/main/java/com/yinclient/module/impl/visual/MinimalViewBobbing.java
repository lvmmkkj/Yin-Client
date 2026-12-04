package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;

public class MinimalViewBobbing extends Module {

    public MinimalViewBobbing() {
        super("Minimal View Bobbing", "Balança só a mão, não a câmera.", Category.VISUAL);
    }

    @Override
    protected boolean hidesCameraBobbing() {
        return true;
    }
}
