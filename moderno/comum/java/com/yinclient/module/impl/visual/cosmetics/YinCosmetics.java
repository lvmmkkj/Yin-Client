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
    private final java.io.File capes;
    private final com.yinclient.setting.StringSetting capeImage;
    private String loadedName = "";
    private long loadedStamp;
    private int[] loaded;

    /** @param directory a pasta de dados do client, onde fica a decisão de acesso */
    public YinCosmetics(java.io.File directory) {
        super("Cosmetics", Category.VISUAL);
        access = new CosmeticAccess(directory);
        capes = new java.io.File(directory, "capas");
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
        capeImage = register(new com.yinclient.setting.StringSetting("Imagem da capa", "", 120));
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
        headLift = register(new NumberSetting("Altura do acessório", 0, -3, 5, 0.5));
        faceLift = register(new NumberSetting("Altura do item do rosto", 0, -3, 3, 0.5));
        bodySize = register(new NumberSetting("Tamanho do item do corpo (%)", 100, 70, 140, 5));
        auraSize = register(new NumberSetting("Tamanho da aura (%)", 100, 60, 160, 10));
        auraSpeed = register(new NumberSetting("Velocidade da aura (%)", 100, 20, 250, 10));
        for (Slot slot : Slot.values()) {
            String title = slot.title().toLowerCase(Locale.ROOT);
            effects.put(slot, register(new ModeSetting("Efeito da cor: " + title, Efeito.FIXED,
                    Efeito.FIXED, Efeito.PULSE, Efeito.TWO)));
            seconds.put(slot, register(new ColorSetting("Segunda cor: " + title, 0xFF4CD3F0)));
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

    /** Altura do acessório da cabeça; o rosto usa o ajuste principal. */
    public NumberSetting headLift() {
        return headLift;
    }

    /** Mostrar ou esconder a capa da conta quando não há capa do client. */
    public ModeSetting accountCape() {
        return accountCape;
    }

    @Override
    public boolean hidesCape() {
        return !access.isSuspended() && (worn(Slot.CAPE) != 0 || "Escondida".equals(accountCape.get()));
    }

    public String capeImage() {
        return capeImage.get();
    }

    /** A pasta das imagens de capa, criada na primeira vez que for pedida. */
    public java.io.File capeFolder() {
        if (!capes.isDirectory() && !capes.mkdirs()) {
            System.err.println("[Yin Client] Não foi possível criar a pasta de capas");
        }
        return capes;
    }

    /** Copia a imagem escolhida para a pasta de capas e passa a usá-la; falso se o arquivo não servir. */
    public boolean useImage(java.io.File source) {
        if (access.isSuspended() || !access.acceptedRules() || shrink(source) == null) {
            return false;
        }
        java.io.File target = new java.io.File(capeFolder(), source.getName());
        try {
            if (!target.getCanonicalFile().equals(source.getCanonicalFile())) {
                java.nio.file.Files.copy(source.toPath(), target.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (java.io.IOException e) {
            System.err.println("[Yin Client] Não foi possível copiar a capa: " + e.getMessage());
            return false;
        }
        capeImage.set(target.getName());
        if (selected(Slot.CAPE) == 0) {
            choices.get(Slot.CAPE).set(Slot.CAPE.option(1));
        }
        return true;
    }

    /** Passa para a próxima imagem da pasta; depois da última, volta à capa desenhada. */
    public void nextImage() {
        if (access.isSuspended() || !access.acceptedRules()) {
            return;
        }
        String[] files = capeFolder().list((folder, name) -> name.toLowerCase(java.util.Locale.ROOT)
                .matches(".*\\.(png|jpe?g|gif|bmp)"));
        if (files == null || files.length == 0) {
            capeImage.set("");
            return;
        }
        java.util.Arrays.sort(files, String.CASE_INSENSITIVE_ORDER);
        int next = java.util.Arrays.asList(files).indexOf(capeImage.get()) + 1;
        capeImage.set(next < files.length ? files[next] : "");
        if (!capeImage.get().isEmpty() && selected(Slot.CAPE) == 0) {
            choices.get(Slot.CAPE).set(Slot.CAPE.option(1));
        }
    }

    /** A imagem escolhida reduzida à grade da capa, ou {@code null}; relida quando o arquivo muda. */
    private int[] image() {
        String name = capeImage.get();
        if (name.isEmpty() || !access.acceptedRules() || !new java.io.File(name).getName().equals(name)) {
            return null;
        }
        java.io.File file = new java.io.File(capes, name);
        long stamp = file.lastModified();
        if (!name.equals(loadedName) || stamp != loadedStamp) {
            loadedName = name;
            loadedStamp = stamp;
            loaded = shrink(file);
        }
        return loaded;
    }

    /** Recorta no meio em 10 x 16 e reduz; {@code null} se o arquivo não der para ler. */
    static int[] shrink(java.io.File file) {
        if (!file.isFile() || file.length() > 20 * 1024 * 1024) {
            return null;
        }
        try (javax.imageio.stream.ImageInputStream in = javax.imageio.ImageIO.createImageInputStream(file)) {
            java.util.Iterator<javax.imageio.ImageReader> readers = javax.imageio.ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            javax.imageio.ImageReader reader = readers.next();
            reader.setInput(in);
            // Imagem gigante nem é aberta: estouraria a memória do jogo.
            if (reader.getWidth(0) > 12000 || reader.getHeight(0) > 12000) {
                return null;
            }
            java.awt.image.BufferedImage source = reader.read(0);
            double scale = Math.max(Recorder.IMAGE_COLUMNS / (double) source.getWidth(),
                    Recorder.IMAGE_ROWS / (double) source.getHeight());
            int width = (int) Math.ceil(source.getWidth() * scale);
            int height = (int) Math.ceil(source.getHeight() * scale);
            java.awt.image.BufferedImage small = new java.awt.image.BufferedImage(Recorder.IMAGE_COLUMNS,
                    Recorder.IMAGE_ROWS, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D graphics = small.createGraphics();
            graphics.drawImage(source.getScaledInstance(width, height, java.awt.Image.SCALE_AREA_AVERAGING),
                    (Recorder.IMAGE_COLUMNS - width) / 2, (Recorder.IMAGE_ROWS - height) / 2, null);
            graphics.dispose();
            return small.getRGB(0, 0, Recorder.IMAGE_COLUMNS, Recorder.IMAGE_ROWS, null, 0,
                    Recorder.IMAGE_COLUMNS);
        } catch (java.io.IOException | RuntimeException e) {
            System.err.println("[Yin Client] Imagem de capa ilegível: " + e.getMessage());
            return null;
        }
    }

    /** Tira tudo o que está vestido. */
    public void clear() {
        capeImage.set("");
        for (Slot slot : Slot.values()) {
            choices.get(slot).set(slot.option(0));
        }
    }

    public void choose(Slot slot, int index) {
        if (CosmeticAccess.unlocked(slot.option(index))) {
            choices.get(slot).set(slot.option(index));
        }
    }

    /** O item desenhado: um exclusivo sem apoio ativo não aparece, mas a escolha fica salva. */
    private int worn(Slot slot) {
        return CosmeticAccess.unlocked(slot.option(selected(slot))) ? selected(slot) : 0;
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
        Art.draw(recorder, new Loadout().wear(slot, index, argb), false, 0, 0, 0, 0);
        return recorder;
    }

    private int selected(Slot slot) {
        return Math.max(0, choices.get(slot).getModes().indexOf(choices.get(slot).get()));
    }

    /** Veste um conjunto pronto. */
    public void wear(Outfit set) {
        capeImage.set("");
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
        capeImage.set("");
        for (Slot slot : Slot.values()) {
            boolean empty = slot != Slot.CAPE && random.nextInt(100) < 35;
            String pick = slot.option(empty ? 0 : 1 + random.nextInt(slot.count() - 1));
            while (!CosmeticAccess.unlocked(pick)) {
                pick = slot.option(1 + random.nextInt(slot.count() - 1));
            }
            choices.get(slot).set(pick);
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
            loadout.wear(slot, worn(slot), tone(slot));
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
        recorder.cape = image();
        if (recorder.cape != null) {
            loadout.capeTexture = 0;
        }
        Art.draw(recorder, loadout, sneaking, swing, headYaw, headPitch, age * animation.getFloat() / 100.0F);
        return recorder;
    }
}
