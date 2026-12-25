package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import net.minecraft.client.Minecraft;

/** Aceita pedidos de amizade, só no Hypixel. */
public class AutoFriend extends Module {

    public AutoFriend() {
        super("AutoFriend", "Aceita pedidos de amizade no Hypixel.", Category.UTILITY);
    }

    @Override
    protected void onChat(String line) {
        Minecraft mc = Minecraft.getMinecraft();
        String name = FriendRequest.sender(line);
        if (name != null && mc.thePlayer != null && mc.getCurrentServerData() != null
                && HypixelAddress.matches(mc.getCurrentServerData().serverIP)) {
            mc.thePlayer.sendChatMessage("/friend accept " + name);
        }
    }
}
