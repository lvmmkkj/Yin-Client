package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** Campo de visão próprio e controle de quando o jogo pode alterá-lo. A mão não muda. */
public class FovChanger extends Module {

    private final BooleanSetting custom = register(new BooleanSetting("Campo de visão próprio", true));
    private final NumberSetting value = register(new NumberSetting("Campo de visão", 90, 30, 150, 1));
    private final BooleanSetting sprint = register(new BooleanSetting("Mudar ao correr", false));
    private final BooleanSetting potions = register(new BooleanSetting("Mudar com poções", false));
    private final BooleanSetting flight = register(new BooleanSetting("Mudar ao voar", false));
    private final BooleanSetting bow = register(new BooleanSetting("Mudar ao puxar o arco", true));

    public FovChanger() {
        super("FOV Changer", "Define o campo de visão e quais efeitos podem mudá-lo.", Category.VISUAL);
    }

    @Override
    protected float modifyBaseFov(float fov) {
        return custom.get() ? value.getFloat() : fov;
    }

    @Override
    protected float modifyFovEffects(EntityPlayer player, float fov) {
        ItemStack used = player.isUsingItem() ? player.getItemInUse() : null;
        int pulled = used != null && used.getItem() == Items.bow ? player.getItemInUseDuration() : -1;
        double speed = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue();
        return FovMath.effects(player.capabilities.isFlying, speed, player.capabilities.getWalkSpeed(),
                player.isSprinting(), pulled, flight.get(), sprint.get(), potions.get(), bow.get());
    }
}
