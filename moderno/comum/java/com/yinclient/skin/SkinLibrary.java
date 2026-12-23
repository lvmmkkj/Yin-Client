package com.yinclient.skin;

import com.yinclient.staff.client.SkinShare;
import com.yinclient.staff.common.SkinPng;
import org.apache.logging.log4j.LogManager;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Skins de contas offline nas versões novas: a pasta de PNGs, a escolha de cada nome e a cópia
 * da skin de um nick original. O jogo em si entra por {@link Textures}.
 */
public final class SkinLibrary {

    private static final long REFRESH_MILLIS = 2000;

    /** Parte que depende da versão do jogo. */
    public interface Textures {
        /** Registra um PNG 64x64 como textura de skin e devolve o identificador da textura. */
        Object create(byte[] png);

        void drop(Object texture);
    }

    /** A pele e o formato dos braços. */
    public static final class Look {
        public final Object texture;
        public final boolean thin;

        Look(Object texture, boolean thin) {
            this.texture = texture;
            this.thin = thin;
        }
    }

    private static final class Loaded {
        final long stamp;
        final Object texture;
        long checkAt;

        Loaded(long stamp, Object texture) {
            this.stamp = stamp;
            this.texture = texture;
        }
    }

    private final File folder;
    private final SkinChoices choices;
    private final Textures textures;
    private final Consumer<Runnable> mainThread;
    private final Map<String, Loaded> loaded = new HashMap<>();
    private final Map<String, Object> others = new HashMap<>();
    private List<String> names = Collections.emptyList();
    private long namesAt;
    private volatile boolean downloading;
    private String status = "";
    private SkinShare share;
    private String outgoingState = "";
    private SkinShare.Own outgoing;

    public SkinLibrary(File data, Textures textures, Consumer<Runnable> mainThread) {
        this.folder = new File(data, "skins");
        this.choices = new SkinChoices(new File(data, "skins.json"));
        this.textures = textures;
        this.mainThread = mainThread;
        try {
            choices.load();
        } catch (IOException e) {
            LogManager.getLogger("YinClient").warn("Escolhas de skin ilegíveis", e);
        }
    }

    public void connect(SkinShare share) {
        this.share = share;
    }

    public SkinShare share() {
        return share;
    }

