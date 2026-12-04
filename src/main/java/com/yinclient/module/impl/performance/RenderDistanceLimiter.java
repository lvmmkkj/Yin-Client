package com.yinclient.module.impl.performance;

import com.yinclient.render.RenderBudget;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.Display;

/**
 * Limita a distância carregada e, no modo automático, reduz o que é desenhado quando o FPS
 * cai. O ajuste automático só deixa de desenhar os pedaços da borda: não muda a opção do
 * jogo, então não reconstrói o mundo a cada troca.
 */
public class RenderDistanceLimiter extends OptionModule {

    private static final int SAMPLE_TICKS = 30;

    private final NumberSetting limit = register(new NumberSetting("Máximo (pedaços)", 12, 2, 32, 1));
    private final BooleanSetting automatic = register(new BooleanSetting("Ajuste automático pelo FPS", true));
    private final NumberSetting target = register(new NumberSetting("FPS desejado", 60, 30, 240, 10));
    private final NumberSetting minimum = register(new NumberSetting("Mínimo (pedaços)", 5, 2, 16, 1));

    private final AdaptiveDistance distance = new AdaptiveDistance();
    private int wait = SAMPLE_TICKS;

    public RenderDistanceLimiter() {
        super("Render Distance Limiter", "Limita os pedaços e se adapta quando o FPS cai.");
        // A reconstrução dos pedaços é feita pelo próprio jogo ao notar a nova distância.
        this.<Integer>option(() -> true, false,
                s -> s.renderDistanceChunks, (s, v) -> s.renderDistanceChunks = v,
                chosen -> Math.min(chosen, limit.get().intValue()));
    }

    @Override
    protected void onTick() {
        super.onTick();
        if (!automatic.get()) {
            clear();
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        // Telas abertas e janela em segundo plano distorcem o FPS.
        if (mc.currentScreen != null || !Display.isActive() || --wait > 0) {
            return;
        }
        wait = SAMPLE_TICKS;
        // O FPS desejado nunca pode passar do limite de quadros escolhido no jogo.
        int wanted = Math.min(target.get().intValue(), mc.gameSettings.limitFramerate);
        int fps = Minecraft.getDebugFPS();
        int maximum = mc.gameSettings.renderDistanceChunks;
        int chunks = distance.update(fps, wanted, minimum.get().intValue(), maximum);
        RenderBudget.radius = chunks < maximum ? chunks * 16 : 0;
        RenderBudget.chunkWork = fps < wanted * 85 / 100 ? 0.5F : 1.0F;
    }

    private void clear() {
        distance.reset();
        wait = SAMPLE_TICKS;
        RenderBudget.reset();
    }

    @Override
    protected void onDisable() {
        clear();
        super.onDisable();
    }

    @Override
    protected void onShutdown() {
        clear();
        super.onShutdown();
    }
}
