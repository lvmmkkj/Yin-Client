package com.yinclient.moderno.game;

import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.mixin.OptionAccess;
import com.yinclient.module.impl.performance.OptionOverride;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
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

    /** A consulta de tecla muda de assinatura entre as versões. */
    protected abstract boolean rawKeyDown(int code);

    @Override
    public boolean menuKeyDown() {
        return rawKeyDown(InputConstants.KEY_RSHIFT);
    }

    @Override
    public boolean hotkeyDown(Hotkey key) {
        switch (key) {
            case Z:
                return rawKeyDown(InputConstants.KEY_Z);
            case X:
                return rawKeyDown(InputConstants.KEY_X);
            case V:
                return rawKeyDown(InputConstants.KEY_V);
            case R:
                return rawKeyDown(InputConstants.KEY_R);
            case G:
                return rawKeyDown(InputConstants.KEY_G);
            case LEFT_ALT:
                return rawKeyDown(InputConstants.KEY_LALT);
            default:
                return rawKeyDown(InputConstants.KEY_C);
        }
    }

    private static LocalPlayer self() {
        return Minecraft.getInstance().player;
    }

    private static Equipment piece(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        int max = stack.isDamageableItem() ? stack.getMaxDamage() : 0;
        return new Equipment(stack, max - (max > 0 ? stack.getDamageValue() : 0), max, stack.getCount());
    }

    @Override
    public List<Equipment> equipment(boolean held) {
        LocalPlayer player = self();
        List<Equipment> pieces = new ArrayList<>();
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
            if (held || slot != EquipmentSlot.MAINHAND) {
                pieces.add(player == null ? null : piece(player.getItemBySlot(slot)));
            }
        }
        return pieces;
    }

    @Override
    public List<Equipment> sampleEquipment(boolean held) {
        List<Equipment> pieces = new ArrayList<>(Arrays.asList(
                piece(new ItemStack(Items.DIAMOND_HELMET)), piece(new ItemStack(Items.DIAMOND_CHESTPLATE)),
                piece(new ItemStack(Items.DIAMOND_LEGGINGS)), piece(new ItemStack(Items.DIAMOND_BOOTS))));
        if (held) {
            pieces.add(piece(new ItemStack(Items.DIAMOND_SWORD)));
        }
        return pieces;
    }

    private static String translated(String key) {
        return Component.translatable(key).getString();
    }

    private static String title(MobEffectInstance effect) {
        String name = translated(effect.getDescriptionId());
        int level = effect.getAmplifier() + 1;
        if (level <= 1) {
            return name;
        }
        String key = "enchantment.level." + level;
        String numeral = translated(key);
        return name + " " + (numeral.equals(key) ? Integer.toString(level) : numeral);
    }

    @Override
    public List<String[]> effects() {
        LocalPlayer player = self();
        if (player == null || player.getActiveEffects().isEmpty()) {
            return Collections.emptyList();
        }
        List<String[]> lines = new ArrayList<>();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            int seconds = effect.getDuration() / 20;
            lines.add(new String[]{title(effect), effect.isInfiniteDuration() ? "Sem fim"
                    : String.format("%d:%02d", seconds / 60, seconds % 60)});
        }
        // Ordem fixa para as linhas não trocarem de lugar.
        lines.sort(Comparator.comparing((String[] line) -> line[0]));
        return lines;
    }

    @Override
    public Object player() {
        return self();
    }

    @Override
    public boolean isSelf(Object entity) {
        return entity != null && entity == self();
    }

    @Override
    public int ownHurtTime() {
        return self() == null ? 0 : self().hurtTime;
    }

    @Override
    public int livingId(Object entity) {
        return entity instanceof LivingEntity ? ((LivingEntity) entity).getId() : -1;
    }

    @Override
    public int hurtTime(int id) {
        Minecraft mc = Minecraft.getInstance();
        Entity entity = mc.level == null ? null : mc.level.getEntity(id);
        return entity instanceof LivingEntity ? ((LivingEntity) entity).hurtTime : -1;
    }

    @Override
    public double reachTo(Object entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.hitResult instanceof EntityHitResult)
                || ((EntityHitResult) mc.hitResult).getEntity() != entity) {
            return -1;
        }
        return mc.player.getEyePosition().distanceTo(mc.hitResult.getLocation());
    }

    @Override
    public boolean aimingAtLiving() {
        Minecraft mc = Minecraft.getInstance();
        return mc.hitResult instanceof EntityHitResult
                && ((EntityHitResult) mc.hitResult).getEntity() instanceof LivingEntity;
    }

    @Override
    public boolean spectator() {
        return self() != null && self().isSpectator();
    }

    @Override
    public float guiScale() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override
    public float pitch() {
        return self() == null ? 0 : self().getXRot();
    }

    @Override
    public boolean smoothCamera() {
        return options().smoothCamera;
    }

    @Override
    public void smoothCamera(boolean smooth) {
        options().smoothCamera = smooth;
    }

    @Override
    public Runnable thirdPerson() {
        CameraType before = options().getCameraType();
        options().setCameraType(CameraType.THIRD_PERSON_BACK);
        return () -> options().setCameraType(before);
    }

    @Override
    public OptionOverride<Double> gamma(UnaryOperator<Double> target) {
        OptionInstance<Double> option = options().gamma();
        // Sempre direto no valor: o jogo recusaria um brilho acima do máximo.
        return new OptionOverride<>(option::get, value -> ((OptionAccess) (Object) option).yin$setRaw(value), target);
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
