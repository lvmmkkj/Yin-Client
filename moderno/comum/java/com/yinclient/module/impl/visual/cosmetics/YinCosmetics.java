package com.yinclient.module.impl.visual.cosmetics;

import com.yinclient.moderno.module.YinModule;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** Capas, asas, acessórios e auras desenhados sobre o seu personagem. */
public final class YinCosmetics extends YinModule {

    private static final String NONE = "Nenhum";

    private final Map<Slot, ModeSetting> choices = new EnumMap<>(Slot.class);
    private final Map<Slot, ColorSetting> colors = new EnumMap<>(Slot.class);
    private final Map<Slot, ModeSetting> effects = new EnumMap<>(Slot.class);
    private final Map<Slot, ColorSetting> seconds = new EnumMap<>(Slot.class);
    private final Map<Slot, ModeSetting> styles = new EnumMap<>(Slot.class);
    private final ModeSetting outfit;
    private final BooleanSetting shuffle = new BooleanSetting("Sortear um visual", false);
    private final ColorSetting capeDetail;
    /** A capa da conta fica escondida mesmo sem capa do client, a não ser que se peça o contrário. */
    private final ModeSetting accountCape;
    private final NumberSetting wingSize;
    private final NumberSetting animation;
    private final NumberSetting capeFlow;
    private final NumberSetting wingFlap;
    private final NumberSetting wingSpread;
    private final NumberSetting headSize;
    private final NumberSetting headLift;
    private final NumberSetting faceLift;
    private final NumberSetting bodySize;
    private final NumberSetting auraSize;
    private final NumberSetting auraSpeed;
    private final Random random = new Random();
    private final CosmeticAccess access;

    /** @param directory a pasta de dados do client, onde fica a decisão de acesso */
    public YinCosmetics(java.io.File directory) {
        super("Cosmetics", Category.VISUAL);
        access = new CosmeticAccess(directory);
        String[] outfits = new String[Outfit.values().length + 1];
        outfits[0] = NONE;
        for (int i = 0; i < Outfit.values().length; i++) {
            outfits[i + 1] = Outfit.values()[i].title();
        }
        outfit = register(new ModeSetting("Conjunto pronto", NONE, outfits));
        register(shuffle);
        // Os nomes das configurações são os do client 1.8.9, para os perfis valerem nas duas edições.
        add(Slot.CAPE, "Capa", 4, "Cor da capa", 0xFF8B7BFF);
        capeDetail = register(new ColorSetting("Cor do desenho da capa", 0xFFF2F3F7));
        accountCape = register(new ModeSetting("Capa da Mojang", "Escondida", "Escondida", "Visível"));
        add(Slot.WINGS, "Asas", 0, "Cor das asas", 0xFFECEEF4);
        wingSize = register(new NumberSetting("Tamanho das asas (%)", 100, Loadout.MIN_WINGS, Loadout.MAX_WINGS, 10));
        add(Slot.HEAD, "Acessório", 0, "Cor do acessório", 0xFFF5C84C);
        add(Slot.FACE, "Rosto", 0, "Cor do rosto", 0xFF23252E);
        add(Slot.BODY, "Corpo", 0, "Cor do corpo", 0xFFC8474F);
        add(Slot.AURA, "Aura", 0, "Cor da aura", 0xFF7CE7FF);
        animation = register(new NumberSetting("Velocidade das animações (%)", 100, 0, 200, 10));
        capeFlow = register(new NumberSetting("Balanço da capa (%)", 100, 0, 150, 10));
        wingFlap = register(new NumberSetting("Batida das asas (%)", 100, 0, 250, 10));
        wingSpread = register(new NumberSetting("Abertura das asas (%)", 100, 50, 150, 10));
        headSize = register(new NumberSetting("Tamanho do acessório (%)", 100, 70, 150, 5));
        headLift = register(new NumberSetting("Altura do acessório", 0, -2, 4, 0.5));
        faceLift = register(new NumberSetting("Altura do item do rosto", 0, -2, 2, 0.5));
        bodySize = register(new NumberSetting("Tamanho do item do corpo (%)", 100, 70, 140, 5));
        auraSize = register(new NumberSetting("Tamanho da aura (%)", 100, 60, 160, 10));
        auraSpeed = register(new NumberSetting("Velocidade da aura (%)", 100, 20, 250, 10));
        for (Slot slot : Slot.values()) {
            String title = slot.title().toLowerCase(Locale.ROOT);
            effects.put(slot, register(new ModeSetting("Efeito da cor: " + title, Efeito.FIXED,
                    Efeito.FIXED, Efeito.PULSE, Efeito.TWO)));
            seconds.put(slot, register(new ColorSetting("Segunda cor: " + title, 0xFF4CD3F0)));
            if (slot != Slot.CAPE) {
                styles.put(slot, register(new ModeSetting("Estilo: " + title, Loadout.REAL, Loadout.REAL,
                        Loadout.PIXEL)));
            }
        }
    }

    private void add(Slot slot, String name, int initial, String colorName, int color) {
        String[] options = slot.options();
        choices.put(slot, register(new ModeSetting(name, options[initial], options)));
        colors.put(slot, register(new ColorSetting(colorName, color)));
    }

    @Override
    public boolean listed(Setting<?> setting) {
        for (Slot slot : Slot.values()) {
            if (setting == seconds.get(slot)) {
                return Efeito.TWO.equals(effects.get(slot).get());
            }
        }
        return true;
    }

