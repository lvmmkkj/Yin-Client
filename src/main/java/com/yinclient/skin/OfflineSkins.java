package com.yinclient.skin;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.yinclient.account.AccountList;
import com.yinclient.staff.client.SkinShare;
import com.yinclient.staff.common.SkinPng;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.ImageBufferDownload;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import org.apache.logging.log4j.LogManager;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Troca de skin para contas offline. A escolha é guardada por nome e vale neste computador;
 * outros usuários do client só a veem se o dono ligar o compartilhamento e eles aceitarem ver.
 */
public final class OfflineSkins {

    private static final long REFRESH_MILLIS = 2000;

    /** A pele e o formato dos braços de um personagem. */
    public static final class Look {
        public final ResourceLocation texture;
        public final boolean thin;

        Look(ResourceLocation texture, boolean thin) {
            this.texture = texture;
            this.thin = thin;
        }

        public String type() {
            return thin ? "slim" : "default";
        }
    }

    private final File folder;
    private final SkinChoices choices;
    private final BooleanSupplier blocked;
    private final Map<String, Loaded> loaded = new HashMap<String, Loaded>();
    private List<String> names = Collections.emptyList();
    private volatile long namesAt;
    /** Última sessão examinada, para não repetir a conta a cada quadro. */
    private Session session;
    private boolean offline;
    /** A skin que o jogo daria à conta atual. */
    private UUID owner;
    private Look account;
    private volatile boolean downloading;
    private String status = "";
    private SkinShare share;
    private final Map<String, ResourceLocation> others = new HashMap<String, ResourceLocation>();
    /** A skin pronta para envio, refeita só quando a escolha ou o arquivo mudam. */
    private String outgoingState = "";
    private SkinShare.Own outgoing;

    public OfflineSkins(File data, BooleanSupplier blocked) {
        this.folder = new File(data, "skins");
        this.choices = new SkinChoices(new File(data, "skins.json"));
        this.blocked = blocked;
        try {
            choices.load();
        } catch (IOException e) {
            LogManager.getLogger("YinClient").warn("Escolhas de skin ilegíveis", e);
        }
    }

    /** Contas originais têm um token assinado e um UUID da Mojang; as demais são offline. */
    public static boolean isOffline(String token, UUID id) {
        return id == null || id.version() != 4 || token == null || token.indexOf('.') < 0;
    }

    public boolean isOfflineSession() {
        Session current = Minecraft.getMinecraft().getSession();
        if (current != session) {
            session = current;
            offline = isOffline(current.getToken(), current.getProfile().getId());
        }
        return offline;
    }

    public void connect(SkinShare share) {
        this.share = share;
    }

    public SkinShare share() {
        return share;
    }

    /** @return a skin que o client deve mostrar para este jogador, ou {@code null} */
    public Look override(GameProfile profile) {
        Look own = override(profile.getName());
        if (own != null || share == null) {
            return own;
        }
        // Só jogadores de servidor offline: a skin de uma conta original nunca é trocada.
        UUID id = profile.getId();
        if (id == null || id.version() != 3) {
            return null;
        }
        SkinShare.Remote remote = share.find(profile.getName());
        if (remote == null) {
            return null;
        }
        ResourceLocation texture = others.get(remote.hash);
        if (texture == null && !others.containsKey(remote.hash)) {
            texture = load(remote.file);
            others.put(remote.hash, texture);
        }
        return texture == null ? null : new Look(texture, remote.thin);
    }