    /** A pasta, criada na primeira vez que for pedida. */
    public File folder() {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            LogManager.getLogger("YinClient").warn("Não foi possível criar a pasta de skins");
        }
        return folder;
    }

    /** Os arquivos da pasta; relidos a cada poucos segundos. */
    public List<String> files() {
        long now = System.currentTimeMillis();
        if (now >= namesAt) {
            namesAt = now + REFRESH_MILLIS;
            names = SkinImages.list(folder);
        }
        return names;
    }

    public String fileOf(String name) {
        SkinChoices.Choice choice = choices.get(name);
        return choice == null ? "" : choice.file;
    }

    public boolean isThin(String name) {
        SkinChoices.Choice choice = choices.get(name);
        return choice != null && choice.thin;
    }

    /** Guarda na pasta uma cópia do PNG escolhido; devolve o nome do arquivo. */
    public String add(File source) throws IOException {
        String file = SkinImages.add(folder(), source);
        namesAt = 0;
        return file;
    }

    /** Usa um arquivo da pasta, reconhecendo o formato dos braços pela imagem. */
    public void choose(String name, String file) throws IOException {
        BufferedImage image = SkinImages.isSkinName(file) ? SkinImages.read(new File(folder, file)) : null;
        if (image == null) {
            throw new IllegalArgumentException("Use um PNG de skin, com 64x64 ou 64x32 pixels.");
        }
        choices.set(name, file, SkinImages.looksThin(image));
        if (!downloading) {
            status = "";
        }
    }

    public void setThin(String name, boolean thin) throws IOException {
        SkinChoices.Choice choice = choices.get(name);
        if (choice != null) {
            choices.set(name, choice.file, thin);
        }
    }

    public void clear(String name) throws IOException {
        choices.clear(name);
    }

    public boolean isDownloading() {
        return downloading;
    }

    public String status() {
        return status;
    }

    /** A skin escolhida para o nome, ou {@code null} se ele usa a do jogo. */
    public Look chosen(String name) {
        SkinChoices.Choice choice = name == null ? null : choices.get(name);
        if (choice == null) {
            return null;
        }
        Object texture = texture(choice.file);
        return texture == null ? null : new Look(texture, choice.thin);
    }

    /** O PNG da skin escolhida para o nome, ou {@code null} se ele usa a do jogo. */
    public byte[] chosenPng(String name) {
        SkinShare.Own own = outgoing(name);
        return own == null ? null : own.png();
    }

    /** A skin que outro usuário do client compartilhou para esse nick, ou {@code null}. */
    public Look shared(String name) {
        SkinShare.Remote remote = share == null || name == null ? null : share.find(name);
        if (remote == null) {
            return null;
        }
        Object texture = others.get(remote.hash);
        if (texture == null && !others.containsKey(remote.hash)) {
            texture = create(remote.file);
            others.put(remote.hash, texture);
        }
        return texture == null ? null : new Look(texture, remote.thin);
    }

    /** A skin da conta em uso, pronta para compartilhar, ou {@code null} se não há o que enviar. */
    public SkinShare.Own outgoing(String name) {
        SkinChoices.Choice choice = choices.get(name);
        if (choice == null || !SkinImages.isSkinName(choice.file)) {
            return null;
        }
        File source = new File(folder, choice.file);
        String state = choice.file + ":" + choice.thin + ":" + source.lastModified();
        if (!state.equals(outgoingState)) {
            outgoingState = state;
            outgoing = null;
            try {
                byte[] png = SkinImages.read(source) == null ? null
                        : SkinPng.normalize(Files.readAllBytes(source.toPath()));
                if (png != null) {
                    outgoing = new SkinShare.Own(png, choice.thin);
                }
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("YinClient").warn("Skin não preparada para envio", e);
            }
        }
        return outgoing;
    }

    /** Copia para a pasta a skin de um nick original e a veste no nome dado. Não trava o jogo. */
    public void copy(String nick, String name) {
        if (downloading) {
            return;
        }
        downloading = true;
        status = "Buscando a skin de " + nick + "...";
        Thread worker = new Thread(() -> {
            MojangSkins.Skin skin = null;
            String failure = null;
            try {
                skin = MojangSkins.fetch(nick, MojangSkins.HTTP);
            } catch (IOException e) {
                LogManager.getLogger("YinClient").warn("Skin não copiada: " + e);
                failure = e.getClass() == IOException.class ? e.getMessage()
                        : "Não foi possível falar com a Mojang. Confira a internet.";
            }
            MojangSkins.Skin result = skin;
            String problem = failure;
            mainThread.accept(() -> finish(name, result, problem));
        }, "YinClient-Skin");
        worker.setDaemon(true);
        worker.start();
    }

    private void finish(String name, MojangSkins.Skin skin, String problem) {
        downloading = false;
        if (skin == null) {
            status = problem;
            return;
        }
        // O prefixo evita sobrescrever um arquivo colocado à mão.
        String file = "mojang_" + skin.name + ".png";
        try {
            Files.write(new File(folder(), file).toPath(), skin.png);
            loaded.remove(file);
            namesAt = 0;
            choose(name, file);
            setThin(name, skin.thin);
            status = "Skin de " + skin.name + " aplicada.";
        } catch (IOException | IllegalArgumentException e) {
            LogManager.getLogger("YinClient").warn("Falha ao guardar a skin", e);
            status = "A skin veio, mas não pôde ser salva. Veja o log.";
        }
    }

    private Object texture(String file) {
        if (!SkinImages.isSkinName(file)) {
            return null;
        }
        long now = System.currentTimeMillis();
        Loaded entry = loaded.get(file);
        if (entry != null && now < entry.checkAt) {
            return entry.texture;
        }
        File source = new File(folder, file);
        long stamp = source.lastModified();
        if (entry == null || entry.stamp != stamp) {
            if (entry != null && entry.texture != null) {
                textures.drop(entry.texture);
            }
            entry = new Loaded(stamp, create(source));
            loaded.put(file, entry);
        }
        entry.checkAt = now + REFRESH_MILLIS;
        return entry.texture;
    }

    private Object create(File file) {
        try {
            byte[] png = SkinPng.normalize(Files.readAllBytes(file.toPath()));
            return png == null ? null : textures.create(square(png));
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("YinClient").warn("Skin ilegível: " + file.getName(), e);
            return null;
        }
    }

    /** As skins antigas, de 64x32, ganham a metade de baixo como o jogo faz. */
    /**
     * A skin da conta original com esse nick, direto da Mojang; {@code null} se não houver. Faz pedidos
     * de rede: só fora da thread do jogo. {@code thin[0]} recebe se o modelo é de braço fino.
     */
    public static byte[] mojangSkin(String nick, boolean[] thin) {
        try {
            MojangSkins.Skin skin = MojangSkins.fetch(nick, MojangSkins.HTTP);
            if (thin != null && thin.length > 0) {
                thin[0] = skin.thin;
            }
            return skin.png;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public static byte[] square(byte[] png) throws IOException {
        BufferedImage image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
        if (image == null || image.getHeight() == 64) {
            return png;
        }
        BufferedImage full = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = full.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        int[][] parts = {{0, 16, 16, 32, 4, 4}, {8, 16, 16, 32, 4, 4}, {0, 20, 24, 32, 4, 12}, {4, 20, 16, 32, 4, 12},
                {8, 20, 8, 32, 4, 12}, {12, 20, 16, 32, 4, 12}, {44, 16, -8, 32, 4, 4}, {48, 16, -8, 32, 4, 4},
                {40, 20, 0, 32, 4, 12}, {44, 20, -8, 32, 4, 12}, {48, 20, -16, 32, 4, 12}, {52, 20, -8, 32, 4, 12}};
        for (int[] p : parts) {
            for (int ix = 0; ix < p[4]; ix++) {
                for (int iy = 0; iy < p[5]; iy++) {
                    full.setRGB(p[0] + p[2] + (p[4] - 1 - ix), p[1] + p[3] + iy, image.getRGB(p[0] + ix, p[1] + iy));
                }
            }
        }
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(full, "png", out);
        return out.toByteArray();
    }
}
