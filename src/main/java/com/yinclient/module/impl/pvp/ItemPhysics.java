package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.Module;

/** Itens no chão ficam deitados em vez de girar. */
public class ItemPhysics extends Module {

    private static boolean active;

    public ItemPhysics() {
        super("Item Physics", "Itens caídos ficam deitados no chão.", Category.PVP);
    }

    public static boolean active() {
        return active;
    }

    @Override
    protected void onEnable() {
        active = true;
    }

    @Override
    protected void onDisable() {
        active = false;
    }
}