    /** @return a skin da conta em uso para compartilhar, ou {@code null} se não há o que enviar */
    public SkinShare.Own outgoing() {
        String name = Minecraft.getMinecraft().getSession().getUsername();
        SkinChoices.Choice choice = choices.get(name);
        if (choice == null || isBlocked() || !isOfflineSession() || !SkinImages.isSkinName(choice.file)) {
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

    /** Os nicks de servidor offline na partida atual, fora o próprio. */
    public Collection<String> present() {
        List<String> result = new ArrayList<String>();
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient handler = mc.theWorld == null ? null : mc.getNetHandler();
        if (handler != null) {
            for (NetworkPlayerInfo info : handler.getPlayerInfoMap()) {
                GameProfile profile = info.getGameProfile();
                if (profile.getId() != null && profile.getId().version() == 3 && profile.getName() != null
                        && !profile.getName().equalsIgnoreCase(mc.getSession().getUsername())) {
                    result.add(profile.getName());
                }
            }
        }
        return result;
    }

    public boolean isBlocked() {
        return blocked.getAsBoolean();
    }

    /** @return a skin escolhida para a conta em uso, se este nome for o dela; senão {@code null} */
    public Look override(String name) {
        Session current = Minecraft.getMinecraft().getSession();
        if (name == null || !name.equals(current.getUsername()) || !isOfflineSession()) {
            return null;
        }
        return chosen(name);
    }

    /** @return a skin escolhida para um nome, ou {@code null} se ele usa a do jogo */
    public Look chosen(String name) {
        SkinChoices.Choice choice = choices.get(name);
        if (choice == null || isBlocked()) {
            return null;
        }
        ResourceLocation texture = texture(choice.file);
        return texture == null ? null : new Look(texture, choice.thin);
    }

    /** A aparência da conta em uso: a escolhida, a da conta original ou a padrão do jogo. */
    public Look current() {
        Minecraft mc = Minecraft.getMinecraft();
        Look own = override(mc.getSession().getUsername());
        if (own != null) {
            return own;
        }
        follow(mc);
        return account;
    }

    /** A aparência de um nome offline, esteja ele em uso ou não. */
    public Look preview(String name, UUID offlineId) {
        Look own = chosen(name);
        return own != null ? own : standard(offlineId);
    }

    /** A pele que o jogo daria a um nome offline. */
    public Look standard(String name) {
        return standard(AccountList.offlineId(name));
    }

    private static Look standard(UUID id) {
        return new Look(DefaultPlayerSkin.getDefaultSkin(id), "slim".equals(DefaultPlayerSkin.getSkinType(id)));
    }

    /** Começa pela pele padrão e troca pela da conta quando o jogo a entrega. */
    private void follow(Minecraft mc) {
        GameProfile profile = mc.getSession().getProfile();
        final UUID id = EntityPlayer.getUUID(profile);
        if (id.equals(owner)) {
            return;
        }
        owner = id;
        account = standard(id);
        if (profile.getId() == null) {
            return;
        }
        mc.getSkinManager().loadProfileTextures(profile, new SkinManager.SkinAvailableCallback() {
            @Override
            public void skinAvailable(MinecraftProfileTexture.Type type, ResourceLocation location,
                                      MinecraftProfileTexture texture) {
                if (type == MinecraftProfileTexture.Type.SKIN && id.equals(owner)) {
                    account = new Look(location, "slim".equals(texture.getMetadata("model")));
                }
            }
        }, false);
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

    /** @return o arquivo escolhido para o nome, ou vazio */
    public String fileOf(String name) {
        SkinChoices.Choice choice = choices.get(name);
        return choice == null ? "" : choice.file;
    }

    public boolean isThin(String name) {
        SkinChoices.Choice choice = choices.get(name);
        return choice != null && choice.thin;
    }

    /**
     * Guarda na pasta uma cópia do PNG escolhido. Pode rodar fora da thread do jogo; depois, use
     * {@link #choose}.
     *
     * @return o nome do arquivo criado
     * @throws IllegalArgumentException com o motivo, se o arquivo não servir
     */
    public String add(File source) throws IOException {
        String file = SkinImages.add(folder(), source);
        namesAt = 0;
        return file;
    }

    /** Usa um arquivo da pasta, reconhecendo o formato dos braços pela imagem. */
    public void choose(String name, String file) throws IOException {
        if (isBlocked()) {
            return;
        }
        BufferedImage image = SkinImages.isSkinName(file) ? SkinImages.read(new File(folder, file)) : null;
        if (image == null) {
            throw new IllegalArgumentException("Use um PNG de skin, com 64x64 ou 64x32 pixels.");
        }
        choices.set(name, file, SkinImages.looksThin(image));
        // Um aviso antigo de cópia não vale mais depois de outra escolha.
        if (!downloading) {
            status = "";
        }
    }

    public void setThin(String name, boolean thin) throws IOException {
        SkinChoices.Choice choice = choices.get(name);
        if (choice != null && !isBlocked()) {
            choices.set(name, choice.file, thin);
        }
    }

    public void clear(String name) throws IOException {
        choices.clear(name);
    }

    public boolean isDownloading() {
        return downloading;
    }

    /** O andamento do último pedido por nick. */
    public String status() {
        return status;
    }

    /** Copia para a pasta a skin de um nick original e a veste no nome dado. Não trava o jogo. */
    public void copy(final String nick, final String name) {
        if (downloading || isBlocked()) {
            return;
        }
        downloading = true;
        status = "Buscando a skin de " + nick + "...";
        final Minecraft mc = Minecraft.getMinecraft();
        Thread worker = new Thread(() -> {
            MojangSkins.Skin skin = null;
            String failure = null;
            try {
                skin = MojangSkins.fetch(nick, MojangSkins.HTTP);
            } catch (IOException e) {
                LogManager.getLogger("YinClient").warn("Skin não copiada: " + e);
                // Mensagens do sistema vêm em inglês e pouco claras.
                failure = e.getClass() == IOException.class ? e.getMessage()
                        : "Não foi possível falar com a Mojang. Confira a internet.";
            }
            final MojangSkins.Skin result = skin;
            final String problem = failure;
            mc.addScheduledTask(() -> finish(name, result, problem));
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

    /** @return a textura de um arquivo da pasta, ou {@code null} se ele não servir */
    public ResourceLocation texture(String file) {
        if (!SkinImages.isSkinName(file)) {
            return null;
        }
        long now = System.currentTimeMillis();
        Loaded entry = loaded.get(file);
        if (entry != null && now < entry.checkAt) {
            return entry.location;
        }
        File source = new File(folder, file);
        long stamp = source.lastModified();
        if (entry == null || entry.stamp != stamp) {
            if (entry != null && entry.location != null) {
                Minecraft.getMinecraft().getTextureManager().deleteTexture(entry.location);
            }
            entry = new Loaded(stamp, load(source));
            loaded.put(file, entry);
        }
        entry.checkAt = now + REFRESH_MILLIS;
        return entry.location;
    }

    private static ResourceLocation load(File file) {
        try {
            BufferedImage image = SkinImages.read(file);
            if (image == null) {
                return null;
            }
            // O mesmo tratamento das skins baixadas pelo jogo, inclusive as antigas de 64x32.
            BufferedImage ready = new ImageBufferDownload().parseUserSkin(image);
            return Minecraft.getMinecraft().getTextureManager()
                    .getDynamicTextureLocation("yinclient_skin", new DynamicTexture(ready));
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("YinClient").warn("Skin ilegível: " + file.getName(), e);
            return null;
        }
    }

    private static final class Loaded {
        final long stamp;
        final ResourceLocation location;
        long checkAt;

        Loaded(long stamp, ResourceLocation location) {
            this.stamp = stamp;
            this.location = location;
        }
    }
}