    public int chosen(Slot slot) {
        return selected(slot);
    }

    public CosmeticAccess access() {
        return access;
    }

    /** O efeito de cor do lugar: fixa, pulsar ou duas cores. */
    public ModeSetting effect(Slot slot) {
        return effects.get(slot);
    }

    /** Realista ou Pixel; nulo para as capas, que têm um desenho só. */
    public ModeSetting style(Slot slot) {
        return styles.get(slot);
    }

    private String drawing(Slot slot) {
        ModeSetting chosen = styles.get(slot);
        return chosen == null ? Loadout.REAL : chosen.get();
    }

    /** O ajuste de tamanho, altura ou balanço do lugar. */
    public NumberSetting adjust(Slot slot) {
        switch (slot) {
            case CAPE:
                return capeFlow;
            case WINGS:
                return wingSize;
            case HEAD:
                return headSize;
            case FACE:
                return faceLift;
            case BODY:
                return bodySize;
            default:
                return auraSize;
        }
    }

    /** Mostrar ou esconder a capa da conta quando não há capa do client. */
    public ModeSetting accountCape() {
        return accountCape;
    }

    @Override
    public boolean hidesCape() {
        return !access.isSuspended() && (selected(Slot.CAPE) != 0 || "Escondida".equals(accountCape.get()));
    }

    /** Tira tudo o que está vestido. */
    public void clear() {
        for (Slot slot : Slot.values()) {
            choices.get(slot).set(slot.option(0));
        }
    }

    public void choose(Slot slot, int index) {
        choices.get(slot).set(slot.option(index));
    }

    public ColorSetting paint(Slot slot) {
        return colors.get(slot);
    }

    /** O visual de quem está no menu: o mesmo desenho do jogo, num instante dado. */
    public Recorder preview(float age) {
        return dress(false, 0, 0, 0, age);
    }

    /** Só um item, na cor dada, para a miniatura do catálogo. */
    public Recorder thumbnail(Slot slot, int index, int argb) {
        Recorder recorder = new Recorder();
        Art.draw(recorder, new Loadout().wear(slot, index, argb).style(slot, drawing(slot)), false, 0, 0, 0, 0);
        return recorder;
    }

    private int selected(Slot slot) {
        return Math.max(0, choices.get(slot).getModes().indexOf(choices.get(slot).get()));
    }

    /** Veste um conjunto pronto. */
    public void wear(Outfit set) {
        for (Slot slot : Slot.values()) {
            choices.get(slot).set(slot.option(set.item(slot)));
            if (set.item(slot) != 0) {
                colors.get(slot).setRainbow(false);
                colors.get(slot).set(set.color(slot));
                effects.get(slot).set(Efeito.FIXED);
            }
        }
    }

    /** Sorteia um item e uma cor para cada lugar; alguns ficam vazios. */
    public void roll() {
        for (Slot slot : Slot.values()) {
            boolean empty = slot != Slot.CAPE && random.nextInt(100) < 35;
            choices.get(slot).set(slot.option(empty ? 0 : 1 + random.nextInt(slot.count() - 1)));
            colors.get(slot).setRainbow(false);
            colors.get(slot).set(0xFF000000 | java.awt.Color.HSBtoRGB(random.nextFloat(),
                    0.35F + 0.5F * random.nextFloat(), 0.75F + 0.25F * random.nextFloat()));
        }
    }

    @Override
    public void tick() {
        String chosen = outfit.get();
        if (!NONE.equals(chosen)) {
            for (Outfit set : Outfit.values()) {
                if (set.title().equals(chosen)) {
                    wear(set);
                }
            }
            outfit.set(NONE);
        }
        if (shuffle.get()) {
            roll();
            shuffle.set(false);
        }
    }

    /** Cor de um lugar neste instante, com o efeito escolhido. */
    private int tone(Slot slot) {
        return Efeito.apply(effects.get(slot).get(), colors.get(slot).current(), seconds.get(slot).current(),
                System.currentTimeMillis());
    }

    private Loadout own() {
        Loadout loadout = new Loadout();
        for (Slot slot : Slot.values()) {
            loadout.wear(slot, selected(slot), tone(slot)).style(slot, drawing(slot));
        }
        loadout.capeDetail(capeDetail.current()).wingSize(wingSize.get().intValue());
        loadout.capeFlow = capeFlow.get().intValue();
        loadout.wingFlap = wingFlap.get().intValue();
        loadout.wingSpread = wingSpread.get().intValue();
        loadout.headSize = headSize.get().intValue();
        loadout.headLift = headLift.getFloat();
        loadout.faceLift = faceLift.getFloat();
        loadout.bodySize = bodySize.get().intValue();
        loadout.auraSize = auraSize.get().intValue();
        loadout.auraSpeed = auraSpeed.get().intValue();
        return loadout;
    }

    @Override
    public Recorder dress(boolean sneaking, float swing, float headYaw, float headPitch, float age) {
        if (access.isSuspended()) {
            return null;
        }
        Loadout loadout = own();
        if (loadout.isEmpty()) {
            return null;
        }
        Recorder recorder = new Recorder();
        Art.draw(recorder, loadout, sneaking, swing, headYaw, headPitch, age * animation.getFloat() / 100.0F);
        return recorder;
    }
}
