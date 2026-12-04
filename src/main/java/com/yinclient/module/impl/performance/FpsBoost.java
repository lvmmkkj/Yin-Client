package com.yinclient.module.impl.performance;

import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.item.EntityPainting;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import org.lwjgl.opengl.Display;

/** Reúne ajustes gráficos leves, desfeitos ao desligar o módulo. */
public class FpsBoost extends OptionModule {

    /** Valor de "Partículas: Mínimas" nas opções do jogo. */
    private static final int MINIMAL_PARTICLES = 2;
    /** Limite usado enquanto o jogador está em outra janela. */
    private static final int BACKGROUND_FPS = 30;

    private final BooleanSetting noClouds = register(new BooleanSetting("Sem nuvens", true));
    private final BooleanSetting noShadows = register(new BooleanSetting("Sem sombras de entidades", true));
    private final BooleanSetting fastGraphics = register(new BooleanSetting("Gráficos rápidos", true));
    private final BooleanSetting noSmoothLight = register(new BooleanSetting("Sem iluminação suave", false));
    private final BooleanSetting fewParticles = register(new BooleanSetting("Partículas mínimas", false));

    private final BooleanSetting calmBackground = register(
            new BooleanSetting("Poupar com a janela em segundo plano", true));

    private final BooleanSetting cullDrops = register(new BooleanSetting("Ocultar itens e orbes distantes", true));
    private final NumberSetting dropRange = register(new NumberSetting("Distância dos itens (blocos)", 32, 16, 64, 4));
    private final BooleanSetting cullDecor = register(
            new BooleanSetting("Ocultar placas e quadros distantes", true));
    private final NumberSetting decorRange = register(
            new NumberSetting("Distância das decorações (blocos)", 48, 24, 64, 4));

    public FpsBoost() {
        super("FPS Boost", "Ajustes gráficos e menos desenho de objetos distantes.");
        this.<Integer>option(noClouds::get, false,
                s -> s.clouds, (s, v) -> s.clouds = v, v -> 0);
        this.<Boolean>option(noShadows::get, false,
                s -> s.entityShadows, (s, v) -> s.entityShadows = v, v -> false);
        this.<Boolean>option(fastGraphics::get, true,
                s -> s.fancyGraphics, (s, v) -> s.fancyGraphics = v, v -> false);
        this.<Integer>option(noSmoothLight::get, true,
                s -> s.ambientOcclusion, (s, v) -> s.ambientOcclusion = v, v -> 0);
        this.<Integer>option(fewParticles::get, false,
                s -> s.particleSetting, (s, v) -> s.particleSetting = v, v -> MINIMAL_PARTICLES);
        this.<Integer>option(() -> calmBackground.get() && !Display.isActive(), false,
                s -> s.limitFramerate, (s, v) -> s.limitFramerate = v, v -> Math.min(v, BACKGROUND_FPS));
    }

    /** Só o desenho é pulado; jogadores, mobs, projéteis e colisões ficam como estão. */
    @Override
    protected boolean rendersEntity(Entity entity, double distanceSq) {
        if (cullDrops.get() && (entity instanceof EntityItem || entity instanceof EntityXPOrb)) {
            return distanceSq <= square(dropRange);
        }
        if (cullDecor.get() && (entity instanceof EntityItemFrame || entity instanceof EntityPainting)) {
            return distanceSq <= square(decorRange);
        }
        return true;
    }

    @Override
    protected boolean rendersTileEntity(TileEntity tile, double distanceSq) {
        return !cullDecor.get() || !(tile instanceof TileEntitySign) || distanceSq <= square(decorRange);
    }

    private static double square(NumberSetting setting) {
        return setting.get() * setting.get();
    }
}
