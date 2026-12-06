package com.yinclient.moderno.game;

import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.mixin.OptionAccess;
import com.yinclient.module.impl.performance.OptionOverride;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;

/** A parte da ligação com o jogo que é igual em todas as versões. */
public abstract class GameBase implements Platform {

    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

    private static Options options() {
        return Minecraft.getInstance().options;
    }

    /** Troca temporária de uma opção; na gravação o valor é escrito sem os efeitos de uma mudança. */
    protected static <T> OptionOverride<T> override(OptionInstance<T> option, UnaryOperator<T> target) {
        return new OptionOverride<>(option::get, value -> {
            if (Hooks.saving()) {
                ((OptionAccess) (Object) option).yin$setRaw(value);
            } else {
                option.set(value);
            }
        }, target);
    }

    protected static <T> List<OptionOverride<?>> single(OptionInstance<T> option, UnaryOperator<T> target) {
        return Collections.singletonList(override(option, target));
    }

    /** Primeira escolha de uma lista, que nas opções gráficas é a mais leve. */
    protected static <E extends Enum<E>> E lowest(E value) {
        return value.getDeclaringClass().getEnumConstants()[0];
    }

    private static <E extends Enum<E>> E highest(E value) {
        E[] all = value.getDeclaringClass().getEnumConstants();
        return all[all.length - 1];
    }

    /** O ajuste de gráficos muda entre as versões. */
    protected abstract List<OptionOverride<?>> fastGraphics(Options options);

    @Override
    public List<OptionOverride<?>> tweak(Tweak tweak) {
        Options options = options();
        switch (tweak) {
            case CLOUDS:
                return single(options.cloudStatus(), GameBase::lowest);
            case ENTITY_SHADOWS:
                return single(options.entityShadows(), value -> false);
            case SMOOTH_LIGHT:
                return single(options.ambientOcclusion(), value -> false);
            case PARTICLES:
                // A lista de partículas vai de "todas" a "mínimas".
                return single(options.particles(), GameBase::highest);
            case BIOME_BLEND:
                return single(options.biomeBlendRadius(), value -> 0);
            case VSYNC:
                return single(options.enableVsync(), value -> false);
            default:
                return fastGraphics(options);
        }
    }

    @Override
    public OptionOverride<Integer> frameLimit(UnaryOperator<Integer> target) {
        return override(options().framerateLimit(), target);
    }

    @Override
    public OptionOverride<Integer> renderDistance(UnaryOperator<Integer> target) {
        return override(options().renderDistance(), target);
    }

    @Override
    public OptionOverride<Integer> simulationDistance(UnaryOperator<Integer> target) {
        return override(options().simulationDistance(), target);
    }

    @Override
    public boolean windowActive() {
        return Minecraft.getInstance().isWindowActive();
    }

    @Override
    public boolean firstPerson() {
        return options().getCameraType().isFirstPerson();
    }

    @Override
    public Object world() {
        return Minecraft.getInstance().level;
    }

    @Override
    public EntityKind kind(Object object) {
        Entity entity = (Entity) object;
        if (entity.hasCustomName() || entity.isCurrentlyGlowing() || entity.isVehicle()) {
            return EntityKind.PROTECTED;
        }
        // Pelo nome do registro, que não muda de pacote entre as versões.
        switch (BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath()) {
            case "player":
            case "wither":
            case "ender_dragon":
                return EntityKind.PROTECTED;
            case "item":
            case "experience_orb":
                return EntityKind.DROP;
            case "item_frame":
            case "glow_item_frame":
            case "painting":
                return EntityKind.DECOR;
            default:
                return EntityKind.OTHER;
        }
    }

    @Override
    public double[] bounds(Object entity) {
        AABB box = ((Entity) entity).getBoundingBox();
        return new double[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ};
    }

    @Override
    public boolean opaque(int x, int y, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return false;
        }
        probe.set(x, y, z);
        BlockState state = mc.level.getBlockState(probe);
        return state.canOcclude() && state.isCollisionShapeFullBlock(mc.level, probe);
    }

    @Override
    public int particles() {
        try {
            return Integer.parseInt(Minecraft.getInstance().particleEngine.countParticles());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
